package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record BattleInformationPayload(String json) implements CustomPacketPayload {
    public static final Type<BattleInformationPayload> ID = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "battle_information"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BattleInformationPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUtf(value.json, 1 << 20),
            buf -> new BattleInformationPayload(buf.readUtf(1 << 20)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
