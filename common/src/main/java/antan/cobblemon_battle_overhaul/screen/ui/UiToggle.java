package antan.cobblemon_battle_overhaul.screen.ui;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class UiToggle extends AbstractWidget implements Tipped {
    private static final ResourceLocation NORMAL = Theme.id("button");
    private static final ResourceLocation HOVER = Theme.id("button_hover");
    private static final ResourceLocation DISABLED = Theme.id("button_disabled");
    private static final ResourceLocation TRACK_ON = Theme.id("toggle_on");
    private static final ResourceLocation TRACK_OFF = Theme.id("toggle_off");
    private static final ResourceLocation TRACK_DISABLED = Theme.id("toggle_disabled");
    private static final ResourceLocation KNOB = Theme.id("toggle_knob");

    private final Consumer<Boolean> onChange;
    private boolean value;
    private String tip = "";

    public UiToggle(int x, int y, int width, int height, String label, boolean value, Consumer<Boolean> onChange) {
        super(x, y, width, height, Component.literal(label));
        this.value = value;
        this.onChange = onChange;
    }

    public UiToggle tip(String text) {
        this.tip = text;
        return this;
    }

    public UiToggle enabled(boolean enabled) {
        this.active = enabled;
        return this;
    }

    @Override
    public String tip() {
        return tip;
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        int x = getX();
        int y = getY();
        ResourceLocation sprite = !active ? DISABLED : isHovered() ? HOVER : NORMAL;
        context.blitSprite(sprite, x, y, getWidth(), getHeight());
        Font renderer = Minecraft.getInstance().font;
        context.drawString(renderer, getMessage().getString(), x + 6, y + (getHeight() - 8) / 2,
                active ? Theme.TEXT : Theme.TEXT_DISABLED);
        int trackX = x + getWidth() - 32;
        int trackY = y + (getHeight() - 10) / 2;
        context.blitSprite(!active ? TRACK_DISABLED : value ? TRACK_ON : TRACK_OFF, trackX, trackY, 26, 10);
        context.blitSprite(KNOB, value ? trackX + 16 : trackX + 2, trackY + 1, 8, 8);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        value = !value;
        onChange.accept(value);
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
