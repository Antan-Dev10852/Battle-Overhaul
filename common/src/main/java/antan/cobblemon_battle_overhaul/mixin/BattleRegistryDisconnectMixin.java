package antan.cobblemon_battle_overhaul.mixin;

import com.cobblemon.mod.common.battles.BattleRegistry;
import antan.cobblemon_battle_overhaul.battle.BattleLauncher;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BattleRegistry.class)
public abstract class BattleRegistryDisconnectMixin {
    @Inject(
            method = "onPlayerDisconnect(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void cobblemonBattleOverhaul$preserveManagedBattle(ServerPlayer player, CallbackInfo ci) {
        if (BattleLauncher.suspendForReconnect(player)) {
            ci.cancel();
        }
    }
}
