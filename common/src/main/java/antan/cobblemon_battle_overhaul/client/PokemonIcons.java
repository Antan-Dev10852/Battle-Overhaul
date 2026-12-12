package antan.cobblemon_battle_overhaul.client;

import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.Names;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;

public final class PokemonIcons {
    private static final String NAMESPACE = "xaerominimap";
    private static final String REGULAR = "entity/icon/sprite/alpha/regular_raw";
    private static final String REGULAR_MARKED = "entity/icon/sprite/alpha/regular";
    private static final String SHINY = "entity/icon/sprite/alpha/shiny_raw";
    private static final String SHINY_MARKED = "entity/icon/sprite/alpha/shiny";
    private static final ResourceLocation POKEBALL = ResourceLocation.fromNamespaceAndPath("cobblemon_battle_overhaul", "textures/gui/sprites/pokeball.png");
    private static final ResourceLocation POKEBALL_SELECTED = ResourceLocation.fromNamespaceAndPath("cobblemon_battle_overhaul", "textures/gui/sprites/pokeball_selected.png");
    private static final ResourceLocation POKEBALL_SHINY = ResourceLocation.fromNamespaceAndPath("cobblemon_battle_overhaul", "textures/gui/sprites/pokeball_shiny.png");
    private static final ResourceLocation POKEBALL_MINIOR = ResourceLocation.fromNamespaceAndPath("cobblemon_battle_overhaul", "textures/gui/sprites/pokeball_minior.png");
    private static final Map<String, String> FORM_ALIASES = Map.of(
            "alola", "alolan",
            "galar", "galarian",
            "hisui", "hisuian",
            "paldea", "paldean");

    private record IconTexture(String name, ResourceLocation id) {
    }

    private record Index(Map<Integer, List<IconTexture>> regular, Map<Integer, List<IconTexture>> shiny) {
    }

    private static volatile Index index;
    private static final AtomicBoolean BUILDING = new AtomicBoolean();
    private static volatile int generation;

    private PokemonIcons() {
    }

    public static void invalidate() {
        generation++;
        index = null;
        BUILDING.set(false);
    }

    private static void startIndexing() {
        if (!BUILDING.compareAndSet(false, true)) {
            return;
        }
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        int expected = generation;
        CompletableFuture.runAsync(() -> {
            try {
                Index built = new Index(
                        merge(scan(manager, REGULAR, ""), scan(manager, REGULAR_MARKED, "")),
                        merge(scan(manager, SHINY, "_shiny"), scan(manager, SHINY_MARKED, "")));
                if (expected == generation) {
                    index = built;
                }
            } finally {
                if (expected == generation) {
                    BUILDING.set(false);
                }
            }
        });
    }

    private static Map<Integer, List<IconTexture>> scan(ResourceManager manager, String folder, String suffix) {
        Map<Integer, List<IconTexture>> result = new HashMap<>();
        Map<ResourceLocation, ?> found = manager.listResources(folder, id -> id.getNamespace().equals(NAMESPACE)
                && id.getPath().endsWith(".png"));
        for (ResourceLocation id : found.keySet()) {
            String path = id.getPath();
            String stem = path.substring(path.lastIndexOf('/') + 1, path.length() - 4);
            if (stem.length() < 6 || stem.charAt(4) != '_' || !stem.endsWith(suffix)) {
                continue;
            }
            try {
                int dex = Integer.parseInt(stem.substring(0, 4));
                String name = stem.substring(5, stem.length() - suffix.length());
                result.computeIfAbsent(dex, key -> new ArrayList<>()).add(new IconTexture(name, id));
            } catch (NumberFormatException ignored) {
            }
        }
        result.values().forEach(names -> names.sort((first, second) -> first.name().compareTo(second.name())));
        return result;
    }

    private static Map<Integer, List<IconTexture>> merge(Map<Integer, List<IconTexture>> first,
                                                           Map<Integer, List<IconTexture>> second) {
        Map<Integer, List<IconTexture>> merged = new HashMap<>();
        first.forEach((dex, icons) -> merged.put(dex, new ArrayList<>(icons)));
        second.forEach((dex, icons) -> merged.computeIfAbsent(dex, key -> new ArrayList<>()).addAll(icons));
        return merged;
    }

    private static IconTexture match(List<IconTexture> icons, String species, String form) {
        if (species.isEmpty() || icons.isEmpty()) {
            return null;
        }
        List<String> wanted = new ArrayList<>();
        if (!form.isEmpty() && !form.equals("normal") && !form.equals("standard")) {
            wanted.add(species + form);
            String alias = FORM_ALIASES.get(form);
            if (alias != null) {
                wanted.add(species + alias);
            }
        }
        wanted.add(species);
        for (String target : wanted) {
            for (IconTexture icon : icons) {
                if (Names.key(icon.name()).equals(target)) {
                    return icon;
                }
            }
        }
        for (IconTexture icon : icons) {
            if (Names.key(icon.name()).startsWith(species)) {
                return icon;
            }
        }
        return null;
    }

