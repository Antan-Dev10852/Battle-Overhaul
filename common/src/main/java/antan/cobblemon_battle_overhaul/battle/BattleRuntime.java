package antan.cobblemon_battle_overhaul.battle;

public final class BattleRuntime {
    private static volatile BattleBackend backend = new InvitationOnlyBackend();

    private BattleRuntime() {
    }

    public static BattleBackend backend() {
        return backend;
    }

    public static void setBackend(BattleBackend replacement) {
        backend = replacement;
    }
}
