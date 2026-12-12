package antan.cobblemon_battle_overhaul.network;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class PayloadRouter {
    private static final Map<CustomPacketPayload.Type<?>, BiConsumer<CustomPacketPayload, ServerPlayer>> SERVER =
            new ConcurrentHashMap<>();
    private static final Map<CustomPacketPayload.Type<?>, Consumer<CustomPacketPayload>> CLIENT =
            new ConcurrentHashMap<>();

    private PayloadRouter() {
    }

    public static <T extends CustomPacketPayload> void onServer(Class<T> payloadClass,
                                                                CustomPacketPayload.Type<T> type,
                                                                BiConsumer<T, ServerPlayer> handler) {
        SERVER.put(type, (payload, player) -> handler.accept(payloadClass.cast(payload), player));
    }

    public static <T extends CustomPacketPayload> void onClient(Class<T> payloadClass,
                                                                CustomPacketPayload.Type<T> type,
                                                                Consumer<T> handler) {
        CLIENT.put(type, payload -> handler.accept(payloadClass.cast(payload)));
    }

    public static void handleServer(CustomPacketPayload payload, ServerPlayer player) {
        BiConsumer<CustomPacketPayload, ServerPlayer> handler = SERVER.get(payload.type());
        if (handler == null || player == null || player.getServer() == null) {
            return;
        }
        player.getServer().execute(() -> handler.accept(payload, player));
    }

    public static void handleClient(CustomPacketPayload payload) {
        Consumer<CustomPacketPayload> handler = CLIENT.get(payload.type());
        if (handler != null) {
            handler.accept(payload);
        }
    }
}
