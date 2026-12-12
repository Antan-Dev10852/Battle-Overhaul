package antan.cobblemon_battle_overhaul.challenge;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.preset.PresetManager;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Capabilities;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public class ChallengeContext {
    private static final Gson GSON = new Gson();

    public List<String> formats = new ArrayList<>();
    public List<String> disabledOptions = new ArrayList<>();
    public boolean randomTeams;
    public boolean admin;
    public boolean randomBattles;
    public BattleSettings randomBattleSettings = new BattleSettings();
    public boolean turnTimer;
    public boolean setMode;
    public boolean levelNormalization;
    public boolean teamPreview;
    public boolean sleepClause;
    public boolean endlessClause;
    public boolean opponentInfo;
    public boolean spectators;
    public boolean showdownRules;
    public int maxTeamSize = 6;
    public int maxTurnTimerSeconds = 300;
    public int maxPlayerTimerSeconds = 1800;
    public int maxBattleTimerSeconds = 3600;
    public BattleSettings settings = new BattleSettings();
    public Map<String, BattleSettings> presets = new LinkedHashMap<>();
    public List<String> personalNames = new ArrayList<>();
    public List<PreviewEntry> team = new ArrayList<>();

    public static ChallengeContext build(ServerPlayer viewer, BattleSettings settings) {
        BattleConfig config = ConfigManager.get();
        Capabilities caps = BattleRuntime.backend().capabilities();
        ChallengeContext context = new ChallengeContext();
        for (String name : config.enabledFormats) {
            try {
                if (caps.formats().contains(BattleFormat.valueOf(name))) {
                    context.formats.add(name);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        context.disabledOptions = new ArrayList<>(config.disabledOptions);
        context.randomTeams = caps.randomTeams();
        context.admin = viewer.hasPermissions(2);
        context.randomBattles = config.randomBattlesMenuEnabled && caps.randomTeams();
        context.randomBattleSettings = config.randomBattleSettings.copy();
        context.turnTimer = caps.turnTimer();
        context.setMode = caps.setMode();
        context.levelNormalization = caps.levelNormalization();
        context.teamPreview = caps.teamPreview();
        context.sleepClause = caps.sleepClause();
        context.endlessClause = caps.endlessClause();
        context.opponentInfo = caps.opponentInfo();
        context.spectators = caps.spectators();
        context.showdownRules = caps.showdownRules();
        context.maxTeamSize = config.maxTeamSize;
        context.maxTurnTimerSeconds = config.maxTurnTimerSeconds;
        context.maxPlayerTimerSeconds = config.maxPlayerTimerSeconds;
        context.maxBattleTimerSeconds = config.maxBattleTimerSeconds;
        context.team = settings.randomTeams ? new ArrayList<>() : BattleRuntime.backend().partyOverview(viewer);
        context.settings = settings;
        UUID id = viewer.getUUID();
        context.presets = PresetManager.all(id);
        context.personalNames = new ArrayList<>(PresetManager.personal(id).keySet());
        return context;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static ChallengeContext fromJson(String json) {
        try {
            return GSON.fromJson(json, ChallengeContext.class);
        } catch (JsonParseException e) {
            return null;
        }
    }

    public ChallengeContext withSettings(BattleSettings replacement) {
        ChallengeContext copy = fromJson(toJson());
        copy.settings = replacement.copy();
        return copy;
    }
}
