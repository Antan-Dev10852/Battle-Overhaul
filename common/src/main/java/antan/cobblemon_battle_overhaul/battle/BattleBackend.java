package antan.cobblemon_battle_overhaul.battle;

import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Capabilities;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

public interface BattleBackend {
    Capabilities capabilities();

    boolean isInBattle(ServerPlayer player);

    Optional<List<TeamMember>> teamOf(ServerPlayer player);

    void start(ServerPlayer first, ServerPlayer second, BattleSettings settings);

    default List<PreviewEntry> partyOverview(ServerPlayer player) {
        return List.of();
    }
}
