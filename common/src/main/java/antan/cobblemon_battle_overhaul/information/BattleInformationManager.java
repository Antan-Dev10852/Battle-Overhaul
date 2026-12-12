package antan.cobblemon_battle_overhaul.information;

import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.network.BattleInformationPayload;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.replay.BattleReplay;
import antan.cobblemon_battle_overhaul.replay.ReplayManager;
import antan.cobblemon_battle_overhaul.tournament.Tournament;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import antan.cobblemon_battle_overhaul.platform.Services;
import net.minecraft.server.level.ServerPlayer;

public final class BattleInformationManager {
    private static final int PAGE_SIZE = 5;
    private static final int REPLAY_LOG_PAGE_SIZE = 12;
    private static final Pattern SHOWDOWN_TURN_MARKER = Pattern.compile("\\|turn\\|\\d+.*");
    private static final Pattern TEXT_TURN_MARKER = Pattern.compile("(?i)turn\\s+#?\\d+.*");
    private static final Pattern TEXT_TURN_NUMBER = Pattern.compile("(?i)turn\\s+#?(\\d+)");
    private static final Pattern REPLAY_ID = Pattern.compile("[0-9a-fA-F-]{36}");

    private BattleInformationManager() {
    }

    public static void open(ServerPlayer player) {
        send(player, "ELO", "GLOBAL", 0);
    }

    public static void request(ServerPlayer player, String requestedTab, String requestedLeaderboard, int requestedPage) {
        String tab = normalizeTab(requestedTab);
        String leaderboard = "REPLAY".equals(tab) ? safeReplayId(requestedLeaderboard)
                : normalizeLeaderboard(requestedLeaderboard);
        send(player, tab, leaderboard, Math.max(0, Math.min(100_000, requestedPage)));
    }

    private static String normalizeTab(String tab) {
        if (tab == null) return "ELO";
        return switch (tab.toUpperCase(Locale.ROOT)) {
            case "TOURNAMENTS" -> "TOURNAMENTS";
            case "LEADERBOARDS" -> "LEADERBOARDS";
            case "REPLAYS" -> "REPLAYS";
            case "REPLAY" -> "REPLAY";
            default -> "ELO";
        };
    }

    private static String normalizeLeaderboard(String leaderboard) {
        if (leaderboard == null) return "GLOBAL";
        String raw = leaderboard.trim();
        if ("GLOBAL".equalsIgnoreCase(raw)) return "GLOBAL";
        if (raw.regionMatches(true, 0, "PRESET:", 0, 7)) {
            return EloManager.normalizePoolKey(raw);
        }
        String value = raw.toUpperCase(Locale.ROOT);
        try {
            return BattleFormat.valueOf(value).name();
        } catch (IllegalArgumentException exception) {
            return "GLOBAL";
        }
    }

    private static void send(ServerPlayer player, String tab, String leaderboard, int requestedPage) {
        BattleInformationView view = new BattleInformationView();
        view.tab = tab;
        view.leaderboard = leaderboard;
        switch (tab) {
            case "TOURNAMENTS" -> populateTournamentHistory(view, player, requestedPage);
            case "LEADERBOARDS" -> populateLeaderboard(view, player, leaderboard, requestedPage);
            case "REPLAYS" -> populateReplays(view, player, requestedPage);
            case "REPLAY" -> populateReplay(view, player, leaderboard, requestedPage);
            default -> populateRatings(view, player);
        }
        Services.NETWORK_SERVER.send(player, new BattleInformationPayload(view.toJson()));
    }

    private static void populateRatings(BattleInformationView view, ServerPlayer player) {
        view.globalRating = EloManager.globalRating(player.getUUID());
        view.eloPools.addAll(EloManager.availablePools(player.getUUID()));
        for (String pool : view.eloPools) {
            BattleInformationView.FormatRating row = new BattleInformationView.FormatRating();
            row.pool = pool;
            row.format = EloManager.poolLabel(pool);
            row.rating = EloManager.rating(player.getUUID(), pool);
            view.formats.add(row);
        }
    }

