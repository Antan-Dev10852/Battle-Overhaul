package antan.cobblemon_battle_overhaul.information;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BattleInformationView {
    private static final Gson GSON = new GsonBuilder().create();

    public String tab = "ELO";
    public String leaderboard = "GLOBAL";
    public int page;
    public int totalPages = 1;
    public int globalRating = 1000;
    public String message = "";
    public String replayId = "";
    public List<FormatRating> formats = new ArrayList<>();
    public List<String> eloPools = new ArrayList<>();
    public List<TournamentResult> tournaments = new ArrayList<>();
    public List<LeaderboardEntry> leaders = new ArrayList<>();
    public List<ReplayEntry> replays = new ArrayList<>();
    public ReplayDetail replay = null;

    public static final class FormatRating {
        public String format;
        public String pool;
        public int rating;
    }

    public static final class TournamentResult {
        public String name;
        public String format;
        public String bracket;
        public String result;
        public int placement;
        public int wins;
        public int draws;
        public int losses;
        public int points;
        public int entrants;
        public long finishedAt;
    }

    public static final class LeaderboardEntry {
        public String player;
        public int rating;
        public int rank;
        public boolean self;
    }

    public static final class ReplayEntry {
        public String id;
        public String firstPlayer;
        public String secondPlayer;
        public String format;
        public String winner;
        public long playedAt;
        public int turns;
        public int durationSeconds;
    }

    public static final class ReplayDetail {
        public String id;
        public String firstPlayer;
        public String secondPlayer;
        public String format;
        public String winner;
        public String firstPlayerId;
        public String secondPlayerId;
        public Map<String, String> pokemonNames = new LinkedHashMap<>();
        public Map<String, String> pokemonOwners = new LinkedHashMap<>();
        public long playedAt;
        public int turns;
        public int durationSeconds;
        public int turnNumber;
        public boolean turnIndexed;
        public List<PreviewEntry> firstTeam = new ArrayList<>();
        public List<PreviewEntry> secondTeam = new ArrayList<>();
        public List<String> log = new ArrayList<>();
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static BattleInformationView fromJson(String json) {
        try {
            return GSON.fromJson(json, BattleInformationView.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
