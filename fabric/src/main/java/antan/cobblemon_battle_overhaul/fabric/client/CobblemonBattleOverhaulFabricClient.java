package antan.cobblemon_battle_overhaul.fabric.client;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.client.CobblemonBattleOverhaulClient;
import antan.cobblemon_battle_overhaul.client.PokemonIcons;
import antan.cobblemon_battle_overhaul.network.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class CobblemonBattleOverhaulFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Payloads.forEachClientType(new FabricClientReceiverRegistrar());
        CobblemonBattleOverhaulClient.init();
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return CobblemonBattleOverhaul.id("pokemon_icons");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager manager) {
                        PokemonIcons.invalidate();
                    }
                });
    }
}
