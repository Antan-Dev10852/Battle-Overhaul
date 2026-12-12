package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class LoadingScreen extends ThemedScreen {
    private final long closeAt = System.currentTimeMillis() + 5000L;

    public LoadingScreen() {
        super(Component.literal("Battle"));
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() > closeAt) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics drawContext, int mouseX, int mouseY, float delta) {
        super.render(drawContext, mouseX, mouseY, delta);
        int centerX = width / 2;
        int centerY = height / 2;
        drawContext.drawCenteredString(font, Component.literal("Opening battle menu..."),
                centerX, centerY + 33, Theme.MUTED);
        renderTooltips(drawContext, mouseX, mouseY);
    }
}
