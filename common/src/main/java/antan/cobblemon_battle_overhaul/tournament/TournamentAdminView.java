package antan.cobblemon_battle_overhaul.tournament;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.ArrayList;
import java.util.List;

public final class TournamentAdminView {
    private static final Gson GSON = new GsonBuilder().create();

    public String tab = "CREATE";
    public String selectedId = "";
    public String message = "";
    public List<Entry> tournaments = new ArrayList<>();
    public List<BracketMatch> bracketPreview = new ArrayList<>();
    public int bracketPreviewTotal;
    public boolean bracketPreviewTruncated;
    public boolean previewIsProvisional;
    public String previewNote = "";

    public static final class BracketMatch {
        public int number;
        public int round;
        public int poolNumber;
        public String stage = "";
        public String playerA = "TBD";
        public String playerB = "TBD";
        public String winner = "";
        public String score = "";
        public int nextMatchNumber;
        public int loserNextMatchNumber;
        public boolean bye;
        public boolean complete;
        public boolean drawn;
    }

    public static final class Entry {
        public String id = "";
        public String name = "";
        public String format = "NORMAL";
        public String bracketType = "SINGLE_ELIMINATION";
        public String status = "REGISTRATION";
        public boolean eloWeighted;
        public boolean signupOpen;
        public int entrantCount;
        public int maxEntrants = 32;
        public long createdAt;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static TournamentAdminView fromJson(String json) {
        try {
            TournamentAdminView view = GSON.fromJson(json, TournamentAdminView.class);
            if (view == null) return null;
            if (view.tournaments == null) view.tournaments = new ArrayList<>();
            if (view.bracketPreview == null) view.bracketPreview = new ArrayList<>();
            if (view.previewNote == null) view.previewNote = "";
            return view;
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
