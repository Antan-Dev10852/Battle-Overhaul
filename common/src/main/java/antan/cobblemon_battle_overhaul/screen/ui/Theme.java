package antan.cobblemon_battle_overhaul.screen.ui;

import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class Theme {
    public static final int ACCENT = 0xFFFF4D5E;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFF9AA3C7;
    public static final int TEXT_DISABLED = 0xFF5A6285;
    public static final int PANEL_EDGE = 0x6657B8D5;
    public static final int PANEL_HIGHLIGHT = 0x557FE3F3;
    public static final int CORE_CYAN = 0xFF46D8E8;
    public static final int CORE_BLUE = 0xFF649BFF;
    public static final int CORE_VIOLET = 0xFFB18CFF;
    private static final ResourceLocation BACKGROUND = id("background");
    private static final ResourceLocation HEADER = id("header");
    private static final ResourceLocation PANEL = id("panel");
    private static final ResourceLocation TOOLTIP = id("tooltip");
    private static final ResourceLocation SLOT = id("slot");
    private static final ResourceLocation SLOT_SELECTED = id("slot_selected");
    private static final boolean REDUCE_MOTION = Boolean.getBoolean("cobblemonbattleoverhaul.reduceMotion");
    private static String lastTip = "";
    private static List<FormattedCharSequence> lastLines = List.of();

    private Theme() {
    }

    public static ResourceLocation id(String name) {
        return CobblemonBattleOverhaul.id(name);
    }

    public static boolean reduceMotion() {
        return REDUCE_MOTION;
    }

    public static void background(GuiGraphics context, int width, int height, int mouseX, int mouseY) {
        context.blitSprite(BACKGROUND, 0, 0, width, height);
        context.fill(0, 0, width, height, 0x16050A22);
        int px = REDUCE_MOTION ? 0 : Math.max(-7, Math.min(7, (mouseX - width / 2) / 45));
        int py = REDUCE_MOTION ? 0 : Math.max(-5, Math.min(5, (mouseY - height / 2) / 55));
        int phase = REDUCE_MOTION ? 0 : (int) (System.currentTimeMillis() / 80L);
        int nebulaX = width / 2 + px;
        int nebulaY = height / 2 + py;
        context.fill(nebulaX - width / 3, nebulaY - height / 5, nebulaX + width / 5, nebulaY + height / 5, 0x0C5F83C8);
        context.fill(nebulaX - width / 5, nebulaY - height / 4, nebulaX + width / 3, nebulaY + height / 4, 0x0A8D6FAF);
        context.fill(0, height / 2, width, height / 2 + Math.max(1, height / 3), 0x060F4D79);
        drawStars(context, width, height, phase, px, py);
        if (!REDUCE_MOTION) {
            drawMeteor(context, width, height, phase, 0, 0x779CCEFF);
            if (width > 520) {
                drawMeteor(context, width, height, phase, 1, 0x5578D8EA);
            }
        }
    }

    private static void drawStars(GuiGraphics context, int width, int height, int phase, int px, int py) {
        int count = Math.min(66, Math.max(24, width * height / 10500));
        for (int i = 0; i < count; i++) {
            int x = Math.floorMod(i * 97 + i * i * 13 + px * (i % 3 + 1), Math.max(1, width));
            int y = Math.floorMod(i * 53 + i * i * 7 + py * (i % 2 + 1), Math.max(1, height));
            int twinkle = REDUCE_MOTION ? 0 : (int) ((Math.sin((phase + i * 29) * 0.055) + 1.0) * 24.0);
            int alpha = Math.min(110, 30 + twinkle + (i % 9 == 0 ? 24 : 0));
            int rgb = i % 7 == 0 ? 0x00B9DFFF : i % 5 == 0 ? 0x00C8AFFF : 0x00D8E7FF;
            int size = i % 13 == 0 ? 2 : 1;
            context.fill(x, y, x + size, y + size, (alpha << 24) | rgb);
            if (size == 2 && i % 2 == 0) {
                context.fill(x - 1, y + 1, x + 3, y + 2, (alpha / 2 << 24) | rgb);
            }
        }
    }

    private static void drawMeteor(GuiGraphics context, int width, int height, int phase, int index, int color) {
        int speed = index == 0 ? 3 : 2;
        int span = Math.max(1, width + 110);
        int x = Math.floorMod(phase * speed + index * 271, span) - 70;
        int y = 38 + Math.floorMod(index * 103 + (phase / 5) * (index + 1), Math.max(80, height / 2));
        for (int i = 0; i < 13; i++) {
            int alpha = Math.max(8, (color >>> 24) - i * 5);
            context.fill(x - i * 2, y + i, x - i * 2 + 2, y + i + 1, (alpha << 24) | (color & 0x00FFFFFF));
        }
        context.fill(x - 1, y - 1, x + 2, y + 2, color);
    }

    public static void header(GuiGraphics context, Font renderer, Component title, int width) {
        context.blitSprite(HEADER, 0, 0, width, 21);
        context.drawCenteredString(renderer, title, width / 2, 6, TEXT);
    }

    public static void panel(GuiGraphics context, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        context.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x52040817);
        context.blitSprite(PANEL, x, y, w, h);
    }

    public static void section(GuiGraphics context, Font renderer, String title, int x, int y, int width) {
        context.drawString(renderer, title, x + 1, y, ACCENT);
    }

    public static void slot(GuiGraphics context, int x, int y, int size, boolean selected) {
        context.fill(x - 2, y - 2, x + size + 2, y + size + 2, selected ? 0x6658D5F0 : 0x552F5C86);
        context.blitSprite(selected ? SLOT_SELECTED : SLOT, x, y, size, size);
    }

    public static void tooltip(GuiGraphics context, Font renderer, String text, int mouseX, int mouseY,
                               int screenWidth, int screenHeight) {
        if (!text.equals(lastTip)) {
            lastLines = renderer.split(Component.literal(text), 180);
            lastTip = text;
        }
        List<FormattedCharSequence> lines = lastLines;
        int width = 0;
        for (FormattedCharSequence line : lines) {
            width = Math.max(width, renderer.width(line));
        }
        int height = lines.size() * 10 + 6;
        int x = Math.max(4, Math.min(mouseX + 10, screenWidth - width - 12));
        int y = Math.max(4, Math.min(mouseY + 10, screenHeight - height - 4));
        context.pose().pushPose();
        context.pose().translate(0, 0, 400);
        context.blitSprite(TOOLTIP, x, y, width + 8, height);
        for (int i = 0; i < lines.size(); i++) {
            context.drawString(renderer, lines.get(i), x + 4, y + 4 + i * 10, TEXT, false);
        }
        context.pose().popPose();
    }
}
