package antan.cobblemon_battle_overhaul.discord;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.config.DiscordSettings;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class DiscordWebhook {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final int MAX_LENGTH = 1900;

    private DiscordWebhook() {
    }

    public static void post(String message) {
        DiscordSettings settings = ConfigManager.get().discord;
        if (!settings.enabled || message == null || message.isBlank()) {
            return;
        }
        URI uri;
        try {
            uri = URI.create(settings.webhookUrl);
        } catch (IllegalArgumentException exception) {
            return;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            return;
        }
        String content = message.length() > MAX_LENGTH ? message.substring(0, MAX_LENGTH) : message;
        JsonObject body = new JsonObject();
        body.addProperty("username", settings.username);
        body.addProperty("content", content);
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        body.add("allowed_mentions", mentions);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding()).whenComplete((response, error) -> {
            if (error != null) {
                CobblemonBattleOverhaul.LOGGER.warn("Discord webhook failed: {}", error.getMessage());
            } else if (response.statusCode() >= 300) {
                CobblemonBattleOverhaul.LOGGER.warn("Discord webhook returned status {}", response.statusCode());
            }
        });
    }
}
