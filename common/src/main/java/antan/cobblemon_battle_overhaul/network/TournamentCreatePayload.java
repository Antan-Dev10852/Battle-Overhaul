package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TournamentCreatePayload(String draftJson) implements CustomPacketPayload {
    public static final Type<TournamentCreatePayload> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "tournament_create"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TournamentCreatePayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUtf(value.draftJson, 1 << 20),
            buf -> new TournamentCreatePayload(buf.readUtf(1 << 20)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
