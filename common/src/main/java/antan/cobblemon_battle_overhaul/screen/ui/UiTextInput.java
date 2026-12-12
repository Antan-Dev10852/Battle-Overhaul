package antan.cobblemon_battle_overhaul.screen.ui;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class UiTextInput extends AbstractWidget implements Tipped {
    private static final ResourceLocation NORMAL = Theme.id("input");
    private static final ResourceLocation FOCUSED = Theme.id("input_focus");
    private static final ResourceLocation DISABLED = Theme.id("input_disabled");

    private final String placeholder;
    private String value = "";
    private int maxLength = 64;
    private Consumer<String> onChange = v -> { };
    private boolean editable = true;
    private String tip = "";

    public UiTextInput(int x, int y, int width, int height, String placeholder) {
        super(x, y, width, height, Component.literal(placeholder));
        this.placeholder = placeholder;
    }

    public UiTextInput text(String text) {
        this.value = text == null ? "" : text;
        return this;
    }

    public UiTextInput maxLength(int length) {
        this.maxLength = length;
        return this;
    }

    public UiTextInput onChange(Consumer<String> listener) {
        this.onChange = listener;
        return this;
    }

    public UiTextInput editable(boolean enabled) {
        this.editable = enabled;
        return this;
    }

    public UiTextInput tip(String text) {
        this.tip = text;
        return this;
    }

    @Override
    public String tip() {
        return tip;
    }

    private static boolean valid(char c) {
        return c >= ' ' && c != 127;
    }

    private void change(String next) {
        value = next;
        onChange.accept(value);
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        int x = getX();
        int y = getY();
        ResourceLocation sprite = !editable ? DISABLED : isFocused() ? FOCUSED : NORMAL;
        context.blitSprite(sprite, x, y, getWidth(), getHeight());
        Font renderer = Minecraft.getInstance().font;
        int textY = y + (getHeight() - 8) / 2;
        if (value.isEmpty() && !isFocused()) {
            context.drawString(renderer, renderer.plainSubstrByWidth(placeholder, getWidth() - 10), x + 5, textY, Theme.TEXT_DISABLED);
            return;
        }
        String shown = renderer.plainSubstrByWidth(value, getWidth() - 12, true);
        context.drawString(renderer, shown, x + 5, textY, editable ? Theme.TEXT : Theme.TEXT_DISABLED);
        if (isFocused() && editable && (System.currentTimeMillis() / 500) % 2 == 0) {
            int caret = x + 5 + renderer.width(shown);
            context.fill(caret, y + 4, caret + 1, y + getHeight() - 4, Theme.TEXT);
        }
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!isFocused() || !editable || !valid(chr) || value.length() >= maxLength) {
            return false;
        }
        change(value + chr);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocused() || !editable) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!value.isEmpty()) {
                change(value.substring(0, value.length() - 1));
            }
            return true;
        }
        if (Screen.isPaste(keyCode)) {
            String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
            StringBuilder builder = new StringBuilder(value);
            for (char c : clip.toCharArray()) {
                if (valid(c) && builder.length() < maxLength) {
                    builder.append(c);
                }
            }
            change(builder.toString());
            return true;
        }
        if (Screen.isSelectAll(keyCode) || Screen.isCut(keyCode)) {
            if (Screen.isCut(keyCode)) {
                Minecraft.getInstance().keyboardHandler.setClipboard(value);
                change("");
            }
            return true;
        }
        return false;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput builder) {
        builder.add(NarratedElementType.TITLE, getMessage());
    }
}
