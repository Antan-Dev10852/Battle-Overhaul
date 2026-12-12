package antan.cobblemon_battle_overhaul.battle;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.CobblemonNetwork;
import com.cobblemon.mod.common.net.messages.client.battle.BattleInitializePacket;
import com.cobblemon.mod.common.net.messages.client.battle.BattleSetTeamPokemonPacket;
import com.cobblemon.mod.common.net.messages.client.battle.BattleQueueRequestPacket;
import com.cobblemon.mod.common.net.messages.client.battle.BattleMakeChoicePacket;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleRules;
import com.cobblemon.mod.common.battles.BattleSide;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.abuse.AntiAbuse;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.permission.BattlePermissions;
import antan.cobblemon_battle_overhaul.reward.RewardManager;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import antan.cobblemon_battle_overhaul.replay.ReplayManager;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import com.cobblemon.mod.common.api.types.ElementalType;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import kotlin.Unit;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class BattleLauncher {
    private static final class Pending {
        UUID first;
        UUID second;
        BattleSettings settings;
        List<UUID> firstOrder;
        List<UUID> secondOrder;
        int remainingTicks;
    }

    private record Tracked(UUID first, UUID second, BattleSettings settings, MinecraftServer server,
                           String firstName, String secondName, List<PreviewEntry> firstTeam,
                           List<PreviewEntry> secondTeam, long startedAt) {
    }

    private record ActorData(PlayerBattleActor actor, PlayerPartyStore battlePartyStore) {
    }

    private record Disconnected(UUID battleId, long deadlineMillis) {
    }

    private record HealParticipants(MinecraftServer server, List<UUID> players) {
    }

    private static final long CLOCK_NANOS_PER_SECOND = 1_000_000_000L;

    private static final class PlayerClock {
        long playerNanos;
        long turnNanos;
        Object requestToken;
        boolean choosing;
        boolean turnExpired;
        boolean playerExpired;

        PlayerClock(int playerSeconds, int turnSeconds) {
            playerNanos = playerSeconds > 0 ? playerSeconds * CLOCK_NANOS_PER_SECOND : -1;
            turnNanos = turnSeconds > 0 ? turnSeconds * CLOCK_NANOS_PER_SECOND : -1;
        }
    }

    private static final class BattleClock {
        final Map<UUID, PlayerClock> players = new HashMap<>();
        long battleNanos;
        long lastUpdateNanos;
        long nextHudUpdateNanos;

        BattleClock(BattleSettings settings, UUID first, UUID second) {
            battleNanos = settings.battleTimerSeconds > 0 ? settings.battleTimerSeconds * CLOCK_NANOS_PER_SECOND : -1;
            lastUpdateNanos = System.nanoTime();
            nextHudUpdateNanos = lastUpdateNanos + CLOCK_NANOS_PER_SECOND;
            players.put(first, new PlayerClock(settings.playerTimerSeconds, settings.turnTimerSeconds));
            players.put(second, new PlayerClock(settings.playerTimerSeconds, settings.turnTimerSeconds));
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Tracked> TRACKED = new HashMap<>();
    private static final Map<UUID, BattleClock> BATTLE_CLOCKS = new HashMap<>();

    private static final Map<UUID, Disconnected> DISCONNECTED = new HashMap<>();
    private static final Set<UUID> PAUSED_BATTLES = new HashSet<>();

    private static final Map<UUID, Integer> RESUME_QUEUED = new HashMap<>();
    private static final Map<UUID, Long> REJOINED_AT = new HashMap<>();
    private static final Set<UUID> HEAL_ON_JOIN = new HashSet<>();
    private static final Map<UUID, HealParticipants> HEAL_TRACKING = new HashMap<>();

    private BattleLauncher() {
    }

    public static void schedule(ServerPlayer first, ServerPlayer second, BattleSettings settings,
                                List<UUID> firstOrder, List<UUID> secondOrder) {
        int seconds = ConfigManager.get().countdownSeconds;
        if (seconds <= 0) {
            launch(first.getServer(), first.getUUID(), second.getUUID(), settings, firstOrder, secondOrder);
            return;
        }
        Pending pending = new Pending();
        pending.first = first.getUUID();
        pending.second = second.getUUID();
        pending.settings = settings.copy();
        pending.firstOrder = List.copyOf(firstOrder);
        pending.secondOrder = List.copyOf(secondOrder);
        pending.remainingTicks = seconds * 20;
        PENDING.add(pending);
        Component text = Component.literal("Battle starts in " + seconds + "...").withStyle(ChatFormatting.GOLD);
        notifyBoth(first.getServer(), first.getUUID(), second.getUUID(), text, true);
    }

    public static boolean isPending(UUID id) {
        return PENDING.stream().anyMatch(pending -> pending.first.equals(id) || pending.second.equals(id));
    }

    public static void tick(MinecraftServer server) {
        tickReconnects(server);
        tickBattleClocks(server);
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<Pending> iterator = PENDING.iterator();
        List<Pending> ready = new ArrayList<>();
        while (iterator.hasNext()) {
            Pending pending = iterator.next();
            pending.remainingTicks--;
            if (pending.remainingTicks <= 0) {
                iterator.remove();
                ready.add(pending);
            } else if (pending.remainingTicks % 20 == 0) {
                Component text = Component.literal("Battle starts in " + (pending.remainingTicks / 20) + "...").withStyle(ChatFormatting.GOLD);
                notifyBoth(server, pending.first, pending.second, text, true);
            }
        }
        for (Pending pending : ready) {
            launch(server, pending.first, pending.second, pending.settings, pending.firstOrder, pending.secondOrder);
        }
    }

    public static void cancel(UUID id, MinecraftServer server) {
        Iterator<Pending> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            Pending pending = iterator.next();
            if (pending.first.equals(id) || pending.second.equals(id)) {
                iterator.remove();
                UUID otherId = pending.first.equals(id) ? pending.second : pending.first;
                ServerPlayer other = server.getPlayerList().getPlayer(otherId);
                if (other != null) {
                    other.sendSystemMessage(Component.literal("The battle was cancelled because your opponent left.").withStyle(ChatFormatting.YELLOW));
                }
            }
        }
    }

    public static boolean suspendForReconnect(ServerPlayer player) {
        if (!ConfigManager.get().enabled) {
            return false;
        }
        UUID playerId = player.getUUID();
        PokemonBattle battle = BattleRegistry.INSTANCE.getBattleByParticipatingPlayerId(playerId);
        if (battle == null || battle.getEnded()) {
            return false;
        }
        Tracked tracked = TRACKED.get(battle.getBattleId());
        if (tracked == null) {
            return false;
        }

        int graceSeconds = ConfigManager.get().reconnectGraceSeconds;
        long deadline = System.currentTimeMillis() + graceSeconds * 1000L;
        DISCONNECTED.put(playerId, new Disconnected(battle.getBattleId(), deadline));
        PAUSED_BATTLES.add(battle.getBattleId());
        RESUME_QUEUED.remove(playerId);
        REJOINED_AT.remove(playerId);

        UUID opponentId = tracked.first().equals(playerId) ? tracked.second() : tracked.first();
        ServerPlayer opponent = tracked.server().getPlayerList().getPlayer(opponentId);
        if (opponent != null) {
            opponent.sendSystemMessage(Component.literal(player.getName().getString()
                    + " disconnected. The battle is paused for up to " + graceSeconds
                    + " seconds; their current battle state will be restored when they return.")
                    .withStyle(ChatFormatting.YELLOW));
        }
        return true;
    }

    public static boolean shouldPause(PokemonBattle battle) {
        if (battle == null || battle.getEnded() || !TRACKED.containsKey(battle.getBattleId())) {
            return false;
        }
        return PAUSED_BATTLES.contains(battle.getBattleId());
    }

    public static void onJoin(UUID playerId, MinecraftServer server) {
        ServerPlayer joining = server.getPlayerList().getPlayer(playerId);
        if (joining != null && HEAL_ON_JOIN.remove(playerId)) healParty(joining);
        Disconnected disconnected = DISCONNECTED.get(playerId);
        long now = System.currentTimeMillis();
        if (disconnected != null && disconnected.deadlineMillis() > now) {
            REJOINED_AT.put(playerId, now);
            RESUME_QUEUED.put(playerId, 40);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player != null) {
                player.sendSystemMessage(Component.literal("Your battle is waiting to resume. It should reopen automatically; use /battle resume if it does not.")
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    public static boolean resume(ServerPlayer player) {
        Disconnected disconnect = DISCONNECTED.get(player.getUUID());
        PokemonBattle battle = disconnect == null
                ? BattleRegistry.INSTANCE.getBattleByParticipatingPlayerId(player.getUUID())
                : BattleRegistry.INSTANCE.getBattle(disconnect.battleId());
        if (battle == null || !TRACKED.containsKey(battle.getBattleId()) || battle.getEnded()) {
            return false;
        }
        if (disconnect != null && (disconnect.deadlineMillis() < System.currentTimeMillis()
                || !disconnect.battleId().equals(battle.getBattleId()))) {
            return false;
        }
        boolean sent = sendBattleState(player, battle);
        if (sent) {
            clearPlayerDisconnectState(player.getUUID());
            Tracked tracked = TRACKED.get(battle.getBattleId());
            if (tracked != null) {
                UUID opponentId = tracked.first().equals(player.getUUID()) ? tracked.second() : tracked.first();
                ServerPlayer opponent = tracked.server().getPlayerList().getPlayer(opponentId);
                if (opponent != null) {
                    opponent.sendSystemMessage(Component.literal(player.getName().getString()
                            + " reconnected. The battle has resumed from its current state.")
                            .withStyle(ChatFormatting.GREEN));
                }
            }
            player.sendSystemMessage(Component.literal("Battle resumed from its current state.")
                    .withStyle(ChatFormatting.GREEN));
        }
        return sent;
    }

    private static boolean sendBattleState(ServerPlayer player, PokemonBattle battle) {
        BattleActor actor = battle.getActor(player.getUUID());
        if (!(actor instanceof PlayerBattleActor playerActor)) {
            return false;
        }

        CobblemonNetwork.INSTANCE.sendPacketToPlayer(player,
                new BattleInitializePacket(battle, actor.getSide()));
        List<com.cobblemon.mod.common.pokemon.Pokemon> team = new ArrayList<>();
        for (BattlePokemon battlePokemon : playerActor.getPokemonList()) {
            if (battlePokemon != null && battlePokemon.getEffectedPokemon() != null) {
                team.add(battlePokemon.getEffectedPokemon());
            }
        }
        CobblemonNetwork.INSTANCE.sendPacketToPlayer(player, new BattleSetTeamPokemonPacket(team));

        if (actor.getRequest() != null) {
            CobblemonNetwork.INSTANCE.sendPacketToPlayer(player,
                    new BattleQueueRequestPacket(actor.getRequest()));
            if (actor.getMustChoose()) {
                CobblemonNetwork.INSTANCE.sendPacketToPlayer(player, new BattleMakeChoicePacket());
            }
        }
        return true;
    }

    private static void tickReconnects(MinecraftServer server) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Integer>> queued = RESUME_QUEUED.entrySet().iterator();
        List<UUID> due = new ArrayList<>();
        while (queued.hasNext()) {
            Map.Entry<UUID, Integer> entry = queued.next();
            int remaining = entry.getValue() - 1;
            if (remaining <= 0) {
                due.add(entry.getKey());
                queued.remove();
            } else {
                entry.setValue(remaining);
            }
        }
        for (UUID playerId : due) {
            Disconnected disconnected = DISCONNECTED.get(playerId);
            if (disconnected == null) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null || disconnected.deadlineMillis() <= now) continue;
            PokemonBattle battle = BattleRegistry.INSTANCE.getBattle(disconnected.battleId());
            if (battle == null) {
                RESUME_QUEUED.put(playerId, 20);
                continue;
            }
            if (battle.getEnded() || !TRACKED.containsKey(disconnected.battleId())) {
                clearDisconnectState(disconnected.battleId());
                continue;
            }
            if (!resume(player) && DISCONNECTED.containsKey(playerId)) {
                RESUME_QUEUED.put(playerId, 20);
            }
        }

        List<Map.Entry<UUID, Disconnected>> expired = new ArrayList<>();
        for (Map.Entry<UUID, Disconnected> entry : DISCONNECTED.entrySet()) {
            if (entry.getValue().deadlineMillis() <= now) {
                expired.add(Map.entry(entry.getKey(), entry.getValue()));
            }
        }
        for (Map.Entry<UUID, Disconnected> entry : expired) {
            expireReconnect(server, entry.getKey(), entry.getValue());
        }
    }

    private static void expireReconnect(MinecraftServer server, UUID disconnectedId, Disconnected disconnected) {
        PokemonBattle battle = BattleRegistry.INSTANCE.getBattle(disconnected.battleId());
        Tracked tracked = TRACKED.get(disconnected.battleId());
        if (battle == null || tracked == null || battle.getEnded()) {
            clearDisconnectState(disconnected.battleId());
            return;
        }

        ServerPlayer returnedPlayer = server.getPlayerList().getPlayer(disconnectedId);
        Long joinedAt = REJOINED_AT.get(disconnectedId);
        if (returnedPlayer != null && joinedAt != null && joinedAt <= disconnected.deadlineMillis()
                && sendBattleState(returnedPlayer, battle)) {
            clearPlayerDisconnectState(disconnectedId);
            returnedPlayer.sendSystemMessage(Component.literal("Battle resumed from its current state.")
                    .withStyle(ChatFormatting.GREEN));
            UUID opponentId = tracked.first().equals(disconnectedId) ? tracked.second() : tracked.first();
            ServerPlayer opponent = server.getPlayerList().getPlayer(opponentId);
            if (opponent != null) {
                opponent.sendSystemMessage(Component.literal(returnedPlayer.getName().getString()
                        + " reconnected. The battle has resumed from its current state.")
                        .withStyle(ChatFormatting.GREEN));
            }
            return;
        }

        UUID opponentId = tracked.first().equals(disconnectedId) ? tracked.second() : tracked.first();
        ServerPlayer opponent = server.getPlayerList().getPlayer(opponentId);
        if (opponent == null) {
            clearDisconnectState(disconnected.battleId());
            battle.stop();
            return;
        }

        BattleActor actor = battle.getActor(disconnectedId);
        clearDisconnectState(disconnected.battleId());
        if (actor == null) {
            opponent.sendSystemMessage(Component.literal("The reconnect window expired; the battle was ended as a draw because the disconnected player could not be found.")
                    .withStyle(ChatFormatting.YELLOW));
            battle.stop();
            return;
        }
        opponent.sendSystemMessage(Component.literal("The reconnect window expired. You win by disconnect forfeit.")
                .withStyle(ChatFormatting.GREEN));
        battle.writeShowdownAction(">forcelose " + actor.getShowdownId());
    }

    private static void clearPlayerDisconnectState(UUID playerId) {
        Disconnected removed = DISCONNECTED.remove(playerId);
        RESUME_QUEUED.remove(playerId);
        REJOINED_AT.remove(playerId);
        if (removed != null) {
            UUID battleId = removed.battleId();
            boolean stillDisconnected = DISCONNECTED.values().stream()
                    .anyMatch(disconnected -> disconnected.battleId().equals(battleId));
            if (!stillDisconnected) {
                PAUSED_BATTLES.remove(battleId);
            }
        }
    }

    private static void clearDisconnectState(UUID battleId) {
        HEAL_TRACKING.remove(battleId);
        List<UUID> cleared = new ArrayList<>();
        DISCONNECTED.entrySet().removeIf(entry -> {
            boolean matches = entry.getValue().battleId().equals(battleId);
            if (matches) cleared.add(entry.getKey());
            return matches;
        });
        for (UUID playerId : cleared) {
            RESUME_QUEUED.remove(playerId);
            REJOINED_AT.remove(playerId);
        }
        PAUSED_BATTLES.remove(battleId);
    }

    private static void notifyBoth(MinecraftServer server, UUID first, UUID second, Component text, boolean overlay) {
        ServerPlayer a = server.getPlayerList().getPlayer(first);
        ServerPlayer b = server.getPlayerList().getPlayer(second);
        if (a != null) {
            a.displayClientMessage(text, overlay);
        }
        if (b != null) {
            b.displayClientMessage(text, overlay);
        }
    }

    private static void launch(MinecraftServer server, UUID firstId, UUID secondId, BattleSettings settings,
                               List<UUID> firstOrder, List<UUID> secondOrder) {
        ServerPlayer first = server.getPlayerList().getPlayer(firstId);
        ServerPlayer second = server.getPlayerList().getPlayer(secondId);
        if (first == null || second == null) {
            notifyBoth(server, firstId, secondId, Component.literal("The battle was cancelled because a player is offline.").withStyle(ChatFormatting.RED), false);
            return;
        }
        boolean firstBusy = PlayerExtensionsKt.isInBattle(first);
        boolean secondBusy = PlayerExtensionsKt.isInBattle(second);
        if (firstBusy || secondBusy) {
            if (firstBusy) {
                first.sendSystemMessage(Component.literal("Your battle could not start because you entered another battle during the countdown.")
                        .withStyle(ChatFormatting.RED));
            } else {
                first.sendSystemMessage(Component.literal("Your battle was cancelled because your opponent entered another battle during the countdown.")
                        .withStyle(ChatFormatting.RED));
            }
            if (secondBusy) {
                second.sendSystemMessage(Component.literal("Your battle could not start because you entered another battle during the countdown.")
                        .withStyle(ChatFormatting.RED));
            } else {
                second.sendSystemMessage(Component.literal("Your battle was cancelled because your opponent entered another battle during the countdown.")
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }

        healParty(first);
        healParty(second);
        ActorData firstData;
        ActorData secondData;
        try {
            if (settings.randomTeams) {
                RandomTeamGenerator.GeneratedTeam firstTeam = RandomTeamGenerator.generate(first, settings);
                RandomTeamGenerator.GeneratedTeam secondTeam = RandomTeamGenerator.generate(second, settings);
                firstData = actor(first, firstTeam.party(), firstTeam.order(), true, settings.normalizeLevel);
                secondData = actor(second, secondTeam.party(), secondTeam.order(), true, settings.normalizeLevel);
            } else {
                boolean clone = settings.normalizeLevel > 0;
                firstData = actor(first, PlayerExtensionsKt.party(first), firstOrder, clone, settings.normalizeLevel);
                secondData = actor(second, PlayerExtensionsKt.party(second), secondOrder, clone, settings.normalizeLevel);
            }
        } catch (RuntimeException exception) {
            String reason = exception.getMessage() == null ? "Unknown generation error" : exception.getMessage();
            notifyBoth(server, firstId, secondId, Component.literal("The battle could not start: " + reason).withStyle(ChatFormatting.RED), false);
            return;
        }

        if (firstData == null || secondData == null) {
            if (firstData == null) {
                first.sendSystemMessage(Component.literal("Your battle team could not be built. Check that your selected Pokémon are still available and that you selected enough Pokémon.")
                        .withStyle(ChatFormatting.RED));
            }
            if (secondData == null) {
                second.sendSystemMessage(Component.literal("Your battle team could not be built. Check that your selected Pokémon are still available and that you selected enough Pokémon.")
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }

        BattleStartResult result = BattleRegistry.INSTANCE.startBattle(format(settings), new BattleSide(firstData.actor()),
                new BattleSide(secondData.actor()), true);
        result.ifSuccessful(battle -> {
            List<PlayerPartyStore> temporaryStores = new ArrayList<>();
            if (firstData.battlePartyStore() != null) {
                temporaryStores.add(firstData.battlePartyStore());
            }
            if (secondData.battlePartyStore() != null) {
                temporaryStores.add(secondData.battlePartyStore());
            }
            battle.getBattlePartyStores().addAll(temporaryStores);
            TRACKED.put(battle.getBattleId(), new Tracked(firstId, secondId, settings.copy(), server,
                    first.getName().getString(), second.getName().getString(),
                    snapshotTeam(firstData.actor()), snapshotTeam(secondData.actor()), System.currentTimeMillis()));
            if (hasClockEnabled(settings)) {
                BATTLE_CLOCKS.put(battle.getBattleId(), new BattleClock(settings, firstId, secondId));
            }
            return Unit.INSTANCE;
        });
        result.ifErrored(error -> {
            error.sendTo(first, text -> text);
            error.sendTo(second, text -> text);
            return Unit.INSTANCE;
        });
    }

    private static com.cobblemon.mod.common.battles.BattleFormat format(BattleSettings settings) {
        com.cobblemon.mod.common.battles.BattleFormat base = settings.format == BattleFormat.DOUBLE
                ? com.cobblemon.mod.common.battles.BattleFormat.Companion.getGEN_9_DOUBLES()
                : com.cobblemon.mod.common.battles.BattleFormat.Companion.getGEN_9_SINGLES();
        Set<String> rules = new LinkedHashSet<>(base.getRuleSet());
        if (settings.sleepClause) {
            rules.add(BattleRules.SLEEP_CLAUSE);
        }
        if (settings.endlessBattleClause) {
            rules.add(BattleRules.ENDLESS_BATTLE_CLAUSE);
        }
        if (settings.freezeClause) {
            rules.add("Freeze Clause Mod");
        }
        if (settings.inverseBattle) {
            rules.add("Inverse Mod");
        }
        if (settings.terastalClause) {
            rules.add("Terastal Clause");
        }
        if (settings.megaRayquazaClause) {
            rules.add("Mega Rayquaza Clause");
        }
        int adjust = settings.normalizeLevel > 0 ? settings.normalizeLevel : base.getAdjustLevel();
        return base.copy(base.getMod(), base.getBattleType(), rules, base.getGen(), adjust);
    }

    private static ActorData actor(ServerPlayer player, PlayerPartyStore party, List<UUID> order,
                                   boolean clone, int adjust) {
        if (order.isEmpty()) {
            return null;
        }
        List<BattlePokemon> all = party.toBattleTeam(clone, false, order.get(0));
        Map<UUID, BattlePokemon> byId = new HashMap<>();
        for (BattlePokemon battlePokemon : all) {
            byId.put(battlePokemon.getOriginalPokemon().getUuid(), battlePokemon);
        }
        List<BattlePokemon> chosen = new ArrayList<>();
        for (UUID id : order) {
            BattlePokemon battlePokemon = byId.get(id);
            if (battlePokemon != null) {
                chosen.add(battlePokemon);
            }
        }
        if (chosen.isEmpty()) {
            return null;
        }
        PlayerPartyStore temporary = null;
        if (clone || adjust > 0) {
            temporary = new PlayerPartyStore(player.getUUID());
            int slot = 0;
            for (BattlePokemon battlePokemon : chosen) {
                if (adjust > 0) {
                    battlePokemon.getEffectedPokemon().setLevel(adjust);
                    battlePokemon.getEffectedPokemon().heal();
                }
                temporary.set(slot++, battlePokemon.getEffectedPokemon());
            }
        }
        return new ActorData(new PlayerBattleActor(player.getUUID(), chosen), temporary);
    }

    private static List<PreviewEntry> snapshotTeam(PlayerBattleActor actor) {
        List<PreviewEntry> team = new ArrayList<>();
        for (BattlePokemon battlePokemon : actor.getPokemonList()) {
            if (battlePokemon == null || battlePokemon.getEffectedPokemon() == null) continue;
            com.cobblemon.mod.common.pokemon.Pokemon pokemon = battlePokemon.getEffectedPokemon();
            PreviewEntry entry = new PreviewEntry();
            entry.id = pokemon.getUuid().toString();
            entry.species = pokemon.getSpecies().getName();
            entry.dex = pokemon.getSpecies().getNationalPokedexNumber();
            entry.form = pokemon.getForm().getName();
            entry.shiny = pokemon.getShiny();
            entry.level = pokemon.getLevel();
            entry.ability = pokemon.getAbility().getName();
            for (ElementalType type : pokemon.getTypes()) {
                entry.types.add(type.getName());
            }
            team.add(entry);
        }
        return List.copyOf(team);
    }

    private static void tickBattleClocks(MinecraftServer server) {
        if (BATTLE_CLOCKS.isEmpty()) return;
        long now = System.nanoTime();
        for (Map.Entry<UUID, BattleClock> entry : new ArrayList<>(BATTLE_CLOCKS.entrySet())) {
            UUID battleId = entry.getKey();
            BattleClock clock = entry.getValue();
            PokemonBattle battle = BattleRegistry.INSTANCE.getBattle(battleId);
            Tracked tracked = TRACKED.get(battleId);
            if (battle == null || battle.getEnded() || tracked == null) {
                BATTLE_CLOCKS.remove(battleId);
                continue;
            }
            long elapsed = Math.max(0, now - clock.lastUpdateNanos);
            clock.lastUpdateNanos = now;
            if (PAUSED_BATTLES.contains(battleId)) continue;

            if (clock.battleNanos > 0) {
                clock.battleNanos = Math.max(0, clock.battleNanos - elapsed);
                if (clock.battleNanos == 0) {
                    Component expired = Component.literal("Battle time expired. The match is a draw.").withStyle(ChatFormatting.YELLOW);
                    notifyBoth(server, tracked.first(), tracked.second(), expired, false);
                    battle.stop();
                    continue;
                }
            }

            for (Map.Entry<UUID, PlayerClock> playerEntry : clock.players.entrySet()) {
                UUID playerId = playerEntry.getKey();
                PlayerClock playerClock = playerEntry.getValue();
                BattleActor actor = battle.getActor(playerId);
                if (actor == null) continue;
                boolean choosing = actor.getMustChoose();
                boolean wasChoosing = playerClock.choosing;
                Object requestToken = actor.getRequest();
                boolean newDecision = choosing && (!wasChoosing || playerClock.requestToken != requestToken);
                if (newDecision) {
                    playerClock.turnNanos = tracked.settings().turnTimerSeconds > 0
                            ? tracked.settings().turnTimerSeconds * CLOCK_NANOS_PER_SECOND : -1;
                    playerClock.turnExpired = false;
                    playerClock.requestToken = requestToken;
                }
                if (!choosing) {
                    playerClock.choosing = false;
                    playerClock.requestToken = requestToken;
                    playerClock.turnExpired = false;
                    continue;
                }
                playerClock.choosing = true;
                if (newDecision && !wasChoosing) continue;

                if (playerClock.playerNanos > 0) {
                    playerClock.playerNanos = Math.max(0, playerClock.playerNanos - elapsed);
                }
                if (playerClock.playerNanos == 0 && !playerClock.playerExpired) {
                    playerClock.playerExpired = true;
                    ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                    if (player != null) {
                        player.sendSystemMessage(Component.literal("Your player time has expired. You lose this battle.").withStyle(ChatFormatting.RED));
                    }
                    battle.writeShowdownAction(">forcelose " + actor.getShowdownId());
                    break;
                }

                if (playerClock.turnNanos > 0) {
                    playerClock.turnNanos = Math.max(0, playerClock.turnNanos - elapsed);
                }
                if (playerClock.turnNanos == 0 && !playerClock.turnExpired) {
                    playerClock.turnExpired = true;
                    battle.writeShowdownAction(">" + actor.getShowdownId() + " default");
                    actor.getResponses().clear();
                    actor.setRequest(null);
                    actor.setMustChoose(false);
                    playerClock.choosing = false;
                    playerClock.requestToken = null;
                    ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                    if (player != null) {
                        player.sendSystemMessage(Component.literal("Turn time expired. A default legal action was selected.").withStyle(ChatFormatting.YELLOW));
                    }
                }
            }

            if (now >= clock.nextHudUpdateNanos && hasClockEnabled(tracked.settings())) {
                clock.nextHudUpdateNanos = now + CLOCK_NANOS_PER_SECOND;
                for (Map.Entry<UUID, PlayerClock> playerEntry : clock.players.entrySet()) {
                    ServerPlayer player = server.getPlayerList().getPlayer(playerEntry.getKey());
                    if (player == null) continue;
                    PlayerClock playerClock = playerEntry.getValue();
                    String playerTime = displayClock(playerClock.playerNanos);
                    String turnTime = playerClock.turnNanos < 0 ? "OFF"
                            : playerClock.choosing ? displayClock(playerClock.turnNanos) : "--:--";
                    String battleTime = displayClock(clock.battleNanos);
                    player.displayClientMessage(Component.literal("Player " + playerTime + "  Turn " + turnTime + "  Total " + battleTime)
                            .withStyle(ChatFormatting.AQUA), true);
                }
            }
        }
    }

    private static boolean hasClockEnabled(BattleSettings settings) {
        return settings.turnTimerSeconds > 0 || settings.playerTimerSeconds > 0 || settings.battleTimerSeconds > 0;
    }

    private static String displayClock(long remainingNanos) {
        if (remainingNanos < 0) return "OFF";
        long seconds = (remainingNanos + CLOCK_NANOS_PER_SECOND - 1) / CLOCK_NANOS_PER_SECOND;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    public static void onBattleStarting(PokemonBattle battle) {
        if (battle == null) return;
        trackBattleParticipants(battle);
        healBattlePlayers(battle);
    }

    public static void onBattleStarted(PokemonBattle battle) {
        if (battle == null) return;
        if (!HEAL_TRACKING.containsKey(battle.getBattleId())) trackBattleParticipants(battle);
        healBattlePlayers(battle);
    }

    private static void trackBattleParticipants(PokemonBattle battle) {
        List<UUID> participants = new ArrayList<>();
        MinecraftServer server = null;
        for (Object participant : battle.getPlayers()) {
            if (participant instanceof ServerPlayer player) {
                participants.add(player.getUUID());
                if (server == null) server = player.getServer();
            }
        }
        if (server != null && !participants.isEmpty()) {
            HEAL_TRACKING.put(battle.getBattleId(), new HealParticipants(server, List.copyOf(participants)));
        }
    }

    public static void onEnded(PokemonBattle battle) {
        if (battle == null) return;
        BATTLE_CLOCKS.remove(battle.getBattleId());
        healBattlePlayers(battle);
        HealParticipants healParticipants = HEAL_TRACKING.remove(battle.getBattleId());
        if (healParticipants != null) {
            for (UUID playerId : healParticipants.players()) healPlayer(healParticipants.server(), playerId);
        }
        Tracked tracked = TRACKED.remove(battle.getBattleId());
        if (tracked == null) return;
        clearDisconnectState(battle.getBattleId());
        healPlayer(tracked.server(), tracked.first());
        healPlayer(tracked.server(), tracked.second());
        UUID winnerId = null;
        if (battle.getWinners() != null && !battle.getWinners().isEmpty()) {
            winnerId = battle.getWinners().get(0).getUuid();
        }
        String winnerName = winnerId == null ? "Draw"
                : winnerId.equals(tracked.first()) ? tracked.firstName()
                : winnerId.equals(tracked.second()) ? tracked.secondName() : "Unknown";
        String eloPool = tracked.settings().eloPool == null || tracked.settings().eloPool.isBlank()
                ? (tracked.settings().format == null ? BattleFormat.NORMAL.name() : tracked.settings().format.name())
                : EloManager.normalizePoolKey(tracked.settings().eloPool);
        String replayFormat = eloPool.startsWith("PRESET:") ? EloManager.poolLabel(eloPool)
                : tracked.settings().format == null ? "Normal Battle" : tracked.settings().format.display();
        ReplayManager.record(tracked.server(), battle, tracked.first(), tracked.second(), winnerId,
                tracked.firstName(), tracked.secondName(), replayFormat, winnerName,
                tracked.firstTeam(), tracked.secondTeam(), tracked.startedAt());

        if (TournamentManager.onBattleEnded(tracked.first(), tracked.second(), winnerId, tracked.server())) {
            return;
        }
        boolean unrated = AntiAbuse.isTooShortToRate(tracked.startedAt());
        if (unrated) {
            notifyUnrated(tracked.server(), tracked.first(), tracked.second(), tracked.firstName(), tracked.secondName());
        } else if (winnerId != null && (winnerId.equals(tracked.first()) || winnerId.equals(tracked.second()))) {
            UUID loserId = winnerId.equals(tracked.first()) ? tracked.second() : tracked.first();
            double scale = AntiAbuse.eloScale(winnerId, loserId);
            EloManager.Change change = EloManager.recordWin(winnerId, loserId, eloPool, scale);
            AntiAbuse.recordRated(winnerId, loserId);
            EloManager.notifyWin(tracked.server(), winnerId, loserId, eloPool, change);
            if (change != null) {
                RewardManager.onEloChange(tracked.server(), winnerId, change.globalFirstBefore(), change.globalFirstAfter());
            }
        } else if (winnerId == null) {
            double scale = AntiAbuse.eloScale(tracked.first(), tracked.second());
            EloManager.Change change = EloManager.recordDraw(tracked.first(), tracked.second(), eloPool, scale);
            AntiAbuse.recordRated(tracked.first(), tracked.second());
            EloManager.notifyDraw(tracked.server(), tracked.first(), tracked.second(), eloPool, change);
        }
        ChallengeManager.remember(tracked.first(), tracked.second(), tracked.settings());
        BattleConfig config = ConfigManager.get();
        if (!config.rematchAllowed) {
            return;
        }
        MinecraftServer server = tracked.server();
        ServerPlayer first = server.getPlayerList().getPlayer(tracked.first());
        ServerPlayer second = server.getPlayerList().getPlayer(tracked.second());
        if (first != null && second != null) {
            offer(first, second);
            offer(second, first);
        }
        if (config.autoRematchInvites && first != null && second != null) {
            for (BattleActor loser : battle.getLosers()) {
                if (loser.getUuid().equals(tracked.first())) {
                    ChallengeManager.rematch(first, second);
                    break;
                }
                if (loser.getUuid().equals(tracked.second())) {
                    ChallengeManager.rematch(second, first);
                    break;
                }
            }
        }
    }

    private static void notifyUnrated(MinecraftServer server, UUID firstId, UUID secondId,
                                      String firstName, String secondName) {
        Component text = Component.literal("This battle ended too quickly to be rated, so Elo was not changed.")
                .withStyle(ChatFormatting.YELLOW);
        ServerPlayer first = server.getPlayerList().getPlayer(firstId);
        ServerPlayer second = server.getPlayerList().getPlayer(secondId);
        if (first != null) first.sendSystemMessage(text);
        if (second != null) second.sendSystemMessage(text);
        CobblemonBattleOverhaul.LOGGER.info("Unrated short battle between {} and {}", firstName, secondName);
        if (ConfigManager.get().antiAbuse.notifyOperators) {
            Component alert = Component.literal("[Battle Overhaul] Short battle between " + firstName + " and "
                    + secondName + " was not rated.").withStyle(ChatFormatting.GRAY);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (BattlePermissions.has(player, BattlePermissions.Node.ADMIN)) {
                    player.sendSystemMessage(alert);
                }
            }
        }
    }

    private static void healBattlePlayers(PokemonBattle battle) {
        if (battle == null) return;
        try {
            for (Object participant : battle.getPlayers()) {
                if (participant instanceof ServerPlayer player) healParty(player);
            }
            for (BattleActor actor : battle.getActors()) {
                if (actor instanceof PlayerBattleActor playerActor) {
                    for (BattlePokemon battlePokemon : playerActor.getPokemonList()) {
                        if (battlePokemon != null && battlePokemon.getEffectedPokemon() != null) {
                            battlePokemon.getEffectedPokemon().heal();
                        }
                    }
                }
            }
        } catch (RuntimeException exception) {
            antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.LOGGER.warn(
                    "Could not heal all Pokémon for battle {}: {}", battle.getBattleId(), exception.getMessage());
        }
    }

    private static void healParty(ServerPlayer player) {
        if (player == null) return;
        try {
            for (com.cobblemon.mod.common.pokemon.Pokemon pokemon : PlayerExtensionsKt.party(player).toGappyList()) {
                if (pokemon != null) pokemon.heal();
            }
        } catch (RuntimeException exception) {
            antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.LOGGER.warn(
                    "Could not heal battle party for {}: {}", player.getUUID(), exception.getMessage());
        }
    }

    private static void healPlayer(MinecraftServer server, UUID playerId) {
        if (server == null || playerId == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null) HEAL_ON_JOIN.add(playerId);
        else healParty(player);
    }

    private static void offer(ServerPlayer player, ServerPlayer opponent) {
        Component button = Component.literal("[Rematch]").withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        "/battle rematch " + opponent.getName().getString())));
        player.sendSystemMessage(Component.literal("Battle finished. ").withStyle(ChatFormatting.GRAY).append(button));
    }
}
