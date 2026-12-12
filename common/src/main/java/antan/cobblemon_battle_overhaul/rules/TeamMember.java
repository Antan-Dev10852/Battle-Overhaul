package antan.cobblemon_battle_overhaul.rules;

import java.util.List;
import java.util.Set;

public record TeamMember(
        String species,
        List<String> types,
        String ability,
        String heldItem,
        int level,
        List<String> moves,
        Set<String> labels,
        boolean canEvolve,
        boolean hasPreEvolution) {
}
