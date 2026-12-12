package antan.cobblemon_battle_overhaul.rules;

import antan.cobblemon_battle_overhaul.config.BattleConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TeamValidator {
    private static final Set<String> OHKO_MOVES = Set.of("fissure", "guillotine", "horndrill", "sheercold");
    private static final Set<String> EVASION_MOVES = Set.of("doubleteam", "minimize");
    private static final Set<String> EVASION_ABILITIES = Set.of("sandveil", "snowcloak");
    private static final Set<String> EVASION_ITEMS = Set.of("brightpowder", "laxincense");
    private static final Set<String> ACCURACY_MOVES = Set.of("flash", "kinesis", "leaftornado", "mirrorshot",
            "mudbomb", "mudslap", "muddywater", "nightdaze", "octazooka", "sandattack", "smokescreen");
    private static final Set<String> SLEEP_MOVES = Set.of("darkvoid", "grasswhistle", "hypnosis", "lovelykiss",
            "sing", "sleeppowder", "spore", "yawn");
    private static final Set<String> GRAVITY_SLEEP_MOVES = Set.of("darkvoid", "grasswhistle", "hypnosis",
            "lovelykiss", "sing", "sleeppowder");

    private TeamValidator() {
    }

    public static List<String> validate(List<TeamMember> team, BattleSettings s, BattleConfig c) {
        List<String> errors = new ArrayList<>();
        if (team.size() < s.teamSize) {
            errors.add("Team needs at least " + s.teamSize + " Pokemon");
        }
        if (team.size() > s.maxPokemonPerTeam) {
            errors.add("Team has more than " + s.maxPokemonPerTeam + " Pokemon");
        }
        Set<String> bannedSpecies = Names.keySet(s.bannedSpecies);
        bannedSpecies.addAll(Names.keySet(c.bannedSpecies));
        Set<String> bannedTypes = Names.keySet(s.bannedTypes);
        Set<String> bannedAbilities = Names.keySet(s.bannedAbilities);
        bannedAbilities.addAll(Names.keySet(c.bannedAbilities));
        Set<String> bannedMoves = Names.keySet(s.bannedMoves);
        bannedMoves.addAll(Names.keySet(c.bannedMoves));
        Set<String> bannedItems = Names.keySet(c.bannedItems);
        bannedItems.addAll(Names.keySet(s.bannedItems));
        Set<String> allowedSpecies = Names.keySet(c.allowedSpecies);
        if (s.ohkoClause) {
            bannedMoves.addAll(OHKO_MOVES);
        }
        if (s.evasionClause || s.evasionMovesClause) {
            bannedMoves.addAll(EVASION_MOVES);
        }
        if (s.evasionClause || s.evasionAbilitiesClause) {
            bannedAbilities.addAll(EVASION_ABILITIES);
        }
        if (s.evasionClause || s.evasionItemsClause) {
            bannedItems.addAll(EVASION_ITEMS);
        }
        if (s.accuracyMovesClause) {
            bannedMoves.addAll(ACCURACY_MOVES);
        }
        if (s.sleepMovesClause) {
            bannedMoves.addAll(SLEEP_MOVES);
        }
        if (s.swaggerClause) {
            bannedMoves.add("swagger");
        }
        if (s.moodyClause) {
            bannedAbilities.add("moody");
        }
        boolean uniqueSpecies = !s.allowDuplicateSpecies || s.speciesClause;
        boolean uniqueItems = !s.allowDuplicateItems || s.itemClause;
        Set<String> seenSpecies = new HashSet<>();
        Map<String, Integer> itemCounts = new HashMap<>();
        Map<String, Integer> abilityCounts = new HashMap<>();
        Set<String> allMoves = new HashSet<>();
        int batonPassers = 0;
        for (TeamMember member : team) {
            String name = member.species();
            String species = Names.key(name);
            if (!allowedSpecies.isEmpty() && !allowedSpecies.contains(species)) {
                errors.add(name + " is not on the allowed species list");
            }
            if (bannedSpecies.contains(species)) {
                errors.add(name + " is banned");
            }
            Set<String> labels = Names.keySet(member.labels());
            if (!s.allowLegendary && labels.contains("legendary")) {
                errors.add(name + " is legendary");
            }
            if (!s.allowMythical && labels.contains("mythical")) {
                errors.add(name + " is mythical");
            }
            if (!s.allowParadox && labels.contains("paradox")) {
                errors.add(name + " is a paradox Pokemon");
            }
            String item = Names.key(member.heldItem());
            if (!item.isEmpty()) {
                if (!s.allowHeldItems) {
                    errors.add("Held items are not allowed (" + name + ")");
                }
                if (bannedItems.contains(item)) {
                    errors.add(name + " holds a banned item");
                }
                if (s.zMoveClause && item.endsWith("iumz")) {
                    errors.add(name + " holds a Z-Crystal");
                }
                if (s.gemsClause && item.endsWith("gem")) {
                    errors.add(name + " holds a Gem");
                }
                int count = itemCounts.merge(item, 1, Integer::sum);
                if (uniqueItems && count > 1) {
                    errors.add("Duplicate held item on " + name);
                }
                if (s.doubleItemClause && count > 2) {
                    errors.add("More than two of the same held item (" + name + ")");
                }
            }
            for (String type : member.types()) {
                if (bannedTypes.contains(Names.key(type))) {
                    errors.add(name + " has a banned type: " + type);
                }
            }
            String ability = Names.key(member.ability());
            if (bannedAbilities.contains(ability)) {
                errors.add(name + " has a banned ability");
            }
            if (s.abilityClause > 0 && !ability.isEmpty()) {
                int count = abilityCounts.merge(ability, 1, Integer::sum);
                if (count > s.abilityClause) {
                    errors.add("More than " + s.abilityClause + " Pokemon with the ability " + member.ability());
                }
            }
            boolean knowsBatonPass = false;
            for (String move : member.moves()) {
                String key = Names.key(move);
                allMoves.add(key);
                if (key.equals("batonpass")) {
                    knowsBatonPass = true;
                }
                if (bannedMoves.contains(key)) {
                    errors.add(name + " knows a banned move: " + move);
                }
            }
            if (knowsBatonPass) {
                batonPassers++;
            }
            if (s.levelCap > 0 && s.normalizeLevel == 0 && member.level() > s.levelCap) {
                errors.add(name + " exceeds the level cap of " + s.levelCap);
            }
            if (s.littleCup) {
                if (member.hasPreEvolution() || !member.canEvolve()) {
                    errors.add(name + " is not a basic Pokemon that can evolve");
                }
                if (member.level() > 5 && s.normalizeLevel == 0) {
                    errors.add(name + " is above level 5");
                }
            }
            if (s.notFullyEvolved && !member.canEvolve()) {
                errors.add(name + " cannot evolve");
            }
            if (s.nfeClause && member.canEvolve()) {
                errors.add(name + " is not fully evolved");
            }
            if (uniqueSpecies && !seenSpecies.add(species)) {
                errors.add("Duplicate species: " + name);
            }
        }
        if (s.batonPassClause && batonPassers > 1) {
            errors.add("Only one Pokemon may know Baton Pass");
        }
        if (s.gravitySleepClause && allMoves.contains("gravity")) {
            for (String move : GRAVITY_SLEEP_MOVES) {
                if (allMoves.contains(move)) {
                    errors.add("Gravity cannot be combined with " + move + " on the same team");
                }
            }
        }
        if (s.maxTotalLevel > 0 && !team.isEmpty()) {
            List<Integer> levels = new ArrayList<>();
            for (TeamMember member : team) {
                levels.add(s.normalizeLevel > 0 ? s.normalizeLevel : member.level());
            }
            Collections.sort(levels);
            int total = 0;
            for (int i = 0; i < Math.min(s.teamSize, levels.size()); i++) {
                total += levels.get(i);
            }
            if (total > s.maxTotalLevel) {
                errors.add("Total level " + total + " exceeds the limit of " + s.maxTotalLevel);
            }
        }
        if (!s.monotype.isEmpty() && !team.isEmpty()) {
            if (s.monotype.equals("any")) {
                Set<String> shared = null;
                for (TeamMember member : team) {
                    Set<String> types = Names.keySet(member.types());
                    if (shared == null) {
                        shared = new HashSet<>(types);
                    } else {
                        shared.retainAll(types);
                    }
                }
                if (shared == null || shared.isEmpty()) {
                    errors.add("All Pokemon must share a type");
                }
            } else {
                for (TeamMember member : team) {
                    if (!Names.keySet(member.types()).contains(s.monotype)) {
                        errors.add(member.species() + " is not a " + s.monotype + " type");
                    }
                }
            }
        }
        return errors;
    }
}
