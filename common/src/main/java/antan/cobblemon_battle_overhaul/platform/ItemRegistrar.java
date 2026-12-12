package antan.cobblemon_battle_overhaul.platform;

import java.util.function.Supplier;
import net.minecraft.world.item.Item;

public interface ItemRegistrar {
    Supplier<Item> register(String path, Supplier<Item> factory);
}
