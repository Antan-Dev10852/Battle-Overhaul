package antan.cobblemon_battle_overhaul.rules;

import java.util.ArrayList;
import java.util.List;

public final class RuleSummary {
    private RuleSummary() {
    }

    public static List<String> lines(BattleSettings s) {
        List<String> out = new ArrayList<>();
        out.add("Format: " + s.format.display());
        out.add("Team size: " + s.teamSize + " of " + s.maxPokemonPerTeam);
        out.add("Level cap: " + (s.levelCap == 0 ? "Off" : String.valueOf(s.levelCap)));
        if (s.normalizeLevel != 0) {
            out.add("Normalized level: " + s.normalizeLevel);
        }
        if (s.setMode) {
            out.add("Set mode: On");
        }
        out.add("Turn timer: " + timer(s.turnTimerSeconds));
        out.add("Player time: " + timer(s.playerTimerSeconds));
        out.add("Battle time: " + timer(s.battleTimerSeconds));
        if (!s.monotype.isEmpty()) {
            out.add("Monotype: " + (s.monotype.equals("any") ? "Same type" : s.monotype));
        }
        out.add("Legendary: " + yes(s.allowLegendary));
        out.add("Mythical: " + yes(s.allowMythical));
        out.add("Paradox: " + yes(s.allowParadox));
        out.add("Duplicate species: " + yes(s.allowDuplicateSpecies));
        out.add("Duplicate items: " + yes(s.allowDuplicateItems));
        out.add("Held items: " + yes(s.allowHeldItems));
        list(out, "Banned species", s.bannedSpecies);
        list(out, "Banned types", s.bannedTypes);
        list(out, "Banned abilities", s.bannedAbilities);
        list(out, "Banned moves", s.bannedMoves);
        List<String> clauses = new ArrayList<>();
        flag(clauses, "Species", s.speciesClause);
        flag(clauses, "Item", s.itemClause);
        flag(clauses, "Double Item", s.doubleItemClause);
        if (s.abilityClause > 0) {
            clauses.add("Ability " + s.abilityClause);
        }
        flag(clauses, "Sleep", s.sleepClause);
        flag(clauses, "Evasion", s.evasionClause);
        flag(clauses, "Evasion Moves", s.evasionMovesClause);
        flag(clauses, "Evasion Abilities", s.evasionAbilitiesClause);
        flag(clauses, "Evasion Items", s.evasionItemsClause);
        flag(clauses, "Accuracy Moves", s.accuracyMovesClause);
        flag(clauses, "OHKO", s.ohkoClause);
        flag(clauses, "Sleep Moves", s.sleepMovesClause);
        flag(clauses, "Gravity Sleep", s.gravitySleepClause);
        flag(clauses, "Moody", s.moodyClause);
        flag(clauses, "Swagger", s.swaggerClause);
        flag(clauses, "Baton Pass", s.batonPassClause);
        flag(clauses, "Z-Move", s.zMoveClause);
        flag(clauses, "Gems", s.gemsClause);
        flag(clauses, "Little Cup", s.littleCup);
        flag(clauses, "Not Fully Evolved", s.notFullyEvolved);
        flag(clauses, "NFE", s.nfeClause);
        if (s.maxTotalLevel > 0) {
            clauses.add("Max Total Level " + s.maxTotalLevel);
        }
        flag(clauses, "Freeze", s.freezeClause);
        flag(clauses, "Endless Battle", s.endlessBattleClause);
        flag(clauses, "Inverse", s.inverseBattle);
        flag(clauses, "Terastal", s.terastalClause);
        flag(clauses, "Mega Rayquaza", s.megaRayquazaClause);
        list(out, "Clauses", clauses);
        if (s.teamPreview) {
            out.add("Team preview: Yes");
        }
        if (s.randomTeams) {
            out.add("Random teams: Generated for this battle");
            out.add("Original parties: Untouched");
        }
        if (s.allowSpectators) {
            out.add("Spectators: Allowed");
        }
        return out;
    }

    private static String timer(int seconds) {
        if (seconds <= 0) return "Off";
        if (seconds < 60) return seconds + "s";
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static String yes(boolean value) {
        return value ? "Yes" : "No";
    }

    private static void flag(List<String> out, String label, boolean value) {
        if (value) {
            out.add(label);
        }
    }

    private static void list(List<String> out, String label, List<String> values) {
        if (!values.isEmpty()) {
            out.add(label + ": " + String.join(", ", values));
        }
    }
}
