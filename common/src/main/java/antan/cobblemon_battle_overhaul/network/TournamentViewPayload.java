package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TournamentViewPayload(String json) implements CustomPacketPayload {
    public static final Type<TournamentViewPayload> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "tournament_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TournamentViewPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUtf(value.json, 1 << 20),
            buf -> new TournamentViewPayload(buf.readUtf(1 << 20)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
