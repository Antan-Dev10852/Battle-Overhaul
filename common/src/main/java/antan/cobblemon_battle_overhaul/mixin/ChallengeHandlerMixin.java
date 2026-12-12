package antan.cobblemon_battle_overhaul.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.server.BattleChallengePacket;
import com.cobblemon.mod.common.net.serverhandling.ChallengeHandler;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChallengeHandler.class)
public abstract class ChallengeHandlerMixin {
    @Inject(
            method = "handle(Lcom/cobblemon/mod/common/net/messages/server/BattleChallengePacket;Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void cobblemonBattleOverhaul$openChallengeMenu(BattleChallengePacket packet, MinecraftServer server,
                                                           ServerPlayer player, CallbackInfo ci) {
        if (!ConfigManager.get().enabled) {
            return;
        }
        Entity target = player.level().getEntity(packet.getTargetedEntityId());
        ServerPlayer opponent = null;
        if (target instanceof ServerPlayer targetPlayer) {
            opponent = targetPlayer;
        } else if (target instanceof PokemonEntity pokemonEntity
                && pokemonEntity.getOwner() instanceof ServerPlayer owner) {
            opponent = owner;
        }
        if (opponent == null) {
            return;
        }
        ChallengeManager.openConfig(player, opponent);
        ci.cancel();
    }
}
