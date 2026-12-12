package antan.cobblemon_battle_overhaul.fabric;

import antan.cobblemon_battle_overhaul.network.PayloadRegistrar;
import antan.cobblemon_battle_overhaul.network.PayloadRouter;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class FabricPayloadRegistrar implements PayloadRegistrar {
    @Override
    public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                                                         StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        PayloadTypeRegistry.playC2S().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type,
                (payload, context) -> PayloadRouter.handleServer(payload, context.player()));
    }

    @Override
    public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type,
                                                         StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        PayloadTypeRegistry.playS2C().register(type, codec);
    }
}