    private static void populateTournamentHistory(BattleInformationView view, ServerPlayer player, int requestedPage) {
        List<BattleInformationView.TournamentResult> results = new ArrayList<>();
        for (Tournament tournament : TournamentManager.all()) {
            if (tournament == null || !"FINISHED".equals(tournament.status) || tournament.entrants == null) {
                continue;
            }
            Tournament.Entrant entrant = tournament.entrants.stream()
                    .filter(entry -> entry != null && player.getUUID().equals(entry.playerId))
                    .findFirst().orElse(null);
            if (entrant == null) continue;
            BattleInformationView.TournamentResult row = new BattleInformationView.TournamentResult();
            row.name = tournament.name == null || tournament.name.isBlank() ? tournament.id : tournament.name;
            row.format = EloManager.parseFormat(tournament.format).display();
            row.bracket = tournament.bracketType == null ? "Tournament"
                    : tournament.bracketType.replace('_', ' ').toLowerCase(Locale.ROOT);
            row.result = entrant.result == null || entrant.result.isBlank() ? "Finished" : entrant.result;
            row.placement = Math.max(0, entrant.placement);
            row.wins = entrant.wins;
            row.draws = entrant.draws;
            row.losses = entrant.losses;
            row.points = entrant.points;
            row.entrants = tournament.entrants.size();
            row.finishedAt = tournament.finishedAt;
            results.add(row);
        }
        results.sort(Comparator.comparingLong((BattleInformationView.TournamentResult row) -> row.finishedAt).reversed()
                .thenComparing(row -> row.name, String.CASE_INSENSITIVE_ORDER));
        view.totalPages = Math.max(1, (int) Math.ceil(results.size() / (double) PAGE_SIZE));
        view.page = Math.min(requestedPage, view.totalPages - 1);
        int start = view.page * PAGE_SIZE;
        view.tournaments.addAll(results.subList(start, Math.min(results.size(), start + PAGE_SIZE)));
    }

    private static String safeReplayId(String id) {
        if (id == null || id.length() > 64) return "";
        return REPLAY_ID.matcher(id).matches() ? id : "";
    }

    private static void populateReplays(BattleInformationView view, ServerPlayer player, int requestedPage) {
        int count = ReplayManager.size(player.getServer());
        view.totalPages = Math.max(1, (int) Math.ceil(count / (double) PAGE_SIZE));
        view.page = Math.min(requestedPage, view.totalPages - 1);
        for (BattleReplay replay : ReplayManager.latest(player.getServer(), view.page * PAGE_SIZE, PAGE_SIZE)) {
            BattleInformationView.ReplayEntry row = new BattleInformationView.ReplayEntry();
            row.id = replay.id;
            row.firstPlayer = replay.firstPlayer;
            row.secondPlayer = replay.secondPlayer;
            row.format = replay.format;
            row.winner = replay.winner;
            row.playedAt = replay.playedAt;
            row.turns = replay.turns;
            row.durationSeconds = replay.durationSeconds;
            view.replays.add(row);
        }
    }

