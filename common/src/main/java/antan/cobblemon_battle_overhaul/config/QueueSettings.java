package antan.cobblemon_battle_overhaul.config;

import antan.cobblemon_battle_overhaul.rules.Names;
import java.util.ArrayList;
import java.util.List;

public class QueueSettings {
    public boolean enabled = true;
    public List<String> pools = new ArrayList<>();
    public int baseRange = 100;
    public int rangeGrowthPer10Seconds = 25;
    public int maxRange = 600;
    public int maxWaitSeconds = 300;

    void validate() {
        pools = Names.cleanList(pools);
        baseRange = Math.max(0, Math.min(5000, baseRange));
        rangeGrowthPer10Seconds = Math.max(0, Math.min(1000, rangeGrowthPer10Seconds));
        maxRange = Math.max(baseRange, Math.min(10000, maxRange));
        maxWaitSeconds = Math.max(0, Math.min(86400, maxWaitSeconds));
    }
}
