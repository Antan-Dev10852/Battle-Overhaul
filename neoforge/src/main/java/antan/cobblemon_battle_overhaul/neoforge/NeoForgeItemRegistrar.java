package antan.cobblemon_battle_overhaul.neoforge;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.platform.ItemRegistrar;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeItemRegistrar implements ItemRegistrar {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, CobblemonBattleOverhaul.MOD_ID);

    public static void attach(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }

    @Override
    public Supplier<Item> register(String path, Supplier<Item> factory) {
        return ITEMS.register(path, factory);
    }
}
