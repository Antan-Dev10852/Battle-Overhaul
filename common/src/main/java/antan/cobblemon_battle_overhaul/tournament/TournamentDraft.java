package antan.cobblemon_battle_overhaul.tournament;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

public final class TournamentDraft {
    private static final Gson GSON = new Gson();

    public String id = "tournament";
    public String name = "Tournament";
    public String format = "NORMAL";
    public String bracketType = "SINGLE_ELIMINATION";
    public String seeding = "SIGNUP_ORDER";

    public boolean eloWeighted;
    public int bestOf = 1;
    public int maxEntrants = 32;
    public boolean thirdPlaceMatch;
    public boolean grandFinalReset = true;
    public int swissRounds;
    public int roundRobinLegs = 1;
    public int playersPerMatch = 2;
    public int pointsWin = 3;
    public int pointsDraw = 1;
    public int pointsLoss;
    public String rulesJson = "{}";

    public String toJson() {
        return GSON.toJson(this);
    }

    public static TournamentDraft fromJson(String json) {
        try {
            return GSON.fromJson(json, TournamentDraft.class);
        } catch (JsonParseException | IllegalStateException exception) {
            return null;
        }
    }
}
