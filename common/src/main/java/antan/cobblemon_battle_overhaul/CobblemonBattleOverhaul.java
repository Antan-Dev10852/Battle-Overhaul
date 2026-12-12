package antan.cobblemon_battle_overhaul;

import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.battle.CobblemonBackend;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.network.ServerReceivers;
import antan.cobblemon_battle_overhaul.platform.Services;
import antan.cobblemon_battle_overhaul.tournament.TournamentItems;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CobblemonBattleOverhaul {
    public static final String MOD_ID = "cobblemon_battle_overhaul";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static boolean initialized;

    private CobblemonBattleOverhaul() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ConfigManager.load();
        EloManager.initialize();
        TournamentItems.initialize();
        TournamentManager.initialize();
        BattleRuntime.setBackend(new CobblemonBackend());
        CobblemonBackend.registerEvents();
        ServerReceivers.register();
        LOGGER.info("Initialized {} on {}", MOD_ID, Services.PLATFORM.loaderName());
    }
}
