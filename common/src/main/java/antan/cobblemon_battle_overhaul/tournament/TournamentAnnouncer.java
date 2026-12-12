package antan.cobblemon_battle_overhaul.tournament;

import antan.cobblemon_battle_overhaul.config.AnnouncementSettings;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.discord.DiscordWebhook;
import antan.cobblemon_battle_overhaul.platform.ServerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

public final class TournamentAnnouncer {
    private TournamentAnnouncer() {
    }

    public static void matchResult(MinecraftServer server, Tournament tournament, Tournament.TournamentMatch match,
                                   Tournament.Entrant winner, Tournament.Entrant loser) {
        if (winner == null || loser == null || match.bye) {
            return;
        }
        String text = "[" + tournament.name + "] Match " + match.number + ": " + winner.playerName
                + " defeated " + loser.playerName + (match.score == null || match.score.isBlank() ? "" : " (" + match.score + ")");
        AnnouncementSettings settings = ConfigManager.get().announcements;
        if (server != null && settings.tournamentMatches) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(text).withStyle(ChatFormatting.AQUA), false);
        }
        if (ConfigManager.get().discord.postTournamentMatches) {
            DiscordWebhook.post(text);
        }
    }

    public static void finished(Tournament tournament, Tournament.Entrant champion, Tournament.Entrant runnerUp) {
        MinecraftServer server = ServerEvents.currentServer();
        StringBuilder text = new StringBuilder("Tournament " + tournament.name + " has finished.");
        if (champion != null) {
            text.append(" Champion: ").append(champion.playerName).append('.');
        }
        if (runnerUp != null) {
            text.append(" Runner-up: ").append(runnerUp.playerName).append('.');
        }
        if (server != null && ConfigManager.get().announcements.tournamentResults) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal(text.toString()).withStyle(ChatFormatting.GOLD), false);
        }
        if (ConfigManager.get().discord.postTournamentResults) {
            StringBuilder results = new StringBuilder(text);
            int shown = 0;
            for (String line : tournament.results) {
                if (shown++ >= 8) {
                    break;
                }
                results.append('\n').append(line);
            }
            DiscordWebhook.post(results.toString());
        }
        antan.cobblemon_battle_overhaul.reward.RewardManager.onTournamentFinished(server, tournament.name,
                champion == null ? null : champion.playerId, runnerUp == null ? null : runnerUp.playerId);
    }
}
