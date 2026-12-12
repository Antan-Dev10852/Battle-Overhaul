package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PresetActionPayload(int action, String name, String settingsJson) implements CustomPacketPayload {
    public static final int SAVE = 0;
    public static final int DELETE = 1;
    public static final int LIST = 2;
    public static final int SAVE_SERVER = 3;
    public static final int CREATE_SERVER = 4;
    public static final int DELETE_SERVER = 5;

    public static final Type<PresetActionPayload> ID = new Type<>(CobblemonBattleOverhaul.id("preset_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PresetActionPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeVarInt(value.action());
                buf.writeUtf(value.name(), 64);
                buf.writeUtf(value.settingsJson(), 32000);
            },
            buf -> new PresetActionPayload(buf.readVarInt(), buf.readUtf(64), buf.readUtf(32000)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
