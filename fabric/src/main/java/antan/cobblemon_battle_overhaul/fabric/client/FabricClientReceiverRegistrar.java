package antan.cobblemon_battle_overhaul.fabric.client;

import antan.cobblemon_battle_overhaul.network.ClientReceiverRegistrar;
import antan.cobblemon_battle_overhaul.network.PayloadRouter;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class FabricClientReceiverRegistrar implements ClientReceiverRegistrar {
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> PayloadRouter.handleClient(payload));
    }
}
