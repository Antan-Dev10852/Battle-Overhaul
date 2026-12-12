package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TournamentActionPayload(String action, String tournamentId, String argument) implements CustomPacketPayload {
    public static final Type<TournamentActionPayload> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "tournament_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TournamentActionPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUtf(value.action, 64);
                buf.writeUtf(value.tournamentId, 128);
                buf.writeUtf(value.argument, 128);
            },
            buf -> new TournamentActionPayload(buf.readUtf(64), buf.readUtf(128), buf.readUtf(128)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
