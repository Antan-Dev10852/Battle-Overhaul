package antan.cobblemon_battle_overhaul.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface ClientReceiverRegistrar {
    <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type);
}
