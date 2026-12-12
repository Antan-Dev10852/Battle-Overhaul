package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TeamPreviewPayload(String json) implements CustomPacketPayload {
    public static final Type<TeamPreviewPayload> ID = new Type<>(CobblemonBattleOverhaul.id("team_preview"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamPreviewPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUtf(value.json(), Payloads.MAX_S2C),
            buf -> new TeamPreviewPayload(buf.readUtf(Payloads.MAX_S2C)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