    private static void populateReplay(BattleInformationView view, ServerPlayer player,
                                       String replayId, int requestedPage) {
        BattleReplay replay = ReplayManager.find(player.getServer(), replayId);
        if (replay == null) {
            view.message = "That replay could not be found.";
            view.tab = "REPLAYS";
            populateReplays(view, player, 0);
            return;
        }
        BattleInformationView.ReplayDetail detail = new BattleInformationView.ReplayDetail();
        detail.id = replay.id;
        detail.firstPlayer = replay.firstPlayer;
        detail.secondPlayer = replay.secondPlayer;
        detail.format = replay.format;
        detail.winner = replay.winner;
        detail.firstPlayerId = replay.firstPlayerId;
        detail.secondPlayerId = replay.secondPlayerId;
        if (replay.pokemonNames != null) detail.pokemonNames.putAll(replay.pokemonNames);
        if (replay.pokemonOwners != null) detail.pokemonOwners.putAll(replay.pokemonOwners);
        detail.playedAt = replay.playedAt;
        detail.turns = replay.turns;
        detail.durationSeconds = replay.durationSeconds;
        if (replay.firstTeam != null) detail.firstTeam.addAll(replay.firstTeam);
        if (replay.secondTeam != null) detail.secondTeam.addAll(replay.secondTeam);
        List<String> source = replay.log == null ? List.of() : replay.log;
        List<List<String>> turns = splitIntoTurns(source);
        view.totalPages = Math.max(1, turns.size());
        view.page = Math.min(requestedPage, view.totalPages - 1);
        List<String> selected = turns.isEmpty() ? List.of() : turns.get(view.page);
        detail.log.addAll(selected);
        detail.turnIndexed = hasTurnMarkers(source);
        detail.turnNumber = detail.turnIndexed ? turnNumber(selected, view.page + 1) : 0;
        view.replay = detail;
        view.replayId = replay.id;
    }

    private static boolean isTurnMarker(String line) {
        return line != null && (SHOWDOWN_TURN_MARKER.matcher(line).matches()
                || TEXT_TURN_MARKER.matcher(line).matches());
    }

    private static boolean hasTurnMarkers(List<String> source) {
        for (String line : source) {
            if (line == null) continue;
            if (isTurnMarker(line)) {
                return true;
            }
        }
        return false;
    }

    private static int turnNumber(List<String> lines, int fallback) {
        for (String line : lines) {
            if (line == null) continue;
            if (line.startsWith("|turn|")) {
                String[] parts = line.split("\\|", -1);
                if (parts.length > 2) {
                    try { return Integer.parseInt(parts[2].replaceAll("[^0-9].*$", "")); }
                    catch (NumberFormatException ignored) { }
                }
            }
            Matcher matcher = TEXT_TURN_NUMBER.matcher(line);
            if (matcher.find()) {
                try { return Integer.parseInt(matcher.group(1)); }
                catch (NumberFormatException ignored) { }
            }
        }
        return fallback;
    }

    private static List<List<String>> splitIntoTurns(List<String> source) {
        List<List<String>> turns = new ArrayList<>();
        if (source == null || source.isEmpty()) {
            turns.add(List.of());
            return turns;
        }
        boolean indexed = hasTurnMarkers(source);
        if (indexed) {
            List<String> current = new ArrayList<>();
            boolean foundFirstTurn = false;
            for (String line : source) {
                boolean marker = isTurnMarker(line);

                if (marker && foundFirstTurn && !current.isEmpty()) {
                    turns.add(current);
                    current = new ArrayList<>();
                }
                if (marker) foundFirstTurn = true;
                current.add(line == null ? "" : line);
            }
            if (!current.isEmpty()) turns.add(current);
        } else {
            for (int start = 0; start < source.size(); start += REPLAY_LOG_PAGE_SIZE) {
                turns.add(new ArrayList<>(source.subList(start,
                        Math.min(source.size(), start + REPLAY_LOG_PAGE_SIZE))));
            }
        }
        return turns.isEmpty() ? List.of(List.of()) : turns;
    }

    private static void populateLeaderboard(BattleInformationView view, ServerPlayer player,
                                            String leaderboard, int requestedPage) {
        int count = EloManager.leaderboardSize(leaderboard);
        view.totalPages = Math.max(1, (int) Math.ceil(count / (double) PAGE_SIZE));
        view.page = Math.min(requestedPage, view.totalPages - 1);
        List<EloManager.LeaderboardStanding> standings = EloManager.leaderboard(
                player.getServer(), player.getUUID(), leaderboard, view.page * PAGE_SIZE, PAGE_SIZE);
        for (EloManager.LeaderboardStanding standing : standings) {
            BattleInformationView.LeaderboardEntry row = new BattleInformationView.LeaderboardEntry();
            row.player = standing.playerName();
            row.rating = standing.rating();
            row.rank = standing.rank();
            row.self = standing.self();
            view.leaders.add(row);
        }
    }
}
