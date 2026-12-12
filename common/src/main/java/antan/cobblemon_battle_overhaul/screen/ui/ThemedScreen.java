package antan.cobblemon_battle_overhaul.screen.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

public abstract class ThemedScreen extends Screen {
    protected ThemedScreen(Component title) {
        super(title);
    }

    protected void drawPanels(GuiGraphics context) {
    }

    @Override
    public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        Theme.header(context, font, title, width);
        drawPanels(context);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }

    protected final void renderTooltips(GuiGraphics context, int mouseX, int mouseY) {
        for (GuiEventListener element : children()) {
            if (element instanceof AbstractWidget widget && element instanceof Tipped tipped
                    && widget.isHovered() && !tipped.tip().isEmpty()) {
                Theme.tooltip(context, font, tipped.tip(), mouseX, mouseY, width, height);
                break;
            }
        }
    }
}