    private static IconTexture match(Map<Integer, List<IconTexture>> icons, int dex, String species, String form) {
        IconTexture result = dex > 0 ? match(icons.getOrDefault(dex, List.of()), species, form) : null;
        if (result != null) {
            return result;
        }
        for (List<IconTexture> candidates : icons.values()) {
            result = match(candidates, species, form);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    public static ResourceLocation find(PreviewEntry entry) {
        if (entry.iconResolved) {
            return entry.iconTexture;
        }
        Index current = index;
        if (current == null) {
            startIndexing();
            return null;
        }
        String species = Names.key(entry.species);
        String form = Names.key(entry.form);
        IconTexture result = entry.shiny
                ? match(current.shiny(), entry.dex, species, form) : null;
        if (result == null) {
            result = match(current.regular(), entry.dex, species, form);
        }
        if (result != null) {
            entry.iconTexture = result.id();
            entry.iconResolved = true;
        }
        return entry.iconTexture;
    }

    public static void drawPokemon(GuiGraphics context, PreviewEntry entry, int x, int y, int size, boolean selected) {
        ResourceLocation texture = find(entry);
        String speciesKey = Names.key(entry.species);
        if (size < 28) {
            Theme.slot(context, x, y, size, selected);
            if (texture != null) {
                context.blit(texture, x + 1, y + 1, size - 2, size - 2, 0f, 0f, 64, 64, 64, 64);
            } else {
                drawFallback(context, entry, x, y, size);
            }
            return;
        }
        if (selected) {
            long time = Theme.reduceMotion() ? 0 : System.currentTimeMillis();
            int pulse = (int) ((Math.sin(time / 220.0) + 1.0) * 9.0);
            context.fill(x - 3 - pulse / 3, y - 3 - pulse / 3, x + size + 3 + pulse / 3,
                    y + size + 3 + pulse / 3, 0x2846D8E8);
        }
        int spriteSize = Math.max(18, size * 72 / 100);
        int spriteX = x + (size - spriteSize) / 2;
        int spriteY = y + (size - spriteSize) / 2 - 1;
        if (texture != null) {
            context.blit(texture, spriteX, spriteY, spriteSize, spriteSize, 0f, 0f, 64, 64, 64, 64);
        } else {
            drawFallback(context, entry, x + size / 4, y + size / 4, size / 2);
        }
        ResourceLocation ball = entry.shiny ? POKEBALL_SHINY
                : speciesKey.equals("minior") ? POKEBALL_MINIOR : selected ? POKEBALL_SELECTED : POKEBALL;
        int opening = selected && !Theme.reduceMotion()
                ? (int) ((Math.sin(System.currentTimeMillis() / 170.0) + 1.0) * 1.5) : 0;
        if (opening > 0) {
            int half = size / 2;
            context.blit(ball, x, y - opening, size, half, 0f, 0f, 80, 40, 80, 80);
            context.blit(ball, x, y + half + opening, size, size - half,
                    0f, 40f, 80, 40, 80, 80);
        } else {
            context.blit(ball, x, y, size, size, 0f, 0f, 80, 80, 80, 80);
        }
        if (selected && !Theme.reduceMotion()) {
            int shimmer = (int) (System.currentTimeMillis() / 90L % 20L);
            context.fill(x + 8 + shimmer, y + 5, x + 9 + shimmer, y + 7, 0x88FFFFFF);
        }
    }

    private static void drawFallback(GuiGraphics context, PreviewEntry entry, int x, int y, int size) {
        String species = entry.species == null ? "?" : entry.species.replaceAll("[^A-Za-z]", "");
        String label = species.isEmpty() ? "?" : species.substring(0, Math.min(2, species.length())).toUpperCase();
        context.drawCenteredString(Minecraft.getInstance().font, label,
                x + size / 2, y + size / 2 - 4, Theme.TEXT);
    }

    public static void drawItem(GuiGraphics context, PreviewEntry entry, int x, int y) {
        if (entry.itemId == null || entry.itemId.isEmpty()) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(entry.itemId);
        if (id == null) {
            return;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item != BuiltInRegistries.ITEM.get(BuiltInRegistries.ITEM.getDefaultKey())) {
            context.renderItem(new ItemStack(item), x, y);
        }
    }
}
