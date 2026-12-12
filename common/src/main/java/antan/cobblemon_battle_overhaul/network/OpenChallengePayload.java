package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenChallengePayload(int mode, UUID target, String targetName, String presetName, String contextJson)
        implements CustomPacketPayload {
    public static final Type<OpenChallengePayload> ID = new Type<>(CobblemonBattleOverhaul.id("open_challenge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenChallengePayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeVarInt(value.mode());
                buf.writeUUID(value.target());
                buf.writeUtf(value.targetName(), 64);
                buf.writeUtf(value.presetName(), 64);
                buf.writeUtf(value.contextJson(), Payloads.MAX_S2C);
            },
            buf -> new OpenChallengePayload(buf.readVarInt(), buf.readUUID(), buf.readUtf(64),
                    buf.readUtf(64), buf.readUtf(Payloads.MAX_S2C)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
