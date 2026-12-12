package antan.cobblemon_battle_overhaul.challenge;

import antan.cobblemon_battle_overhaul.battle.BattleBackend;
import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.network.InvitationPayload;
import antan.cobblemon_battle_overhaul.network.OpenChallengePayload;
import antan.cobblemon_battle_overhaul.preset.PresetManager;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.RuleSummary;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import antan.cobblemon_battle_overhaul.rules.TeamValidator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import antan.cobblemon_battle_overhaul.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class ChallengeManager {
    private static final List<Challenge> PENDING = new ArrayList<>();
    private static final Map<String, Previous> PREVIOUS = new HashMap<>();

    private record Previous(BattleSettings settings, long at) {
    }

    private ChallengeManager() {
    }

    public static void error(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
    }

    public static void info(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.YELLOW));
    }

    private static String pair(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
    }

    private static Challenge find(UUID from, UUID to) {
        for (Challenge challenge : PENDING) {
            if (challenge.from().equals(from) && challenge.to().equals(to)) {
                return challenge;
            }
        }
        return null;
    }

    private static void removeInvolving(UUID id) {
        PENDING.removeIf(c -> c.from().equals(id) || c.to().equals(id));
    }

    private static List<String> teamErrors(ServerPlayer player, BattleSettings settings) {
        if (settings.randomTeams) {
            return List.of();
        }
        Optional<List<TeamMember>> team = BattleRuntime.backend().teamOf(player);
        if (team.isEmpty()) {
            return List.of(player.getName().getString() + ": your Pokémon team could not be read by the battle system.");
        }
        List<String> errors = new ArrayList<>();
        for (String error : TeamValidator.validate(team.get(), settings, ConfigManager.get())) {
            errors.add(player.getName().getString() + ": " + error);
        }
        return errors;
    }

    public static void openConfig(ServerPlayer from, ServerPlayer target) {
        BattleConfig config = ConfigManager.get();
        if (!config.enabled) {
            error(from, "The custom challenge interface is disabled.");
            return;
        }
        if (from.getUUID().equals(target.getUUID())) {
            error(from, "You cannot challenge yourself.");
            return;
        }
        Challenge outgoing = find(from.getUUID(), target.getUUID());
        if (outgoing != null) {
            PENDING.remove(outgoing);
            info(from, "Your challenge to " + target.getName().getString() + " was cancelled.");
            info(target, from.getName().getString() + " cancelled their challenge.");
            return;
        }
        Challenge incoming = find(target.getUUID(), from.getUUID());
        if (incoming != null) {
            showInvitation(from, target, incoming);
            return;
        }
        for (Challenge challenge : PENDING) {
            if (challenge.from().equals(from.getUUID())) {
                error(from, "You already have an outgoing challenge. Click the Battle option on that player again to cancel it.");
                return;
            }
        }
        BattleBackend backend = BattleRuntime.backend();
        if (backend.isInBattle(from)) {
            error(from, "You cannot start another battle because you are already in a battle.");
            return;
        }
        if (backend.isInBattle(target)) {
            error(from, target.getName().getString() + " cannot battle right now because they are already in a battle.");
            return;
        }
        if (antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(from.getUUID())
                || antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(target.getUUID())) {
            error(from, "A battle involving one of these players is already starting.");
            return;
        }
        ChallengeContext context = ChallengeContext.build(from, PresetManager.defaultFor(from.getUUID()));
        if (context.formats.isEmpty()) {
            error(from, "No battle formats are available.");
            return;
        }
        Services.NETWORK_SERVER.send(from, new OpenChallengePayload(0, target.getUUID(),
                target.getName().getString(), "", context.toJson()));
    }

    public static boolean send(ServerPlayer from, UUID toId, BattleSettings settings) {
        return send(from, toId, settings, false);
    }

    private static boolean send(ServerPlayer from, UUID toId, BattleSettings settings,
                                boolean inheritedPresetPool) {
        BattleConfig config = ConfigManager.get();
        if (!config.enabled) {
            error(from, "The custom challenge interface is disabled.");
            return false;
        }
        MinecraftServer server = from.getServer();
        ServerPlayer to = server == null ? null : server.getPlayerList().getPlayer(toId);
        if (to == null) {
            error(from, "That player is not online.");
            return false;
        }
        if (to.getUUID().equals(from.getUUID())) {
            error(from, "You cannot challenge yourself.");
            return false;
        }
        int wait = antan.cobblemon_battle_overhaul.abuse.AntiAbuse.challengeWaitSeconds(from.getUUID(), toId);
        if (wait > 0) {
            error(from, "Please wait " + wait + " more second" + (wait == 1 ? "" : "s") + " before sending another challenge.");
            return false;
        }
        BattleBackend backend = BattleRuntime.backend();
        if (antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(from.getUUID()) || antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(to.getUUID())) {
            error(from, "One of the players already has a battle starting.");
            return false;
        }
        if (backend.isInBattle(from)) {
            error(from, "You are already in a battle.");
            return false;
        }
        if (backend.isInBattle(to)) {
            error(from, to.getName().getString() + " is already in a battle.");
            return false;
        }
        if (config.challengeDistance > 0) {
            double limit = config.challengeDistance;
            if (from.level() != to.level() || from.distanceToSqr(to) > limit * limit) {
                error(from, "You must be within " + (int) limit + " blocks of " + to.getName().getString() + ".");
                return false;
            }
        }
        SettingsValidator.normalize(settings);
        if (settings.eloPool == null || settings.eloPool.isBlank()) {
            settings.eloPool = settings.format.name();
        } else if (settings.eloPool.regionMatches(true, 0, "PRESET:", 0, 7)
                && !antan.cobblemon_battle_overhaul.battle.EloManager.isKnownPool(from.getUUID(), settings.eloPool)
                && !(inheritedPresetPool && antan.cobblemon_battle_overhaul.battle.EloManager
                .isKnownPool(toId, settings.eloPool))) {
            settings.eloPool = settings.format.name();
        } else {
            settings.eloPool = antan.cobblemon_battle_overhaul.battle.EloManager.normalizePoolKey(settings.eloPool);
        }
        List<String> errors = new ArrayList<>(SettingsValidator.validate(settings, config, backend.capabilities()));
        errors.addAll(teamErrors(from, settings));
        if (!errors.isEmpty()) {
            error(from, "Challenge rejected:");
            for (String message : errors) {
                error(from, "- " + message);
            }
            return false;
        }
        if (find(from.getUUID(), toId) != null) {
            error(from, "You already have a pending challenge to that player.");
            return false;
        }
        if (find(toId, from.getUUID()) != null) {
            error(from, "That player already challenged you. Use /battle accept.");
            return false;
        }
        for (Challenge challenge : PENDING) {
            if (challenge.from().equals(from.getUUID())) {
                error(from, "You already have an outgoing challenge. Use /battle cancel first.");
                return false;
            }
        }
        int incoming = 0;
        for (Challenge challenge : PENDING) {
            if (challenge.to().equals(toId)) {
                incoming++;
            }
        }
        if (incoming >= config.maxPendingInvitations) {
            error(from, "That player has too many pending invitations.");
            return false;
        }
        long expires = System.currentTimeMillis() + config.invitationExpirySeconds * 1000L;
        PENDING.add(new Challenge(from.getUUID(), toId, settings, expires));
        antan.cobblemon_battle_overhaul.abuse.AntiAbuse.recordChallenge(from.getUUID(), toId);
        ChallengeContext context = ChallengeContext.build(to, settings);
        Services.NETWORK_SERVER.send(to, new InvitationPayload(from.getUUID(), from.getName().getString(),
                SettingsJson.toJson(settings), config.invitationExpirySeconds, context.toJson(), false));
        info(from, "Challenge sent to " + to.getName().getString() + ". Click the Battle option on that player again to cancel it.");
        return true;
    }

    private static void showInvitation(ServerPlayer responder, ServerPlayer challenger, Challenge challenge) {
        long secondsLeft = Math.max(1L, (challenge.expiresAt() - System.currentTimeMillis() + 999L) / 1000L);
        ChallengeContext context = ChallengeContext.build(responder, challenge.settings());
        Services.NETWORK_SERVER.send(responder, new InvitationPayload(challenger.getUUID(),
                challenger.getName().getString(), SettingsJson.toJson(challenge.settings()),
                (int) Math.min(Integer.MAX_VALUE, secondsLeft), context.toJson(), true));
    }

    public static boolean hasPending(UUID id) {
        return PENDING.stream().anyMatch(challenge -> challenge.from().equals(id) || challenge.to().equals(id));
    }

    public static void accept(ServerPlayer to, UUID fromId) {
        Challenge challenge = find(fromId, to.getUUID());
        if (challenge == null) {
            error(to, "You have no pending challenge from that player.");
            return;
        }
        PENDING.remove(challenge);
        if (challenge.expiresAt() < System.currentTimeMillis()) {
            error(to, "That challenge has expired.");
            return;
        }
        MinecraftServer server = to.getServer();
        ServerPlayer from = server == null ? null : server.getPlayerList().getPlayer(fromId);
        if (from == null) {
            error(to, "The challenger is no longer online.");
            return;
        }
        BattleBackend backend = BattleRuntime.backend();
        if (antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(from.getUUID())
                || antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(to.getUUID())) {
            error(to, "A player already has a battle starting.");
            error(from, "A player already has a battle starting.");
            return;
        }
        if (backend.isInBattle(from) || backend.isInBattle(to)) {
            error(to, "One of the players is already in a battle.");
            error(from, "One of the players is already in a battle.");
            return;
        }
        BattleSettings settings = challenge.settings();
        List<String> errors = new ArrayList<>(SettingsValidator.validate(settings, ConfigManager.get(), backend.capabilities()));
        errors.addAll(teamErrors(from, settings));
        errors.addAll(teamErrors(to, settings));
        if (!errors.isEmpty()) {
            for (String message : errors) {
                error(to, "- " + message);
                error(from, "- " + message);
            }
            return;
        }
        removeInvolving(from.getUUID());
        removeInvolving(to.getUUID());
        PREVIOUS.put(pair(from.getUUID(), to.getUUID()), new Previous(settings.copy(), System.currentTimeMillis()));
        info(from, to.getName().getString() + " accepted your challenge.");
        for (String line : RuleSummary.lines(settings)) {
            to.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        backend.start(from, to, settings);
    }

    public static List<String> teamErrorsFor(ServerPlayer player, BattleSettings settings) {
        return teamErrors(player, settings);
    }

    public static boolean startQueued(ServerPlayer first, ServerPlayer second, BattleSettings settings) {
        BattleBackend backend = BattleRuntime.backend();
        if (antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(first.getUUID())
                || antan.cobblemon_battle_overhaul.battle.BattleLauncher.isPending(second.getUUID())
                || backend.isInBattle(first) || backend.isInBattle(second)) {
            error(first, "The match could not start because a player is already in a battle.");
            error(second, "The match could not start because a player is already in a battle.");
            return false;
        }
        List<String> errors = new ArrayList<>(SettingsValidator.validate(settings, ConfigManager.get(), backend.capabilities()));
        errors.addAll(teamErrors(first, settings));
        errors.addAll(teamErrors(second, settings));
        if (!errors.isEmpty()) {
            for (String message : errors) {
                error(first, "- " + message);
                error(second, "- " + message);
            }
            return false;
        }
        removeInvolving(first.getUUID());
        removeInvolving(second.getUUID());
        PREVIOUS.put(pair(first.getUUID(), second.getUUID()), new Previous(settings.copy(), System.currentTimeMillis()));
        for (String line : RuleSummary.lines(settings)) {
            first.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
            second.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        backend.start(first, second, settings);
        return true;
    }

    public static void decline(ServerPlayer to, UUID fromId) {
        Challenge challenge = find(fromId, to.getUUID());
        if (challenge == null) {
            error(to, "You have no pending challenge from that player.");
            return;
        }
        PENDING.remove(challenge);
        info(to, "Challenge declined.");
        MinecraftServer server = to.getServer();
        ServerPlayer from = server == null ? null : server.getPlayerList().getPlayer(fromId);
        if (from != null) {
            info(from, to.getName().getString() + " declined your challenge.");
        }
    }

    public static void counter(ServerPlayer responder, UUID challengerId, BattleSettings settings) {
        Challenge challenge = find(challengerId, responder.getUUID());
        if (challenge == null) {
            error(responder, "You have no pending challenge from that player.");
            return;
        }
        String inheritedPool = challenge.settings().eloPool;
        boolean preservePool = inheritedPool != null && settings.eloPool != null
                && antan.cobblemon_battle_overhaul.battle.EloManager.normalizePoolKey(inheritedPool)
                .equals(antan.cobblemon_battle_overhaul.battle.EloManager.normalizePoolKey(settings.eloPool))
                && antan.cobblemon_battle_overhaul.battle.EloManager.isKnownPool(challengerId, inheritedPool);
        PENDING.remove(challenge);
        send(responder, challengerId, settings, preservePool);
    }

    public static void cancel(ServerPlayer from) {
        boolean removed = PENDING.removeIf(c -> c.from().equals(from.getUUID()));
        if (removed) {
            info(from, "Outgoing challenge cancelled.");
        } else {
            error(from, "You have no outgoing challenge.");
        }
    }

    public static void rematch(ServerPlayer player, ServerPlayer other) {
        BattleConfig config = ConfigManager.get();
        if (!config.rematchAllowed) {
            error(player, "Rematches are disabled.");
            return;
        }
        Previous previous = PREVIOUS.get(pair(player.getUUID(), other.getUUID()));
        if (previous == null || System.currentTimeMillis() - previous.at() > config.rematchWindowSeconds * 1000L) {
            error(player, "There is no recent battle with that player to rematch.");
            return;
        }
        send(player, other.getUUID(), previous.settings().copy());
    }

    public static void remember(UUID first, UUID second, BattleSettings settings) {
        PREVIOUS.put(pair(first, second), new Previous(settings.copy(), System.currentTimeMillis()));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || PENDING.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Challenge> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            Challenge challenge = iterator.next();
            if (challenge.expiresAt() < now) {
                iterator.remove();
                ServerPlayer from = server.getPlayerList().getPlayer(challenge.from());
                if (from != null) {
                    info(from, "Your challenge expired.");
                }
            }
        }
    }

    public static void onDisconnect(UUID id, MinecraftServer server) {
        List<Challenge> affected = new ArrayList<>();
        for (Challenge challenge : PENDING) {
            if (challenge.from().equals(id) || challenge.to().equals(id)) {
                affected.add(challenge);
            }
        }
        PENDING.removeAll(affected);
        for (Challenge challenge : affected) {
            UUID other = challenge.from().equals(id) ? challenge.to() : challenge.from();
            ServerPlayer player = server.getPlayerList().getPlayer(other);
            if (player != null) {
                info(player, "A pending challenge was cancelled because the other player left.");
            }
        }
    }
}
