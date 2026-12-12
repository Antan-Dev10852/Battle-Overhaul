package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.network.ChallengeResponsePayload;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.RuleSummary;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import java.util.List;
import java.util.UUID;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class InvitationScreen extends ThemedScreen {
    private final UUID challenger;
    private final String challengerName;
    private final BattleSettings settings;
    private final long expiresAt;
    private final ChallengeContext context;
    private final List<String> lines;
    private int scroll;

    public InvitationScreen(UUID challenger, String challengerName, BattleSettings settings, long expiresAt,
                            ChallengeContext context) {
        super(Component.literal(challengerName + " challenges you"));
        this.challenger = challenger;
        this.challengerName = challengerName;
        this.settings = settings;
        this.expiresAt = expiresAt;
        this.context = context;
        this.lines = RuleSummary.lines(settings);
    }

    private int contentWidth() {
        return Math.min(330, Math.max(220, width - 16));
    }

    private int panelLeft() {
        return (width - contentWidth()) / 2;
    }

    @Override
    protected void init() {
        int y = height - 28;
        int buttonGap = 4;
        int buttonWidth = Math.max(64, (contentWidth() - 24 - buttonGap * 2) / 3);
        int totalWidth = buttonWidth * 3 + buttonGap * 2;
        int buttonX = width / 2 - totalWidth / 2;
        addRenderableWidget(new UiButton(buttonX, y, buttonWidth, 20, "Accept", () -> {
            ClientServices.NETWORK.send(new ChallengeResponsePayload(challenger, ChallengeResponsePayload.ACCEPT, ""));
            onClose();
        }).accent(true));
        addRenderableWidget(new UiButton(buttonX + buttonWidth + buttonGap, y, buttonWidth, 20, "Decline", () -> {
            ClientServices.NETWORK.send(new ChallengeResponsePayload(challenger, ChallengeResponsePayload.DECLINE, ""));
            onClose();
        }));
        addRenderableWidget(new UiButton(buttonX + (buttonWidth + buttonGap) * 2, y, buttonWidth, 20, "Counteroffer", () ->
                minecraft.setScreen(new ChallengeConfigScreen(ChallengeConfigScreen.Mode.COUNTER, challenger,
                        challengerName, "", context.withSettings(settings)))));
    }

    private int top() {
        return 54;
    }

    private int bottom() {
        return height - 40;
    }

    private int maxScroll() {
        return Math.max(0, lines.size() * 12 - (bottom() - top()));
    }

    @Override
    protected void drawPanels(GuiGraphics drawContext) {
        Theme.panel(drawContext, panelLeft(), 46, contentWidth(), Math.max(80, height - 90));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (verticalAmount * 12)));
        return true;
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() > expiresAt) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics drawContext, int mouseX, int mouseY, float delta) {
        super.render(drawContext, mouseX, mouseY, delta);
        int panelLeft = panelLeft();
        int textLeft = panelLeft + 10;
        int contentRight = panelLeft + contentWidth() - 10;
        long left = Math.max(0, (expiresAt - System.currentTimeMillis()) / 1000);
        drawContext.drawCenteredString(font, Component.literal("Expires in " + left + "s"), width / 2, 28, Theme.MUTED);
        drawContext.enableScissor(textLeft, top(), contentRight, bottom());
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int split = line.indexOf(": ");
            int y = top() + i * 12 - scroll;
            if (split < 0) {
                drawContext.drawString(font, font.plainSubstrByWidth(line, contentRight - textLeft), textLeft, y, Theme.TEXT);
            } else {
                int valueX = Math.min(contentRight - 50, textLeft + Math.max(92, contentWidth() * 37 / 100));
                drawContext.drawString(font, font.plainSubstrByWidth(line.substring(0, split + 1), valueX - textLeft - 6), textLeft, y, Theme.MUTED);
                drawContext.drawString(font, font.plainSubstrByWidth(line.substring(split + 2), contentRight - valueX), valueX, y, Theme.TEXT);
            }
        }
        drawContext.disableScissor();
        renderTooltips(drawContext, mouseX, mouseY);
    }
}
