package antan.cobblemon_battle_overhaul.permission;

import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.config.PermissionSettings;
import net.minecraft.server.level.ServerPlayer;

public final class BattlePermissions {
    public enum Node {
        QUEUE,
        TOURNAMENT_CREATE,
        TOURNAMENT_MANAGE,
        ADMIN
    }

    private BattlePermissions() {
    }

    public static int level(Node node) {
        PermissionSettings settings = ConfigManager.get().permissions;
        return switch (node) {
            case QUEUE -> settings.queue;
            case TOURNAMENT_CREATE -> settings.tournamentCreate;
            case TOURNAMENT_MANAGE -> settings.tournamentManage;
            case ADMIN -> settings.admin;
        };
    }

    public static boolean has(ServerPlayer player, Node node) {
        return player.createCommandSourceStack().hasPermission(level(node));
    }
}
