package antan.cobblemon_battle_overhaul.neoforge;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.client.CobblemonBattleOverhaulClient;
import antan.cobblemon_battle_overhaul.client.PokemonIcons;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@Mod(value = CobblemonBattleOverhaul.MOD_ID, dist = Dist.CLIENT)
public final class CobblemonBattleOverhaulNeoForgeClient {
    public CobblemonBattleOverhaulNeoForgeClient(IEventBus modEventBus) {
        CobblemonBattleOverhaulClient.init();
        modEventBus.addListener(CobblemonBattleOverhaulNeoForgeClient::registerReloadListeners);
    }

    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        ResourceManagerReloadListener listener = manager -> PokemonIcons.invalidate();
        event.registerReloadListener(listener);
    }
}
