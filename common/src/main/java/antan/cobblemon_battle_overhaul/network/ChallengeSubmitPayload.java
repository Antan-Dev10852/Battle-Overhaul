package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ChallengeSubmitPayload(UUID target, String settingsJson) implements CustomPacketPayload {
    public static final Type<ChallengeSubmitPayload> ID = new Type<>(CobblemonBattleOverhaul.id("challenge_submit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeSubmitPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUUID(value.target());
                buf.writeUtf(value.settingsJson(), 32000);
            },
            buf -> new ChallengeSubmitPayload(buf.readUUID(), buf.readUtf(32000)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
