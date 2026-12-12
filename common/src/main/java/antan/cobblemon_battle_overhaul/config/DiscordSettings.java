package antan.cobblemon_battle_overhaul.config;

public class DiscordSettings {
    public boolean enabled = false;
    public String webhookUrl = "";
    public String username = "Battle Overhaul";
    public boolean postTournamentResults = true;
    public boolean postTournamentMatches = false;
    public boolean postEloMilestones = true;

    void validate() {
        webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        username = username == null || username.isBlank() ? "Battle Overhaul" : username.trim();
        if (username.length() > 80) {
            username = username.substring(0, 80);
        }
    }
}
