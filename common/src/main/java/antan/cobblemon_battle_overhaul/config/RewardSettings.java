package antan.cobblemon_battle_overhaul.config;

import java.util.ArrayList;
import java.util.List;

public class RewardSettings {
    public boolean enabled = false;
    public List<String> championCommands = new ArrayList<>();
    public List<String> runnerUpCommands = new ArrayList<>();
    public List<EloMilestone> eloMilestones = new ArrayList<>();

    public static class EloMilestone {
        public int rating = 1200;
        public List<String> commands = new ArrayList<>();
    }

    void validate() {
        championCommands = clean(championCommands);
        runnerUpCommands = clean(runnerUpCommands);
        List<EloMilestone> cleaned = new ArrayList<>();
        if (eloMilestones != null) {
            for (EloMilestone milestone : eloMilestones) {
                if (milestone != null && milestone.rating > 0) {
                    milestone.commands = clean(milestone.commands);
                    cleaned.add(milestone);
                }
            }
        }
        eloMilestones = cleaned;
    }

    private static List<String> clean(List<String> commands) {
        List<String> cleaned = new ArrayList<>();
        if (commands != null) {
            for (String command : commands) {
                if (command != null && !command.isBlank()) {
                    String trimmed = command.trim();
                    cleaned.add(trimmed.startsWith("/") ? trimmed.substring(1) : trimmed);
                }
            }
        }
        return cleaned;
    }
}
