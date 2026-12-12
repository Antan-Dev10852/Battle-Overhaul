package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.client.PokemonIcons;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class TeamPreviewRenderer {
    public static final int ROW_STEP = 56;
    public static final int ICON_SIZE = 54;
    public static final int TEXT_INSET = 80;

    private TeamPreviewRenderer() {
    }

    private static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static String typeText(PreviewEntry entry) {
        return String.join(" / ", entry.types.stream().map(TeamPreviewRenderer::capitalize).toList());
    }

    private static void drawDetail(GuiGraphics context, Font font, String value, int x, int y, int width, int color) {
        String shown = font.plainSubstrByWidth(value, Math.max(12, width));
        context.drawString(font, shown, x, y, color);
    }

    public static void drawEntry(GuiGraphics context, Font font, PreviewEntry entry,
                                 int x, int y, boolean selected, int order) {
        drawEntry(context, font, entry, x, y, 200, selected, order);
    }

    public static void drawEntry(GuiGraphics context, Font font, PreviewEntry entry,
                                 int x, int y, int rowWidth, boolean selected, int order) {
        int iconSize = Math.min(ICON_SIZE, Math.max(32, rowWidth / 4));
        int detailsX = x + iconSize + 26;
        int detailsWidth = Math.max(28, rowWidth - iconSize - 34);
        Theme.panel(context, x, y, rowWidth, 54);
        if (selected) {
            context.fill(x + 2, y + 4, x + 4, y + 50, 0xFF53CDE7);
        } else if (entry.fainted) {
            context.fill(x + 2, y + 4, x + 4, y + 50, 0xAA5A6285);
        }
        PokemonIcons.drawPokemon(context, entry, x + 4, y + (54 - iconSize) / 2, iconSize, selected);
        if (rowWidth >= 158) {
            PokemonIcons.drawItem(context, entry, x + iconSize + 6, y + 19);
        } else if (rowWidth >= 125) {
            PokemonIcons.drawItem(context, entry, x + rowWidth - 20, y + 19);
        }
        if (order > 0) {
            context.fill(x + 6, y + 4, x + 19, y + 17, 0xDD13233D);
            context.drawCenteredString(font, String.valueOf(order), x + 12, y + 6, Theme.TEXT);
        }
        int color = entry.fainted ? Theme.TEXT_DISABLED : Theme.TEXT;
        drawDetail(context, font, capitalize(entry.species), detailsX, y + 5, detailsWidth, color);
        if (entry.types != null && !entry.types.isEmpty()) {
            drawDetail(context, font, typeText(entry), detailsX, y + 18, detailsWidth, Theme.MUTED);
        }
        if (entry.ability != null && !entry.ability.isEmpty()) {
            drawDetail(context, font, "Ability: " + capitalize(entry.ability), detailsX, y + 31,
                    detailsWidth, entry.fainted ? Theme.TEXT_DISABLED : Theme.ACCENT);
        }
        if (entry.level > 0) {
            drawDetail(context, font, "Lv. " + entry.level, detailsX, y + 42, detailsWidth, Theme.MUTED);
        }
    }
}
