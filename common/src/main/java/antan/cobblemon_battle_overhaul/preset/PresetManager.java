package antan.cobblemon_battle_overhaul.preset;

import static antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.LOGGER;
import static antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.MOD_ID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.platform.Services;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public final class PresetManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<LinkedHashMap<String, BattleSettings>>() { }.getType();
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _-]{1,24}");
    private static final Map<UUID, LinkedHashMap<String, BattleSettings>> CACHE = new HashMap<>();

    private PresetManager() {
    }

    private static Path file(UUID id) {
        return Services.PLATFORM.configDir().resolve(MOD_ID).resolve("presets").resolve(id + ".json");
    }

    public static synchronized LinkedHashMap<String, BattleSettings> personal(UUID id) {
        LinkedHashMap<String, BattleSettings> cached = CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        LinkedHashMap<String, BattleSettings> loaded = new LinkedHashMap<>();
        Path path = file(id);
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                LinkedHashMap<String, BattleSettings> read = GSON.fromJson(reader, TYPE);
                if (read != null) {
                    for (Map.Entry<String, BattleSettings> entry : read.entrySet()) {
                        if (entry.getValue() != null && NAME.matcher(entry.getKey()).matches()) {
                            SettingsValidator.normalize(entry.getValue());
                            loaded.put(entry.getKey(), entry.getValue());
                        }
                    }
                }
            } catch (IOException | JsonParseException e) {
                LOGGER.error("Could not read presets for {}: {}", id, e.getMessage());
            }
        }
        CACHE.put(id, loaded);
        return loaded;
    }

    private static void persist(UUID id) {
        Path path = file(id);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(personal(id), TYPE));
        } catch (IOException e) {
            LOGGER.error("Could not write presets for {}: {}", id, e.getMessage());
        }
    }

    public static synchronized Map<String, BattleSettings> all(UUID id) {
        Map<String, BattleSettings> merged = new LinkedHashMap<>(ConfigManager.get().serverPresets);
        for (Map.Entry<String, BattleSettings> entry : personal(id).entrySet()) {
            if (!merged.containsKey(entry.getKey())) {
                merged.put(entry.getKey(), entry.getValue());
            }
        }
        return merged;
    }

    public static synchronized BattleSettings defaultFor(UUID id) {
        BattleSettings own = personal(id).get("default");
        return own != null ? own.copy() : ConfigManager.get().defaultSettings.copy();
    }

    public static synchronized String save(UUID id, String name, BattleSettings settings) {
        BattleConfig config = ConfigManager.get();
        if (name == null || !NAME.matcher(name).matches()) {
            return "Preset names may use letters, numbers, spaces, - and _ (max 24 characters).";
        }
        if (config.serverPresets.containsKey(name)) {
            return "That name is used by a server preset.";
        }
        LinkedHashMap<String, BattleSettings> own = personal(id);
        if (!own.containsKey(name) && own.size() >= config.maxPresetsPerPlayer) {
            return "You can only keep " + config.maxPresetsPerPlayer + " presets.";
        }
        own.put(name, settings);
        persist(id);
        return null;
    }

    public static synchronized String createServer(String name, BattleSettings settings) {
        if (name == null || !NAME.matcher(name).matches()) {
            return "Preset names may use letters, numbers, spaces, - and _ (max 24 characters).";
        }
        BattleConfig config = ConfigManager.get();
        if (config.serverPresets.containsKey(name)) {
            return "A server preset with that name already exists.";
        }
        for (UUID playerId : CACHE.keySet()) {
            if (personal(playerId).containsKey(name)) {
                return "That name is already used by a personal preset.";
            }
        }
        config.serverPresets.put(name, settings.copy());
        if (!ConfigManager.save()) {
            config.serverPresets.remove(name);
            return "Could not save the server preset.";
        }
        return null;
    }

    public static synchronized boolean updateServer(String name, BattleSettings settings) {
        BattleConfig config = ConfigManager.get();
        if (!config.serverPresets.containsKey(name)) {
            return false;
        }
        config.serverPresets.put(name, settings.copy());
        return ConfigManager.save();
    }

    public static synchronized boolean delete(UUID id, String name) {
        boolean removed = personal(id).remove(name) != null;
        if (removed) {
            persist(id);
        }
        return removed;
    }

    public static synchronized boolean deleteServer(String name) {
        BattleConfig config = ConfigManager.get();
        if (!config.serverPresets.containsKey(name)) {
            return false;
        }
        Map<String, BattleSettings> previous = new LinkedHashMap<>(config.serverPresets);
        config.serverPresets.remove(name);
        if (ConfigManager.save()) {
            return true;
        }
        config.serverPresets.clear();
        config.serverPresets.putAll(previous);
        return false;
    }
}
