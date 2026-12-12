package antan.cobblemon_battle_overhaul.platform;

import java.nio.file.Path;

public interface Platform {
    String loaderName();

    Path configDir();

    boolean isModLoaded(String modId);

    boolean isDevelopmentEnvironment();
}
