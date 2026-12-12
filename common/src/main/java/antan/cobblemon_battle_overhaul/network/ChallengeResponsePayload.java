package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ChallengeResponsePayload(UUID challenger, int action, String settingsJson) implements CustomPacketPayload {
    public static final int ACCEPT = 0;
    public static final int DECLINE = 1;
    public static final int COUNTER = 2;

    public static final Type<ChallengeResponsePayload> ID = new Type<>(CobblemonBattleOverhaul.id("challenge_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeResponsePayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUUID(value.challenger());
                buf.writeVarInt(value.action());
                buf.writeUtf(value.settingsJson(), 32000);
            },
            buf -> new ChallengeResponsePayload(buf.readUUID(), buf.readVarInt(), buf.readUtf(32000)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
