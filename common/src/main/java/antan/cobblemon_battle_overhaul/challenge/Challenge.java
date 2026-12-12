package antan.cobblemon_battle_overhaul.challenge;

import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import java.util.UUID;

public record Challenge(UUID from, UUID to, BattleSettings settings, long expiresAt) {
}
