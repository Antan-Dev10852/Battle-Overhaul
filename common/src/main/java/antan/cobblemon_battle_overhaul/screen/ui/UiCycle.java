package antan.cobblemon_battle_overhaul.screen.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class UiCycle<T> extends AbstractWidget implements Tipped {
    private static final ResourceLocation NORMAL = Theme.id("button");
    private static final ResourceLocation HOVER = Theme.id("button_hover");
    private static final ResourceLocation DISABLED = Theme.id("button_disabled");
    private static final ResourceLocation ARROW = Theme.id("arrow");
    private static final ResourceLocation ARROW_DISABLED = Theme.id("arrow_disabled");

    private final List<T> values;
    private final Function<T, String> format;
    private final Consumer<T> onChange;
    private final String label;
    private int index;
    private String shownValue;
    private String tip = "";

    public UiCycle(int x, int y, int width, int height, String label, List<T> values, T current,
                   Function<T, String> format, Consumer<T> onChange) {
        super(x, y, width, height, Component.literal(label));
        this.label = label;
        this.values = values;
        this.format = format;
        this.onChange = onChange;
        this.index = Math.max(0, values.indexOf(current));
    }

    public UiCycle<T> tip(String text) {
        this.tip = text;
        return this;
    }

    public UiCycle<T> enabled(boolean enabled) {
        this.active = enabled;
        return this;
    }

    @Override
    public String tip() {
        return tip;
    }

    private void step(int direction) {
        if (values.isEmpty()) {
            return;
        }
        index = Math.floorMod(index + direction, values.size());
        shownValue = null;
        onChange.accept(values.get(index));
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        int x = getX();
        int y = getY();
        ResourceLocation sprite = !active ? DISABLED : isHovered() ? HOVER : NORMAL;
        context.blitSprite(sprite, x, y, getWidth(), getHeight());
        Font renderer = Minecraft.getInstance().font;
        int textY = y + (getHeight() - 8) / 2;
        context.drawString(renderer, label, x + 6, textY, active ? Theme.MUTED : Theme.TEXT_DISABLED);
        if (shownValue == null) {
            String value = values.isEmpty() ? "" : format.apply(values.get(index));
            shownValue = renderer.plainSubstrByWidth(value, getWidth() - renderer.width(label) - 28);
        }
        String shown = shownValue;
        context.drawString(renderer, shown, x + getWidth() - 14 - renderer.width(shown), textY,
                active ? Theme.TEXT : Theme.TEXT_DISABLED);
        context.blitSprite(active ? ARROW : ARROW_DISABLED, x + getWidth() - 10, y + (getHeight() - 7) / 2, 5, 7);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!active || !visible || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 0) {
            step(1);
            UiSounds.playButtonClick(Minecraft.getInstance().getSoundManager());
            return true;
        }
        if (button == 1) {
            step(-1);
            UiSounds.playButtonClick(Minecraft.getInstance().getSoundManager());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!active || !visible || !isMouseOver(mouseX, mouseY) || verticalAmount == 0) {
            return false;
        }
        step(verticalAmount < 0 ? 1 : -1);
        return true;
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
