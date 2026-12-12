package antan.cobblemon_battle_overhaul.preview;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;

public class PreviewData {
    private static final Gson GSON = new Gson();

    public String opponentName = "";
    public int pick;
    public int timeoutSeconds;
    public List<PreviewEntry> own = new ArrayList<>();
    public List<PreviewEntry> opponent = new ArrayList<>();

    public String toJson() {
        return GSON.toJson(this);
    }

    public static PreviewData fromJson(String json) {
        try {
            return GSON.fromJson(json, PreviewData.class);
        } catch (JsonParseException e) {
            return null;
        }
    }
}
