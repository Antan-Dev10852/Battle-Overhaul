package antan.cobblemon_battle_overhaul.config;

import static antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.LOGGER;
import static antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul.MOD_ID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import antan.cobblemon_battle_overhaul.io.AtomicFiles;
import antan.cobblemon_battle_overhaul.platform.Services;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static BattleConfig config = new BattleConfig();

    private ConfigManager() {
    }

    public static BattleConfig get() {
        return config;
    }

    public static Path path() {
        return Services.PLATFORM.configDir().resolve(MOD_ID + ".json");
    }

    public static boolean save() {
        Path target = path();
        try {
            AtomicFiles.writeString(target, GSON.toJson(config));
            return true;
        } catch (IOException exception) {
            LOGGER.error("Could not write {}: {}", target, exception.getMessage());
            return false;
        }
    }

    public static boolean load() {
        Path path = path();
        BattleConfig loaded = null;
        boolean writable = true;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                loaded = GSON.fromJson(reader, BattleConfig.class);
            } catch (IOException | JsonParseException e) {
                LOGGER.error("Could not read {}: {}", path, e.getMessage());
                writable = false;
            }
        }
        boolean ok = loaded != null;
        if (loaded == null) {
            loaded = new BattleConfig();
        }
        loaded.validate();
        config = loaded;
        boolean saved = writable && save();
        return ok || saved;
    }
}
