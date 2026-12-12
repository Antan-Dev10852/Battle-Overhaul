package antan.cobblemon_battle_overhaul.platform;

import java.util.ServiceLoader;

public final class Services {
    public static final Platform PLATFORM = load(Platform.class);
    public static final NetworkServer NETWORK_SERVER = load(NetworkServer.class);
    public static final ItemRegistrar ITEMS = load(ItemRegistrar.class);

    private Services() {
    }

    public static <T> T load(Class<T> type) {
        return ServiceLoader.load(type, Services.class.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing platform service for " + type.getName()));
    }
}
