package antan.cobblemon_battle_overhaul.neoforge;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.command.BattleCommand;
import antan.cobblemon_battle_overhaul.network.Payloads;
import antan.cobblemon_battle_overhaul.platform.ServerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(CobblemonBattleOverhaul.MOD_ID)
public final class CobblemonBattleOverhaulNeoForge {
    public CobblemonBattleOverhaulNeoForge(IEventBus modEventBus) {
        NeoForgeItemRegistrar.attach(modEventBus);
        modEventBus.addListener(CobblemonBattleOverhaulNeoForge::registerPayloads);
        NeoForge.EVENT_BUS.addListener(CobblemonBattleOverhaulNeoForge::registerCommands);
        NeoForge.EVENT_BUS.addListener(CobblemonBattleOverhaulNeoForge::onServerTick);
        NeoForge.EVENT_BUS.addListener(CobblemonBattleOverhaulNeoForge::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(CobblemonBattleOverhaulNeoForge::onPlayerLoggedOut);
        CobblemonBattleOverhaul.init();
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        Payloads.register(new NeoForgePayloadRegistrar(event));
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        BattleCommand.register(event.getDispatcher());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        ServerEvents.onServerTick(event.getServer());
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerEvents.onPlayerJoin(player, player.getServer());
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerEvents.onPlayerDisconnect(player, player.getServer());
        }
    }
}
