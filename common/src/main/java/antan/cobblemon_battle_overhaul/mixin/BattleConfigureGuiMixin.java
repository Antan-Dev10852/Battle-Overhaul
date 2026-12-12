package antan.cobblemon_battle_overhaul.mixin;

import antan.cobblemon_battle_overhaul.client.ClientServices;
import antan.cobblemon_battle_overhaul.network.OpenChallengeRequestPayload;
import antan.cobblemon_battle_overhaul.screen.LoadingScreen;
import com.cobblemon.mod.common.client.battle.ClientBattleChallenge;
import com.cobblemon.mod.common.client.battle.ClientTeamRequest;
import com.cobblemon.mod.common.client.gui.interact.battleRequest.BattleConfigureGUI;
import com.cobblemon.mod.common.net.messages.client.PlayerInteractOptionsPacket;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BattleConfigureGUI.class)
public abstract class BattleConfigureGuiMixin {
    @Shadow(remap = false)
    @Final
    private PlayerInteractOptionsPacket packet;

    @Shadow(remap = false)
    @Final
    private ClientBattleChallenge activeRequest;

    @Shadow(remap = false)
    @Final
    private ClientTeamRequest activeTeamRequest;

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void cobblemonBattleOverhaul$redirect(CallbackInfo ci) {
        if (activeRequest != null || activeTeamRequest != null || packet.getTargetId() == null) {
            return;
        }
        if (!ClientServices.NETWORK.canSend(OpenChallengeRequestPayload.ID)) {
            return;
        }
        ci.cancel();
        ClientServices.NETWORK.send(new OpenChallengeRequestPayload(packet.getTargetId()));
        Minecraft minecraft = Minecraft.getInstance();
        Object self = this;
        minecraft.tell(() -> {
            if (minecraft.screen == self) {
                minecraft.setScreen(new LoadingScreen());
            }
        });
    }
}
