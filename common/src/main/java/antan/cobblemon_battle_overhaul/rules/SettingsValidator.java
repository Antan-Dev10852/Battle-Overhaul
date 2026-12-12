package antan.cobblemon_battle_overhaul.rules;

import antan.cobblemon_battle_overhaul.config.BattleConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SettingsValidator {
    private SettingsValidator() {
    }

    public static void normalize(BattleSettings s) {
        if (s.format == null) {
            s.format = BattleFormat.NORMAL;
        }
        s.bannedSpecies = Names.cleanList(s.bannedSpecies);
        s.bannedTypes = Names.cleanList(s.bannedTypes);
        s.bannedAbilities = Names.cleanList(s.bannedAbilities);
        s.bannedMoves = Names.cleanList(s.bannedMoves);
        s.bannedItems = Names.cleanList(s.bannedItems);
        s.eloPool = s.eloPool == null ? "" : s.eloPool.trim();
        String mono = Names.key(s.monotype);
        s.monotype = mono.equals("any") || PokemonTypes.ALL.contains(mono) ? mono : "";
        if (s.randomTeams) {
            s.teamPreview = false;
        }
    }

    public static List<String> validate(BattleSettings s, BattleConfig c, Capabilities caps) {
        return validate(s, c, caps, false);
    }

    public static List<String> validate(BattleSettings s, BattleConfig c, Capabilities caps, boolean serverManaged) {
        List<String> errors = new ArrayList<>();
        if (!c.enabledFormats.contains(s.format.name()) || !caps.formats().contains(s.format)) {
            errors.add("Battle format is not available: " + s.format.display());
        }
        if (s.maxPokemonPerTeam < 1 || s.maxPokemonPerTeam > c.maxTeamSize) {
            errors.add("Maximum Pokemon per team must be between 1 and " + c.maxTeamSize);
        }
        if (s.teamSize < 1 || s.teamSize > s.maxPokemonPerTeam) {
            errors.add("Team size must be between 1 and the maximum Pokemon per team");
        }
        if (s.format == BattleFormat.DOUBLE && s.teamSize < 2) {
            errors.add("Double battles need a team size of at least 2");
        }
        if (s.levelCap != 0 && (s.levelCap < 1 || s.levelCap > 100)) {
            errors.add("Level cap must be off or between 1 and 100");
        }
        if (s.normalizeLevel != 0 && (s.normalizeLevel < 1 || s.normalizeLevel > 100)) {
            errors.add("Normalized level must be off or between 1 and 100");
        }
        if (s.normalizeLevel != 0 && !caps.levelNormalization()) {
            errors.add("Level normalization is not supported");
        }
        if (s.turnTimerSeconds != 0) {
            if (!caps.turnTimer()) {
                errors.add("Battle timers are not supported");
            } else if (s.turnTimerSeconds < 5 || s.turnTimerSeconds > c.maxTurnTimerSeconds) {
                errors.add("Turn timer must be between 5 and " + c.maxTurnTimerSeconds + " seconds");
            }
        }
        if (s.playerTimerSeconds != 0 && (s.playerTimerSeconds < 5 || s.playerTimerSeconds > c.maxPlayerTimerSeconds)) {
            errors.add("Player time must be Off or between 5 and " + c.maxPlayerTimerSeconds + " seconds");
        }
        if (s.battleTimerSeconds != 0 && (s.battleTimerSeconds < 5 || s.battleTimerSeconds > c.maxBattleTimerSeconds)) {
            errors.add("Battle time must be Off or between 5 and " + c.maxBattleTimerSeconds + " seconds");
        }
        if ((s.playerTimerSeconds > 0 || s.battleTimerSeconds > 0) && !caps.turnTimer()) {
            errors.add("Battle timers are not supported");
        }
        if (s.setMode && !caps.setMode()) {
            errors.add("Set mode is not supported");
        }
        if (s.teamPreview && !caps.teamPreview()) {
            errors.add("Team preview is not supported");
        }
        if (s.randomTeams && !caps.randomTeams()) {
            errors.add("Random teams are not supported");
        }
        if (s.sleepClause && !caps.sleepClause()) {
            errors.add("Sleep clause is not supported");
        }
        if (s.endlessBattleClause && !caps.endlessClause()) {
            errors.add("Endless battle clause is not supported");
        }
        BattleSettings defaults = new BattleSettings();
        if (!caps.opponentInfo() && (s.hideOpponentInfo != defaults.hideOpponentInfo
                || s.showItems != defaults.showItems
                || s.showAbilities != defaults.showAbilities)) {
            errors.add("Opponent information options are not supported");
        }
        if (s.allowSpectators && !caps.spectators()) {
            errors.add("Spectators are not supported");
        }
        if ((s.freezeClause || s.inverseBattle || s.terastalClause || s.megaRayquazaClause) && !caps.showdownRules()) {
            errors.add("Battle rule clauses are not supported");
        }
        if (s.abilityClause < 0 || s.abilityClause > 6) {
            errors.add("Ability clause limit must be between 0 and 6");
        }
        if (s.maxTotalLevel != 0 && (s.maxTotalLevel < 6 || s.maxTotalLevel > 600)) {
            errors.add("Max total level must be off or between 6 and 600");
        }
        if (s.nfeClause && (s.notFullyEvolved || s.littleCup)) {
            errors.add("NFE clause conflicts with Not Fully Evolved and Little Cup");
        }
        Map<String, Object> actual = s.asMap();
        Map<String, Object> baseline = c.defaultSettings.asMap();
        if (!serverManaged) {
            for (String key : c.disabledOptions) {
                if (s.randomTeams && c.randomBattlesMenuEnabled && key.equals("randomTeams")) {
                    continue;
                }
                if (actual.containsKey(key) && !Objects.equals(actual.get(key), baseline.get(key))) {
                    errors.add("Option locked by the server: " + key);
                }
            }
        }
        return errors;
    }
}
