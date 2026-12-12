package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PresetListPayload(boolean open, String contextJson) implements CustomPacketPayload {
    public static final Type<PresetListPayload> ID = new Type<>(CobblemonBattleOverhaul.id("preset_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PresetListPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeBoolean(value.open());
                buf.writeUtf(value.contextJson(), Payloads.MAX_S2C);
            },
            buf -> new PresetListPayload(buf.readBoolean(), buf.readUtf(Payloads.MAX_S2C)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
