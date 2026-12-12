package antan.cobblemon_battle_overhaul.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface NetworkClient {
    void send(CustomPacketPayload payload);

    boolean canSend(CustomPacketPayload.Type<?> type);
}
