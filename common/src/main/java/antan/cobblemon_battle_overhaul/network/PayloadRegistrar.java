package antan.cobblemon_battle_overhaul.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface PayloadRegistrar {
    <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                                                  StreamCodec<RegistryFriendlyByteBuf, T> codec);

    <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type,
                                                  StreamCodec<RegistryFriendlyByteBuf, T> codec);
}
