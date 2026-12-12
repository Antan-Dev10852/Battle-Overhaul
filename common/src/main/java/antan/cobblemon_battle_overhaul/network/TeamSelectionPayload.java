package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TeamSelectionPayload(List<UUID> order) implements CustomPacketPayload {
    public static final Type<TeamSelectionPayload> ID = new Type<>(CobblemonBattleOverhaul.id("team_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamSelectionPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> {
                buf.writeVarInt(value.order().size());
                for (UUID id : value.order()) {
                    buf.writeUUID(id);
                }
            },
            buf -> {
                int size = Math.min(buf.readVarInt(), 12);
                List<UUID> order = new ArrayList<>();
                for (int i = 0; i < size; i++) {
                    order.add(buf.readUUID());
                }
                return new TeamSelectionPayload(order);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
