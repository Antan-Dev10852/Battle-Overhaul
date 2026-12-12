package antan.cobblemon_battle_overhaul.queue;

import antan.cobblemon_battle_overhaul.battle.BattleBackend;
import antan.cobblemon_battle_overhaul.battle.BattleLauncher;
import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.config.QueueSettings;
import antan.cobblemon_battle_overhaul.permission.BattlePermissions;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class QueueManager {
    private static final String RANDOM_POOL = "Random Battles";

    private record Entry(String pool, long joinedAt) {
    }

    private static final Map<UUID, Entry> QUEUE = new LinkedHashMap<>();

    private QueueManager() {
    }

    public static List<String> poolNames() {
        BattleConfig config = ConfigManager.get();
        List<String> names = new ArrayList<>();
        if (config.queue.pools.isEmpty()) {
            names.addAll(config.serverPresets.keySet());
            if (config.randomBattlesMenuEnabled) {
                names.add(RANDOM_POOL);
            }
        } else {
            for (String name : config.queue.pools) {
                if (settingsFor(name) != null) {
                    names.add(canonical(name));
                }
            }
        }
        return names;
    }

    private static String canonical(String requested) {
        if (requested == null) {
            return null;
        }
        String trimmed = requested.trim();
        if (RANDOM_POOL.equalsIgnoreCase(trimmed)) {
            return RANDOM_POOL;
        }
        for (String name : ConfigManager.get().serverPresets.keySet()) {
            if (name.equalsIgnoreCase(trimmed)) {
                return name;
            }
        }
        return null;
    }

    private static BattleSettings settingsFor(String requested) {
        BattleConfig config = ConfigManager.get();
        String name = canonical(requested);
        if (name == null) {
            return null;
        }
        BattleSettings settings;
        if (RANDOM_POOL.equals(name)) {
            if (!config.randomBattlesMenuEnabled) {
                return null;
            }
            settings = config.randomBattleSettings.copy();
        } else {
            settings = config.serverPresets.get(name).copy();
        }
        SettingsValidator.normalize(settings);
        settings.eloPool = EloManager.presetPoolKey(name);
        return settings;
    }

    public static synchronized boolean isQueued(UUID id) {
        return QUEUE.containsKey(id);
    }

    public static synchronized void join(ServerPlayer player, String requested) {
        BattleConfig config = ConfigManager.get();
        QueueSettings settings = config.queue;
        if (!config.enabled || !settings.enabled) {
            ChallengeManager.error(player, "Matchmaking is disabled.");
            return;
        }
        if (!BattlePermissions.has(player, BattlePermissions.Node.QUEUE)) {
            ChallengeManager.error(player, "You do not have permission to use matchmaking.");
            return;
        }
        String pool = canonical(requested);
        BattleSettings battleSettings = pool == null || !poolNames().contains(pool) ? null : settingsFor(pool);
        if (battleSettings == null) {
            ChallengeManager.error(player, "Unknown queue. Available: " + String.join(", ", poolNames()));
            return;
        }
        UUID id = player.getUUID();
        BattleBackend backend = BattleRuntime.backend();
        if (backend.isInBattle(player) || BattleLauncher.isPending(id)) {
            ChallengeManager.error(player, "You cannot queue while in a battle.");
            return;
        }
        if (ChallengeManager.hasPending(id)) {
            ChallengeManager.error(player, "Resolve your pending challenges before joining the queue.");
            return;
        }
        if (TournamentManager.isTeamLocked(id)) {
            ChallengeManager.error(player, "You cannot queue while registered in an active tournament.");
            return;
        }
        List<String> errors = new ArrayList<>(SettingsValidator.validate(battleSettings, config, backend.capabilities()));
        errors.addAll(ChallengeManager.teamErrorsFor(player, battleSettings));
        if (!errors.isEmpty()) {
            ChallengeManager.error(player, "You cannot join the " + pool + " queue:");
            for (String message : errors) {
                ChallengeManager.error(player, "- " + message);
            }
            return;
        }
        Entry previous = QUEUE.put(id, new Entry(pool, System.currentTimeMillis()));
        ChallengeManager.info(player, previous == null
                ? "Joined the " + pool + " queue. Use /battle queue leave to cancel."
                : "Moved to the " + pool + " queue.");
    }

    public static synchronized boolean leave(UUID id) {
        return QUEUE.remove(id) != null;
    }

    public static synchronized void leave(ServerPlayer player) {
        if (QUEUE.remove(player.getUUID()) != null) {
            ChallengeManager.info(player, "You left the matchmaking queue.");
        } else {
            ChallengeManager.error(player, "You are not in a queue.");
        }
    }

    public static synchronized void status(ServerPlayer player) {
        Entry entry = QUEUE.get(player.getUUID());
        if (entry == null) {
            ChallengeManager.info(player, "You are not in a queue. Available: " + String.join(", ", poolNames()));
            return;
        }
        int waiting = 0;
        for (Entry other : QUEUE.values()) {
            if (other.pool().equals(entry.pool())) {
                waiting++;
            }
        }
        long seconds = (System.currentTimeMillis() - entry.joinedAt()) / 1000L;
        ChallengeManager.info(player, "Queue " + entry.pool() + ": " + waiting + " waiting, you have waited "
                + seconds + "s (search range ±" + range(ConfigManager.get().queue, seconds * 1000L) + " Elo).");
    }

    private static int range(QueueSettings settings, long waitedMillis) {
        long steps = waitedMillis / 10_000L;
        long range = settings.baseRange + steps * settings.rangeGrowthPer10Seconds;
        return (int) Math.min(settings.maxRange, range);
    }

    public static synchronized void tick(MinecraftServer server) {
        if (QUEUE.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        QueueSettings settings = ConfigManager.get().queue;
        BattleBackend backend = BattleRuntime.backend();
        long now = System.currentTimeMillis();
        Map<UUID, ServerPlayer> online = new LinkedHashMap<>();
        Iterator<Map.Entry<UUID, Entry>> iterator = QUEUE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Entry> queued = iterator.next();
            UUID id = queued.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                iterator.remove();
                continue;
            }
            if (settings.maxWaitSeconds > 0 && now - queued.getValue().joinedAt() > settings.maxWaitSeconds * 1000L) {
                iterator.remove();
                ChallengeManager.info(player, "No opponent was found. You were removed from the queue.");
                continue;
            }
            if (backend.isInBattle(player) || BattleLauncher.isPending(id) || TournamentManager.isTeamLocked(id)) {
                iterator.remove();
                continue;
            }
            online.put(id, player);
        }
        List<UUID> order = new ArrayList<>(online.keySet());
        Set<UUID> used = new HashSet<>();
        List<UUID[]> pairs = new ArrayList<>();
        for (UUID firstId : order) {
            if (used.contains(firstId)) {
                continue;
            }
            Entry first = QUEUE.get(firstId);
            String key = EloManager.presetPoolKey(first.pool());
            int firstRating = EloManager.rating(firstId, key);
            int firstRange = range(settings, now - first.joinedAt());
            UUID best = null;
            int bestDiff = Integer.MAX_VALUE;
            for (UUID otherId : order) {
                if (otherId.equals(firstId) || used.contains(otherId)) {
                    continue;
                }
                Entry other = QUEUE.get(otherId);
                if (!other.pool().equals(first.pool())) {
                    continue;
                }
                int diff = Math.abs(firstRating - EloManager.rating(otherId, key));
                int allowed = Math.max(firstRange, range(settings, now - other.joinedAt()));
                if (diff <= allowed && diff < bestDiff) {
                    best = otherId;
                    bestDiff = diff;
                }
            }
            if (best != null) {
                used.add(firstId);
                used.add(best);
                pairs.add(new UUID[] {firstId, best});
            }
        }
        for (UUID[] pair : pairs) {
            Entry entry = QUEUE.remove(pair[0]);
            QUEUE.remove(pair[1]);
            BattleSettings battleSettings = settingsFor(entry.pool());
            ServerPlayer first = online.get(pair[0]);
            ServerPlayer second = online.get(pair[1]);
            if (battleSettings == null) {
                ChallengeManager.error(first, "That queue is no longer available.");
                ChallengeManager.error(second, "That queue is no longer available.");
                continue;
            }
            ChallengeManager.info(first, "Match found: " + second.getName().getString() + " (" + entry.pool() + ").");
            ChallengeManager.info(second, "Match found: " + first.getName().getString() + " (" + entry.pool() + ").");
            ChallengeManager.startQueued(first, second, battleSettings);
        }
    }
}
