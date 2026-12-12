package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record InvitationPayload(UUID challenger, String challengerName, String settingsJson, int secondsLeft,
                                String contextJson, boolean openScreen) implements CustomPacketPayload {
    public static final Type<InvitationPayload> ID = new Type<>(CobblemonBattleOverhaul.id("invitation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InvitationPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUUID(value.challenger());
                buf.writeUtf(value.challengerName(), 64);
                buf.writeUtf(value.settingsJson(), 32000);
                buf.writeVarInt(value.secondsLeft());
                buf.writeUtf(value.contextJson(), Payloads.MAX_S2C);
                buf.writeBoolean(value.openScreen());
            },
            buf -> new InvitationPayload(buf.readUUID(), buf.readUtf(64), buf.readUtf(32000),
                    buf.readVarInt(), buf.readUtf(Payloads.MAX_S2C), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
