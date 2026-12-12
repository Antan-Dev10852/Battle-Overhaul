package antan.cobblemon_battle_overhaul.tournament;

import antan.cobblemon_battle_overhaul.item.BattleInformationViewerItem;
import antan.cobblemon_battle_overhaul.item.TournamentCreatorItem;
import antan.cobblemon_battle_overhaul.item.TournamentDisplayItem;
import antan.cobblemon_battle_overhaul.platform.Services;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

public final class TournamentItems {
    public static final Supplier<Item> TOURNAMENT_DISPLAY = Services.ITEMS.register("tournament_display",
            () -> new TournamentDisplayItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> BATTLE_INFORMATION_VIEWER = Services.ITEMS.register(
            "battle_information_viewer",
            () -> new BattleInformationViewerItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> TOURNAMENT_CREATOR = Services.ITEMS.register("tournament_creator",
            () -> new TournamentCreatorItem(new Item.Properties().stacksTo(1)));

    private TournamentItems() {
    }

    public static void initialize() {
    }
}
