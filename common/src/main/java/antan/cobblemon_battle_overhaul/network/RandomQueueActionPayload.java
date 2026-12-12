package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RandomQueueActionPayload(int action, String pool) implements CustomPacketPayload {
    public static final int JOIN = 0;
    public static final int LEAVE = 1;
    public static final int STATUS = 2;
    public static final Type<RandomQueueActionPayload> ID = new Type<>(CobblemonBattleOverhaul.id("random_queue_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RandomQueueActionPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeVarInt(value.action());
                buf.writeUtf(value.pool(), 128);
            },
            buf -> new RandomQueueActionPayload(buf.readVarInt(), buf.readUtf(128)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
