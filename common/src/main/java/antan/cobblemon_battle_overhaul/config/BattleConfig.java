package antan.cobblemon_battle_overhaul.config;

import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Names;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BattleConfig {
    public boolean enabled = true;
    public boolean randomBattlesMenuEnabled = true;
    public int randomTeamLevel = 50;
    public List<String> randomBattleItems = new ArrayList<>(List.of(
            "leftovers", "life_orb", "choice_band", "choice_specs", "choice_scarf", "assault_vest",
            "focus_sash", "rocky_helmet", "heavy_duty_boots", "air_balloon", "eviolite", "black_sludge",
            "expert_belt", "sitrus_berry", "lum_berry", "mental_herb", "weakness_policy", "covert_cloak",
            "clear_amulet", "white_herb", "flame_orb", "toxic_orb"
    ));
    public BattleSettings randomBattleSettings = defaultRandomBattleSettings();
    public List<String> enabledFormats = new ArrayList<>(List.of("NORMAL", "SINGLE", "DOUBLE"));
    public BattleSettings defaultSettings = new BattleSettings();
    public int maxTeamSize = 6;
    public int maxTurnTimerSeconds = 300;
    public int maxPlayerTimerSeconds = 1800;
    public int maxBattleTimerSeconds = 3600;
    public int invitationExpirySeconds = 60;
    public int maxPendingInvitations = 3;
    public double challengeDistance = 0.0;
    public boolean rematchAllowed = true;
    public int rematchWindowSeconds = 300;
    public int maxPresetsPerPlayer = 20;
    public int countdownSeconds = 0;
    public int previewTimeoutSeconds = 90;

    public int reconnectGraceSeconds = 180;
    public boolean autoRematchInvites = false;
    public int reloadPermissionLevel = 2;
    public List<String> allowedSpecies = new ArrayList<>();
    public List<String> bannedSpecies = new ArrayList<>();
    public List<String> bannedAbilities = new ArrayList<>();
    public List<String> bannedMoves = new ArrayList<>();
    public List<String> bannedItems = new ArrayList<>();
    public List<String> disabledOptions = new ArrayList<>();
    public Map<String, BattleSettings> serverPresets = defaultPresets();
    public QueueSettings queue = new QueueSettings();
    public AbuseSettings antiAbuse = new AbuseSettings();
    public RewardSettings rewards = new RewardSettings();
    public DiscordSettings discord = new DiscordSettings();
    public AnnouncementSettings announcements = new AnnouncementSettings();
    public PermissionSettings permissions = new PermissionSettings();

    private static BattleSettings defaultRandomBattleSettings() {
        BattleSettings settings = new BattleSettings();
        settings.format = BattleFormat.SINGLE;
        settings.teamSize = 6;
        settings.maxPokemonPerTeam = 6;
        settings.normalizeLevel = 0;
        settings.randomTeams = true;
        settings.teamPreview = false;
        settings.allowLegendary = false;
        settings.allowMythical = false;
        settings.allowParadox = false;
        settings.allowDuplicateSpecies = false;
        settings.allowDuplicateItems = false;
        settings.speciesClause = true;
        return settings;
    }

    private static Map<String, BattleSettings> defaultPresets() {
        Map<String, BattleSettings> presets = new LinkedHashMap<>();
        presets.put("Standard Cobblemon", new BattleSettings());

        BattleSettings singles = new BattleSettings();
        singles.format = BattleFormat.SINGLE;
        singles.speciesClause = true;
        singles.itemClause = true;
        singles.ohkoClause = true;
        singles.evasionClause = true;
        presets.put("Competitive Singles", singles);

        BattleSettings doubles = new BattleSettings();
        doubles.format = BattleFormat.DOUBLE;
        doubles.teamSize = 4;
        doubles.speciesClause = true;
        doubles.itemClause = true;
        doubles.ohkoClause = true;
        doubles.evasionClause = true;
        presets.put("Competitive Doubles", doubles);

        BattleSettings legendary = new BattleSettings();
        legendary.teamSize = 3;
        legendary.speciesClause = true;
        presets.put("Legendary Battle", legendary);

        BattleSettings noLegendary = new BattleSettings();
        noLegendary.allowLegendary = false;
        noLegendary.allowMythical = false;
        presets.put("No Legendary Pokemon", noLegendary);

        BattleSettings casual = new BattleSettings();
        casual.teamSize = 3;
        casual.levelCap = 50;
        presets.put("Casual Battle", casual);
        return presets;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public void validate() {
        if (defaultSettings == null) {
            defaultSettings = new BattleSettings();
        }
        SettingsValidator.normalize(defaultSettings);
        List<String> formats = new ArrayList<>();
        if (enabledFormats != null) {
            for (String name : enabledFormats) {
                try {
                    String upper = BattleFormat.valueOf(name.trim().toUpperCase()).name();
                    if (!formats.contains(upper)) {
                        formats.add(upper);
                    }
                } catch (IllegalArgumentException | NullPointerException ignored) {
                }
            }
        }
        if (formats.isEmpty()) {
            formats.add("NORMAL");
        }
        enabledFormats = formats;
        maxTeamSize = clamp(maxTeamSize, 1, 6);
        randomTeamLevel = clamp(randomTeamLevel, 1, 100);
        randomBattleItems = Names.cleanList(randomBattleItems);
        if (randomBattleSettings == null) {
            randomBattleSettings = defaultRandomBattleSettings();
        }
        SettingsValidator.normalize(randomBattleSettings);
        randomBattleSettings.randomTeams = true;
        randomBattleSettings.teamPreview = false;
        randomBattleSettings.maxPokemonPerTeam = clamp(randomBattleSettings.maxPokemonPerTeam, 1, maxTeamSize);
        randomBattleSettings.teamSize = clamp(randomBattleSettings.teamSize, 1, randomBattleSettings.maxPokemonPerTeam);
        randomBattleSettings.normalizeLevel = clamp(randomBattleSettings.normalizeLevel, 0, 100);
        randomBattleSettings.levelCap = clamp(randomBattleSettings.levelCap, 0, 100);
        maxTurnTimerSeconds = clamp(maxTurnTimerSeconds, 5, 3600);
        maxPlayerTimerSeconds = clamp(maxPlayerTimerSeconds, 5, 86400);
        maxBattleTimerSeconds = clamp(maxBattleTimerSeconds, 5, 86400);
        invitationExpirySeconds = clamp(invitationExpirySeconds, 5, 3600);
        maxPendingInvitations = clamp(maxPendingInvitations, 1, 50);
        if (challengeDistance < 0 || Double.isNaN(challengeDistance)) {
            challengeDistance = 0;
        }
        rematchWindowSeconds = clamp(rematchWindowSeconds, 10, 86400);
        maxPresetsPerPlayer = clamp(maxPresetsPerPlayer, 1, 100);
        countdownSeconds = clamp(countdownSeconds, 0, 30);
        previewTimeoutSeconds = clamp(previewTimeoutSeconds, 10, 300);
        reconnectGraceSeconds = clamp(reconnectGraceSeconds, 15, 3600);
        reloadPermissionLevel = clamp(reloadPermissionLevel, 0, 4);
        allowedSpecies = Names.cleanList(allowedSpecies);
        bannedSpecies = Names.cleanList(bannedSpecies);
        bannedAbilities = Names.cleanList(bannedAbilities);
        bannedMoves = Names.cleanList(bannedMoves);
        bannedItems = Names.cleanList(bannedItems);
        List<String> disabled = new ArrayList<>();
        Map<String, Object> keys = new BattleSettings().asMap();
        if (disabledOptions != null) {
            for (String key : disabledOptions) {
                if (key != null && keys.containsKey(key.trim()) && !disabled.contains(key.trim())) {
                    disabled.add(key.trim());
                }
            }
        }
        disabledOptions = disabled;
        Map<String, BattleSettings> cleaned = new LinkedHashMap<>();
        if (serverPresets != null) {
            for (Map.Entry<String, BattleSettings> entry : serverPresets.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    SettingsValidator.normalize(entry.getValue());
                    cleaned.put(entry.getKey(), entry.getValue());
                }
            }
        }
        serverPresets = cleaned;
        if (queue == null) {
            queue = new QueueSettings();
        }
        queue.validate();
        if (antiAbuse == null) {
            antiAbuse = new AbuseSettings();
        }
        antiAbuse.validate();
        if (rewards == null) {
            rewards = new RewardSettings();
        }
        rewards.validate();
        if (discord == null) {
            discord = new DiscordSettings();
        }
        discord.validate();
        if (announcements == null) {
            announcements = new AnnouncementSettings();
        }
        if (permissions == null) {
            permissions = new PermissionSettings();
        }
        permissions.validate();
    }
}
