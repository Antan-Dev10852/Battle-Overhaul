package antan.cobblemon_battle_overhaul.screen.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class UiButton extends AbstractWidget implements Tipped {
    private static final ResourceLocation NORMAL = Theme.id("button");
    private static final ResourceLocation HOVER = Theme.id("button_hover");
    private static final ResourceLocation DISABLED = Theme.id("button_disabled");
    private static final ResourceLocation ACCENT = Theme.id("button_accent");
    private static final ResourceLocation ACCENT_HOVER = Theme.id("button_accent_hover");

    private final Runnable action;
    private boolean accent;
    private int textInset;
    private String shown;
    private String tip = "";

    public UiButton(int x, int y, int width, int height, String label, Runnable action) {
        super(x, y, width, height, Component.literal(label));
        this.action = action;
    }

    public UiButton accent(boolean value) {
        this.accent = value;
        return this;
    }

    public UiButton textInset(int pixels) {
        this.textInset = pixels;
        return this;
    }

    public UiButton tip(String value) {
        this.tip = value;
        return this;
    }

    public UiButton enabled(boolean value) {
        this.active = value;
        return this;
    }

    @Override
    public String tip() {
        return tip;
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        ResourceLocation sprite;
        if (!active) {
            sprite = DISABLED;
        } else if (accent) {
            sprite = isHovered() ? ACCENT_HOVER : ACCENT;
        } else {
            sprite = isHovered() ? HOVER : NORMAL;
        }
        context.blitSprite(sprite, getX(), getY(), getWidth(), getHeight());
        Font renderer = Minecraft.getInstance().font;
        if (shown == null) {
            int available = getWidth() - 10 - textInset;
            String full = getMessage().getString();
            shown = renderer.width(full) > available ? renderer.plainSubstrByWidth(full, available - 8) + "..." : full;
        }
        String text = shown;
        int textX = textInset > 0 ? getX() + textInset : getX() + (getWidth() - renderer.width(text)) / 2;
        context.drawString(renderer, text, textX, getY() + (getHeight() - 8) / 2,
                active ? Theme.TEXT : Theme.TEXT_DISABLED);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        action.run();
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        UiSounds.playButtonClick(soundManager);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        builder.add(NarratedElementType.TITLE, getMessage());
    }
}
