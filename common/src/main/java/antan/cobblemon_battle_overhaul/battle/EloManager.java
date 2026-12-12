package antan.cobblemon_battle_overhaul.battle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.io.AtomicFiles;
import antan.cobblemon_battle_overhaul.preset.PresetManager;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.Names;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class EloManager {
    public static final int DEFAULT_RATING = 1000;
    public static final int MIN_RATING = 1000;
    public static final int K_FACTOR = 32;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<UUID, Map<String, Integer>> RATINGS = new HashMap<>();
    private static final Map<UUID, Integer> GLOBAL_RATINGS = new HashMap<>();
    private static final Map<UUID, String> PLAYER_NAMES = new HashMap<>();
    private static Path path;

    private EloManager() { }

    public record LeaderboardStanding(String playerName, int rating, boolean self, int rank) { }
    public record Change(int firstBefore, int secondBefore, int firstAfter, int secondAfter,
                         int globalFirstBefore, int globalSecondBefore,
                         int globalFirstAfter, int globalSecondAfter) {
        public int firstDelta() { return firstAfter - firstBefore; }
        public int secondDelta() { return secondAfter - secondBefore; }
        public int globalFirstDelta() { return globalFirstAfter - globalFirstBefore; }
        public int globalSecondDelta() { return globalSecondAfter - globalSecondBefore; }
    }

    private static final class Store {
        Map<String, Map<String, Integer>> players = new LinkedHashMap<>();
        Map<String, Integer> globalPlayers = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
    }

    public static void initialize() {
        path = ConfigManager.path().resolveSibling("cobblemon_battle_overhaul_elo.json");
        RATINGS.clear();
        GLOBAL_RATINGS.clear();
        PLAYER_NAMES.clear();
        if (!Files.exists(path)) {
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            Store store = GSON.fromJson(reader, Store.class);
            if (store == null) return;
            if (store.names != null) {
                store.names.forEach((id, name) -> {
                    try {
                        UUID uuid = UUID.fromString(id);
                        if (name != null && !name.isBlank()) PLAYER_NAMES.put(uuid, name.trim());
                    } catch (IllegalArgumentException ignored) { }
                });
            }
            if (store.globalPlayers != null) {
                store.globalPlayers.forEach((id, value) -> {
                    try {
                        if (value != null) GLOBAL_RATINGS.put(UUID.fromString(id), Math.max(MIN_RATING, value));
                    } catch (IllegalArgumentException ignored) { }
                });
            }
            if (store.players != null) {
                store.players.forEach((id, entries) -> {
                    try {
                        UUID uuid = UUID.fromString(id);
                        Map<String, Integer> values = new LinkedHashMap<>();
                        if (entries != null) entries.forEach((pool, value) -> {
                            if (pool != null && value != null) values.put(normalizePoolKey(pool), Math.max(MIN_RATING, value));
                        });
                        if (!values.isEmpty()) RATINGS.put(uuid, values);
                    } catch (IllegalArgumentException ignored) { }
                });
            }
        } catch (IOException | JsonParseException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not load Elo ratings: {}", exception.getMessage());
        }
    }

    public static String presetPoolKey(String name) {
        return name == null || name.isBlank() ? "" : "PRESET:" + name.trim();
    }

    public static String normalizePoolKey(String pool) {
        if (pool == null || pool.isBlank()) return BattleFormat.NORMAL.name();
        String value = pool.trim();
        if (value.regionMatches(true, 0, "PRESET:", 0, 7)) {
            String name = value.substring(7).trim();
            return name.isEmpty() ? BattleFormat.NORMAL.name() : "PRESET:" + name;
        }
        try {
            return BattleFormat.valueOf(value.toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ignored) {
            return BattleFormat.NORMAL.name();
        }
    }

    public static String poolLabel(String key) {
        String pool = normalizePoolKey(key);
        if (pool.startsWith("PRESET:")) return pool.substring(7);
        try {
            return BattleFormat.valueOf(pool).display();
        } catch (IllegalArgumentException ignored) {
            return pool;
        }
    }

    public static List<String> availablePools(UUID playerId) {
        Set<String> pools = new java.util.LinkedHashSet<>();
        for (BattleFormat format : BattleFormat.values()) pools.add(format.name());
        if (playerId != null) {
            for (String name : PresetManager.all(playerId).keySet()) pools.add(presetPoolKey(name));
            if (ConfigManager.get().randomBattlesMenuEnabled) pools.add(presetPoolKey("Random Battles"));
            Map<String, Integer> stored = RATINGS.get(playerId);
            if (stored != null) pools.addAll(stored.keySet());
        }
        for (Map<String, Integer> stored : RATINGS.values()) {
            if (stored != null) {
                for (String key : stored.keySet()) {
                    if (!key.startsWith("PRESET:") || !key.substring(7).isBlank()) pools.add(key);
                }
            }
        }
        List<String> ordered = new ArrayList<>(pools);
        ordered.sort((first, second) -> poolLabel(first).compareToIgnoreCase(poolLabel(second)));
        return ordered;
    }

    public static boolean isKnownPool(UUID playerId, String requested) {
        String key = normalizePoolKey(requested);
        if (!key.startsWith("PRESET:")) return true;
        String name = key.substring(7);
        if ("Random Battles".equalsIgnoreCase(name)) return ConfigManager.get().randomBattlesMenuEnabled;
        return playerId != null && PresetManager.all(playerId).keySet().stream().anyMatch(name::equalsIgnoreCase);
    }

    public static int globalRating(UUID playerId) {
        return playerId == null ? DEFAULT_RATING : Math.max(MIN_RATING,
                GLOBAL_RATINGS.getOrDefault(playerId, DEFAULT_RATING));
    }

    public static int rating(UUID playerId, BattleFormat format) {
        return rating(playerId, format == null ? BattleFormat.NORMAL.name() : format.name());
    }

    public static int rating(UUID playerId, String pool) {
        if (playerId == null) return DEFAULT_RATING;
        Map<String, Integer> ratings = RATINGS.get(playerId);
        return ratings == null ? DEFAULT_RATING : Math.max(MIN_RATING,
                ratings.getOrDefault(normalizePoolKey(pool), DEFAULT_RATING));
    }

    public static BattleFormat parseFormat(String formatName) {
        if (formatName == null || formatName.isBlank()) return BattleFormat.NORMAL;
        try {
            return BattleFormat.valueOf(formatName.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return BattleFormat.NORMAL;
        }
    }

    public static Change recordWin(UUID winnerId, UUID loserId, BattleFormat format) {
        return recordWin(winnerId, loserId, format == null ? BattleFormat.NORMAL.name() : format.name());
    }

    public static Change recordWin(UUID winnerId, UUID loserId, String pool) {
        return recordWin(winnerId, loserId, pool, 1.0);
    }

    public static Change recordWin(UUID winnerId, UUID loserId, String pool, double scale) {
        double k = K_FACTOR * scale;
        if (winnerId == null || loserId == null || winnerId.equals(loserId)) return null;
        String key = normalizePoolKey(pool);
        int winnerBefore = rating(winnerId, key);
        int loserBefore = rating(loserId, key);
        double expectedWinner = expected(winnerBefore, loserBefore);
        double expectedLoser = 1.0 - expectedWinner;
        int winnerAfter = Math.max(MIN_RATING, winnerBefore + (int) Math.round(k * (1.0 - expectedWinner)));
        int loserAfter = Math.max(MIN_RATING, loserBefore + (int) Math.round(k * (0.0 - expectedLoser)));
        int globalWinnerBefore = globalRating(winnerId);
        int globalLoserBefore = globalRating(loserId);
        double expectedGlobalWinner = expected(globalWinnerBefore, globalLoserBefore);
        double expectedGlobalLoser = 1.0 - expectedGlobalWinner;
        int globalWinnerAfter = Math.max(MIN_RATING, globalWinnerBefore
                + (int) Math.round(k * (1.0 - expectedGlobalWinner)));
        int globalLoserAfter = Math.max(MIN_RATING, globalLoserBefore
                + (int) Math.round(k * (0.0 - expectedGlobalLoser)));
        setRating(winnerId, key, winnerAfter);
        setRating(loserId, key, loserAfter);
        setGlobalRating(winnerId, globalWinnerAfter);
        setGlobalRating(loserId, globalLoserAfter);
        save();
        return new Change(winnerBefore, loserBefore, winnerAfter, loserAfter,
                globalWinnerBefore, globalLoserBefore, globalWinnerAfter, globalLoserAfter);
    }

    public static Change recordDraw(UUID firstId, UUID secondId, BattleFormat format) {
        return recordDraw(firstId, secondId, format == null ? BattleFormat.NORMAL.name() : format.name());
    }

    public static Change recordDraw(UUID firstId, UUID secondId, String pool) {
        return recordDraw(firstId, secondId, pool, 1.0);
    }

    public static Change recordDraw(UUID firstId, UUID secondId, String pool, double scale) {
        double k = K_FACTOR * scale;
        if (firstId == null || secondId == null || firstId.equals(secondId)) return null;
        String key = normalizePoolKey(pool);
        int firstBefore = rating(firstId, key);
        int secondBefore = rating(secondId, key);
        double expectedFirst = expected(firstBefore, secondBefore);
        double expectedSecond = 1.0 - expectedFirst;
        int firstAfter = Math.max(MIN_RATING, firstBefore + (int) Math.round(k * (0.5 - expectedFirst)));
        int secondAfter = Math.max(MIN_RATING, secondBefore + (int) Math.round(k * (0.5 - expectedSecond)));
        int globalFirstBefore = globalRating(firstId);
        int globalSecondBefore = globalRating(secondId);
        double expectedGlobalFirst = expected(globalFirstBefore, globalSecondBefore);
        double expectedGlobalSecond = 1.0 - expectedGlobalFirst;
        int globalFirstAfter = Math.max(MIN_RATING, globalFirstBefore
                + (int) Math.round(k * (0.5 - expectedGlobalFirst)));
        int globalSecondAfter = Math.max(MIN_RATING, globalSecondBefore
                + (int) Math.round(k * (0.5 - expectedGlobalSecond)));
        setRating(firstId, key, firstAfter);
        setRating(secondId, key, secondAfter);
        setGlobalRating(firstId, globalFirstAfter);
        setGlobalRating(secondId, globalSecondAfter);
        save();
        return new Change(firstBefore, secondBefore, firstAfter, secondAfter,
                globalFirstBefore, globalSecondBefore, globalFirstAfter, globalSecondAfter);
    }

    public static void rememberName(UUID playerId, String playerName) {
        if (playerId == null || playerName == null || playerName.isBlank()) return;
        String name = playerName.trim();
        if (!name.equals(PLAYER_NAMES.get(playerId))) {
            PLAYER_NAMES.put(playerId, name);
            save();
        }
    }

    public static String knownName(UUID playerId) {
        return playerId == null ? "" : PLAYER_NAMES.getOrDefault(playerId, "");
    }

    public static int leaderboardSize(String ratingPool) {
        return leaderboardPlayers(ratingPool).size();
    }

    public static List<LeaderboardStanding> leaderboard(MinecraftServer server, UUID viewerId,
                                                         String ratingPool, int offset, int limit) {
        boolean global = ratingPool == null || "GLOBAL".equalsIgnoreCase(ratingPool);
        String key = global ? "GLOBAL" : normalizePoolKey(ratingPool);
        List<LeaderboardStanding> rows = new ArrayList<>();
        for (UUID playerId : leaderboardPlayers(key)) {
            int value = global ? globalRating(playerId) : rating(playerId, key);
            rows.add(new LeaderboardStanding(playerName(server, playerId), value, playerId.equals(viewerId), 0));
        }
        rows.sort(Comparator.comparingInt(LeaderboardStanding::rating).reversed()
                .thenComparing(LeaderboardStanding::playerName, String.CASE_INSENSITIVE_ORDER));
        int start = Math.max(0, Math.min(offset, rows.size()));
        int end = Math.max(start, Math.min(rows.size(), start + Math.max(0, limit)));
        List<LeaderboardStanding> page = new ArrayList<>(end - start);
        int rank = 0;
        int previous = Integer.MIN_VALUE;
        for (int i = 0; i < rows.size(); i++) {
            LeaderboardStanding row = rows.get(i);
            if (row.rating() != previous) {
                rank = i + 1;
                previous = row.rating();
            }
            if (i >= start && i < end) page.add(new LeaderboardStanding(row.playerName(), row.rating(), row.self(), rank));
        }
        return page;
    }

    private static Set<UUID> leaderboardPlayers(String pool) {
        if (pool == null || "GLOBAL".equalsIgnoreCase(pool)) return new HashSet<>(GLOBAL_RATINGS.keySet());
        String key = normalizePoolKey(pool);
        Set<UUID> players = new HashSet<>();
        RATINGS.forEach((id, values) -> {
            if (values != null && values.containsKey(key)) players.add(id);
        });
        return players;
    }

    private static String playerName(MinecraftServer server, UUID playerId) {
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(playerId);
            if (online != null) {
                String name = online.getName().getString();
                rememberName(playerId, name);
                return name;
            }
        }
        String stored = PLAYER_NAMES.get(playerId);
        return stored == null || stored.isBlank() ? "Player " + playerId.toString().substring(0, 8) : stored;
    }

    public static void notifyWin(MinecraftServer server, UUID winnerId, UUID loserId,
                                 BattleFormat format, Change change) {
        notifyWin(server, winnerId, loserId, format == null ? "Normal Battle" : format.display(), change);
    }

    public static void notifyWin(MinecraftServer server, UUID winnerId, UUID loserId,
                                 String pool, Change change) {
        if (server == null || change == null) return;
        ServerPlayer winner = server.getPlayerList().getPlayer(winnerId);
        ServerPlayer loser = server.getPlayerList().getPlayer(loserId);
        if (winner != null) rememberName(winnerId, winner.getName().getString());
        if (loser != null) rememberName(loserId, loser.getName().getString());
        String label = poolLabel(pool);
        if (winner != null) {
            winner.sendSystemMessage(Component.literal(label + " Elo: " + change.firstBefore() + " → " + change.firstAfter()
                    + " (" + signed(change.firstDelta()) + ")").withStyle(ChatFormatting.GREEN));
            winner.sendSystemMessage(Component.literal("Global Elo: " + change.globalFirstBefore() + " → "
                    + change.globalFirstAfter() + " (" + signed(change.globalFirstDelta()) + ")")
                    .withStyle(ChatFormatting.GOLD));
        }
        if (loser != null) {
            loser.sendSystemMessage(Component.literal(label + " Elo: " + change.secondBefore() + " → " + change.secondAfter()
                    + " (" + signed(change.secondDelta()) + ")")
                    .withStyle(change.secondDelta() < 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
            loser.sendSystemMessage(Component.literal("Global Elo: " + change.globalSecondBefore() + " → "
                    + change.globalSecondAfter() + " (" + signed(change.globalSecondDelta()) + ")")
                    .withStyle(change.globalSecondDelta() < 0 ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
    }

    public static void notifyDraw(MinecraftServer server, UUID firstId, UUID secondId,
                                  BattleFormat format, Change change) {
        notifyDraw(server, firstId, secondId, format == null ? "Normal Battle" : format.display(), change);
    }

    public static void notifyDraw(MinecraftServer server, UUID firstId, UUID secondId,
                                  String pool, Change change) {
        if (server == null || change == null) return;
        ServerPlayer first = server.getPlayerList().getPlayer(firstId);
        ServerPlayer second = server.getPlayerList().getPlayer(secondId);
        if (first != null) rememberName(firstId, first.getName().getString());
        if (second != null) rememberName(secondId, second.getName().getString());
        String label = poolLabel(pool);
        if (first != null) {
            first.sendSystemMessage(Component.literal(label + " Elo: " + change.firstBefore() + " → " + change.firstAfter()
                    + " (" + signed(change.firstDelta()) + ")").withStyle(ChatFormatting.YELLOW));
            first.sendSystemMessage(Component.literal("Global Elo: " + change.globalFirstBefore() + " → "
                    + change.globalFirstAfter() + " (" + signed(change.globalFirstDelta()) + ")").withStyle(ChatFormatting.GOLD));
        }
        if (second != null) {
            second.sendSystemMessage(Component.literal(label + " Elo: " + change.secondBefore() + " → " + change.secondAfter()
                    + " (" + signed(change.secondDelta()) + ")").withStyle(ChatFormatting.YELLOW));
            second.sendSystemMessage(Component.literal("Global Elo: " + change.globalSecondBefore() + " → "
                    + change.globalSecondAfter() + " (" + signed(change.globalSecondDelta()) + ")").withStyle(ChatFormatting.GOLD));
        }
    }

    private static String signed(int delta) { return delta > 0 ? "+" + delta : Integer.toString(delta); }
    private static double expected(int own, int opponent) {
        return 1.0 / (1.0 + Math.pow(10.0, (opponent - own) / 400.0));
    }
    private static void setRating(UUID playerId, String pool, int value) {
        RATINGS.computeIfAbsent(playerId, ignored -> new LinkedHashMap<>()).put(pool, Math.max(MIN_RATING, value));
    }
    private static void setGlobalRating(UUID playerId, int value) {
        GLOBAL_RATINGS.put(playerId, Math.max(MIN_RATING, value));
    }
    private static void save() {
        if (path == null) return;
        Store store = new Store();
        PLAYER_NAMES.forEach((id, name) -> store.names.put(id.toString(), name));
        GLOBAL_RATINGS.forEach((id, value) -> store.globalPlayers.put(id.toString(), Math.max(MIN_RATING, value)));
        RATINGS.forEach((id, values) -> {
            Map<String, Integer> copy = new LinkedHashMap<>();
            values.forEach((pool, value) -> copy.put(pool, Math.max(MIN_RATING, value)));
            store.players.put(id.toString(), copy);
        });
        try {
            AtomicFiles.writeString(path, GSON.toJson(store));
        } catch (IOException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not save Elo ratings: {}", exception.getMessage());
        }
    }
}
