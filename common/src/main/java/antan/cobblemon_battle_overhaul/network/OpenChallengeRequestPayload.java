package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenChallengeRequestPayload(UUID target) implements CustomPacketPayload {
    public static final Type<OpenChallengeRequestPayload> ID = new Type<>(CobblemonBattleOverhaul.id("open_challenge_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenChallengeRequestPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUUID(value.target()),
            buf -> new OpenChallengeRequestPayload(buf.readUUID()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
