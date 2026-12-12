package antan.cobblemon_battle_overhaul.rules;

import java.util.Set;

public record Capabilities(
        Set<BattleFormat> formats,
        boolean randomTeams,
        boolean turnTimer,
        boolean setMode,
        boolean levelNormalization,
        boolean teamPreview,
        boolean sleepClause,
        boolean endlessClause,
        boolean opponentInfo,
        boolean spectators,
        boolean showdownRules) {
}
