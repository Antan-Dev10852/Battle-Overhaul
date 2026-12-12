package antan.cobblemon_battle_overhaul.battle;

import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Capabilities;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public class InvitationOnlyBackend implements BattleBackend {
    private static final Capabilities CAPABILITIES = new Capabilities(
            Set.of(BattleFormat.NORMAL, BattleFormat.SINGLE, BattleFormat.DOUBLE),
            false, false, false, false, false, false, false, false, false, false);

    @Override
    public Capabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public boolean isInBattle(ServerPlayer player) {
        return false;
    }

    @Override
    public Optional<List<TeamMember>> teamOf(ServerPlayer player) {
        return Optional.empty();
    }

    @Override
    public void start(ServerPlayer first, ServerPlayer second, BattleSettings settings) {
        Component message = Component.literal("Challenge accepted. No battle engine backend is registered, so no battle was started.")
                .withStyle(ChatFormatting.GOLD);
        first.sendSystemMessage(message);
        second.sendSystemMessage(message);
    }
}
