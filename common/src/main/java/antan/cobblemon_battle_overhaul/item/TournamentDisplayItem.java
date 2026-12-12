package antan.cobblemon_battle_overhaul.item;

import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class TournamentDisplayItem extends Item {
    public TournamentDisplayItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        if (!level.isClientSide() && user instanceof ServerPlayer player) {
            TournamentManager.open(player, "ACTIVE", "", "");
        }
        return InteractionResultHolder.sidedSuccess(user.getItemInHand(hand), level.isClientSide());
    }
}
