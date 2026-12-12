package antan.cobblemon_battle_overhaul.fabric;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.command.BattleCommand;
import antan.cobblemon_battle_overhaul.network.Payloads;
import antan.cobblemon_battle_overhaul.platform.ServerEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class CobblemonBattleOverhaulFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Payloads.register(new FabricPayloadRegistrar());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                BattleCommand.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(ServerEvents::onServerTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ServerEvents.onPlayerJoin(handler.getPlayer(), server));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ServerEvents.onPlayerDisconnect(handler.getPlayer(), server));
        CobblemonBattleOverhaul.init();
    }
}
