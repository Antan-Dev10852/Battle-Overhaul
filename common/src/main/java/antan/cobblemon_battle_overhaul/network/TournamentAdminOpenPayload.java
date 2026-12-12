package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TournamentAdminOpenPayload(String contextJson, String adminJson) implements CustomPacketPayload {
    public static final Type<TournamentAdminOpenPayload> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(CobblemonBattleOverhaul.MOD_ID, "tournament_admin_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TournamentAdminOpenPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeUtf(value.contextJson, 1 << 20);
                buf.writeUtf(value.adminJson, 1 << 20);
            },
            buf -> new TournamentAdminOpenPayload(buf.readUtf(1 << 20), buf.readUtf(1 << 20)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
