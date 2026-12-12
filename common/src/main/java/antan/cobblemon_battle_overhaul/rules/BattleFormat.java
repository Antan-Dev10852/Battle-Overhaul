package antan.cobblemon_battle_overhaul.rules;

public enum BattleFormat {
    NORMAL("Normal Battle"),
    SINGLE("Single Battle"),
    DOUBLE("Double Battle"),
    MULTI("Multi Battle");

    private final String display;

    BattleFormat(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
