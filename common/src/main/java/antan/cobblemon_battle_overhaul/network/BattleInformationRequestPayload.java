package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record BattleInformationRequestPayload(String tab, String leaderboard, int page) implements CustomPacketPayload {
    public static final Type<BattleInformationRequestPayload> ID = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "battle_information_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BattleInformationRequestPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUtf(value.tab, 32);
                buf.writeUtf(value.leaderboard, 64);
                buf.writeVarInt(value.page);
            },
            buf -> new BattleInformationRequestPayload(buf.readUtf(32), buf.readUtf(64), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
