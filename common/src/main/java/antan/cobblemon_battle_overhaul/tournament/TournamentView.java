package antan.cobblemon_battle_overhaul.tournament;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import java.util.ArrayList;
import java.util.List;

public final class TournamentView {
    private static final Gson GSON = new GsonBuilder().create();

    public String tab = "ACTIVE";
    public String selectedId = "";
    public String message = "";
    public List<Tournament> tournaments = new ArrayList<>();
    public Tournament selected;
    public boolean canSignup;
    public boolean isRegistered;
    public boolean signupOpen;
    public String signupReason = "";
    public List<String> teamErrors = new ArrayList<>();
    public List<PreviewEntry> teamMembers = new ArrayList<>();
    public List<String> rules = new ArrayList<>();

    public String toJson() {
        return GSON.toJson(this);
    }

    public static TournamentView fromJson(String json) {
        try {
            return GSON.fromJson(json, TournamentView.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
