package antan.cobblemon_battle_overhaul.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public interface NetworkServer {
    void send(ServerPlayer player, CustomPacketPayload payload);
}
