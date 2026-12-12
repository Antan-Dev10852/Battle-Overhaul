package antan.cobblemon_battle_overhaul.reward;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.config.RewardSettings;
import antan.cobblemon_battle_overhaul.discord.DiscordWebhook;
import antan.cobblemon_battle_overhaul.io.AtomicFiles;
import antan.cobblemon_battle_overhaul.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

public final class RewardManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type CLAIMED_TYPE = new TypeToken<LinkedHashMap<String, List<Integer>>>() { }.getType();
    private static Map<String, List<Integer>> claimed = new HashMap<>();
    private static boolean loaded;

    private RewardManager() {
    }

    private static Path path() {
        return Services.PLATFORM.configDir().resolve(CobblemonBattleOverhaul.MOD_ID + "_rewards.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = path();
        if (!Files.exists(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            Map<String, List<Integer>> read = GSON.fromJson(reader, CLAIMED_TYPE);
            if (read != null) {
                claimed = new HashMap<>(read);
            }
        } catch (IOException | JsonParseException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not read reward data: {}", exception.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            AtomicFiles.writeString(path(), GSON.toJson(claimed, CLAIMED_TYPE));
        } catch (IOException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not write reward data: {}", exception.getMessage());
        }
    }

    public static void onTournamentFinished(MinecraftServer server, String tournamentName,
                                            UUID championId, UUID runnerUpId) {
        RewardSettings settings = ConfigManager.get().rewards;
        if (server == null || !settings.enabled) {
            return;
        }
        if (championId != null) {
            run(server, settings.championCommands, championId, tournamentName, 0);
        }
        if (runnerUpId != null) {
            run(server, settings.runnerUpCommands, runnerUpId, tournamentName, 0);
        }
    }

    public static void onEloChange(MinecraftServer server, UUID playerId, int before, int after) {
        RewardSettings settings = ConfigManager.get().rewards;
        boolean discord = ConfigManager.get().discord.postEloMilestones;
        if (server == null || playerId == null || after <= before) {
            return;
        }
        ensureLoaded();
        for (RewardSettings.EloMilestone milestone : settings.eloMilestones) {
            if (before >= milestone.rating || after < milestone.rating) {
                continue;
            }
            synchronized (RewardManager.class) {
                List<Integer> done = claimed.computeIfAbsent(playerId.toString(), key -> new ArrayList<>());
                if (done.contains(milestone.rating)) {
                    continue;
                }
                done.add(milestone.rating);
                save();
            }
            String name = EloManager.knownName(playerId);
            if (settings.enabled) {
                run(server, milestone.commands, playerId, "", milestone.rating);
            }
            Component notice = Component.literal(name + " reached " + milestone.rating + " global Elo!")
                    .withStyle(ChatFormatting.GOLD);
            if (ConfigManager.get().announcements.rewardMessages) {
                server.getPlayerList().broadcastSystemMessage(notice, false);
            }
            if (discord) {
                DiscordWebhook.post(name + " reached " + milestone.rating + " global Elo.");
            }
        }
    }

    private static void run(MinecraftServer server, List<String> commands, UUID playerId,
                            String tournamentName, int rating) {
        if (commands.isEmpty()) {
            return;
        }
        String name = EloManager.knownName(playerId);
        CommandSourceStack source = server.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        for (String template : commands) {
            String command = template
                    .replace("%player%", name)
                    .replace("%uuid%", playerId.toString())
                    .replace("%tournament%", tournamentName == null ? "" : tournamentName)
                    .replace("%rating%", Integer.toString(rating));
            try {
                server.getCommands().performPrefixedCommand(source, command);
            } catch (RuntimeException exception) {
                CobblemonBattleOverhaul.LOGGER.warn("Reward command failed '{}': {}", command, exception.getMessage());
            }
        }
    }
}
