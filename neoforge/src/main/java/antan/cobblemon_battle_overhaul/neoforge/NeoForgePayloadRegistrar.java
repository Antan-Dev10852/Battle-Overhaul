package antan.cobblemon_battle_overhaul.neoforge;

import antan.cobblemon_battle_overhaul.network.PayloadRegistrar;
import antan.cobblemon_battle_overhaul.network.PayloadRouter;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class NeoForgePayloadRegistrar implements PayloadRegistrar {
    private final net.neoforged.neoforge.network.registration.PayloadRegistrar delegate;

    public NeoForgePayloadRegistrar(RegisterPayloadHandlersEvent event) {
        this.delegate = event.registrar("1").optional();
    }

    @Override
    public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                                                         StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        delegate.playToServer(type, codec, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                PayloadRouter.handleServer(payload, player);
            }
        });
    }

    @Override
    public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type,
                                                         StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        delegate.playToClient(type, codec, (payload, context) -> PayloadRouter.handleClient(payload));
    }
}
