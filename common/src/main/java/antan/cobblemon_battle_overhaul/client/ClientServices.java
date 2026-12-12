package antan.cobblemon_battle_overhaul.client;

import antan.cobblemon_battle_overhaul.platform.NetworkClient;
import antan.cobblemon_battle_overhaul.platform.Services;

public final class ClientServices {
    public static final NetworkClient NETWORK = Services.load(NetworkClient.class);

    private ClientServices() {
    }
}
