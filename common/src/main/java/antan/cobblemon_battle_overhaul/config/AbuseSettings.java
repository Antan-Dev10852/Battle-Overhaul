package antan.cobblemon_battle_overhaul.config;

public class AbuseSettings {
    public int challengeCooldownSeconds = 10;
    public int sameTargetCooldownSeconds = 30;
    public int repeatWindowMinutes = 60;
    public int repeatFreeMatches = 2;
    public double repeatEloScale = 0.5;
    public double minEloScale = 0.1;
    public int minRatedBattleSeconds = 20;
    public boolean notifyOperators = true;

    void validate() {
        challengeCooldownSeconds = Math.max(0, Math.min(3600, challengeCooldownSeconds));
        sameTargetCooldownSeconds = Math.max(0, Math.min(86400, sameTargetCooldownSeconds));
        repeatWindowMinutes = Math.max(1, Math.min(10080, repeatWindowMinutes));
        repeatFreeMatches = Math.max(0, Math.min(1000, repeatFreeMatches));
        if (Double.isNaN(repeatEloScale)) {
            repeatEloScale = 0.5;
        }
        repeatEloScale = Math.max(0.0, Math.min(1.0, repeatEloScale));
        if (Double.isNaN(minEloScale)) {
            minEloScale = 0.1;
        }
        minEloScale = Math.max(0.0, Math.min(1.0, minEloScale));
        minRatedBattleSeconds = Math.max(0, Math.min(3600, minRatedBattleSeconds));
    }
}
