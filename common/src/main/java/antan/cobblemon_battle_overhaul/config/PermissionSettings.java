package antan.cobblemon_battle_overhaul.config;

public class PermissionSettings {
    public int queue = 0;
    public int tournamentCreate = 2;
    public int tournamentManage = 2;
    public int admin = 2;

    void validate() {
        queue = clamp(queue);
        tournamentCreate = clamp(tournamentCreate);
        tournamentManage = clamp(tournamentManage);
        admin = clamp(admin);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(4, value));
    }
}
