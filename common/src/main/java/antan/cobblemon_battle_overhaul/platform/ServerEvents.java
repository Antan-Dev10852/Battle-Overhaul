package antan.cobblemon_battle_overhaul.platform;

import antan.cobblemon_battle_overhaul.battle.BattleLauncher;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.preview.TeamPreviewManager;
import antan.cobblemon_battle_overhaul.queue.QueueManager;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ServerEvents {
    private static volatile MinecraftServer current;

    private ServerEvents() {
    }

    public static MinecraftServer currentServer() {
        return current;
    }

    public static void onServerTick(MinecraftServer server) {
        current = server;
        ChallengeManager.tick(server);
        QueueManager.tick(server);
        TeamPreviewManager.tick(server);
        BattleLauncher.tick(server);
        TournamentManager.tick(server);
    }

    public static void onPlayerJoin(ServerPlayer player, MinecraftServer server) {
        EloManager.rememberName(player.getUUID(), player.getName().getString());
        BattleLauncher.onJoin(player.getUUID(), server);
    }

    public static void onPlayerDisconnect(ServerPlayer player, MinecraftServer server) {
        UUID id = player.getUUID();
        QueueManager.leave(id);
        ChallengeManager.onDisconnect(id, server);
        TeamPreviewManager.cancel(id, server);
        BattleLauncher.cancel(id, server);
    }
}
