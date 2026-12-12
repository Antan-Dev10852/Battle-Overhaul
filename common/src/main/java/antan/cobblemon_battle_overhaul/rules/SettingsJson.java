package antan.cobblemon_battle_overhaul.rules;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

public final class SettingsJson {
    public static final Gson GSON = new Gson();

    private SettingsJson() {
    }

    public static String toJson(BattleSettings settings) {
        return GSON.toJson(settings);
    }

    public static BattleSettings fromJson(String json) {
        if (json == null || json.length() > 32000) {
            return null;
        }
        try {
            BattleSettings settings = GSON.fromJson(json, BattleSettings.class);
            if (settings == null) {
                return null;
            }
            SettingsValidator.normalize(settings);
            return settings;
        } catch (JsonParseException e) {
            return null;
        }
    }
}
