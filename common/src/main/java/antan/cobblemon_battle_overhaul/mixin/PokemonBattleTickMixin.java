package antan.cobblemon_battle_overhaul.mixin;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import antan.cobblemon_battle_overhaul.battle.BattleLauncher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PokemonBattle.class)
public abstract class PokemonBattleTickMixin {
    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void cobblemonBattleOverhaul$pauseWhileDisconnected(CallbackInfo ci) {
        if (BattleLauncher.shouldPause((PokemonBattle) (Object) this)) {
            ci.cancel();
        }
    }
}
