package antan.cobblemon_battle_overhaul.fabric;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.platform.ItemRegistrar;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

public final class FabricItemRegistrar implements ItemRegistrar {
    @Override
    public Supplier<Item> register(String path, Supplier<Item> factory) {
        Item item = Registry.register(BuiltInRegistries.ITEM, CobblemonBattleOverhaul.id(path), factory.get());
        return () -> item;
    }
}
