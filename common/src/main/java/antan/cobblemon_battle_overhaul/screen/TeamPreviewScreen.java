package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.network.TeamSelectionPayload;
import antan.cobblemon_battle_overhaul.preview.PreviewData;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class TeamPreviewScreen extends ThemedScreen {
    private static final int ROW_TOP = 66;
    private static final int ROW_STEP = TeamPreviewRenderer.ROW_STEP;
    private final PreviewData data;
    private final List<String> picked = new ArrayList<>();
    private final long closeAt;
    private boolean confirmed;
    private int scroll;

    public TeamPreviewScreen(PreviewData data) {
        super(Component.literal("Team Preview"));
        this.data = data;
        this.closeAt = System.currentTimeMillis() + (data.timeoutSeconds + 3) * 1000L;
    }

    private int contentWidth() {
        return Math.min(430, Math.max(220, width - 16));
    }

    private int panelWidth() {
        return (contentWidth() - 8) / 2;
    }

    private int leftPanelX() {
        return (width - contentWidth()) / 2;
    }

    private int rightPanelX() {
        return leftPanelX() + panelWidth() + 8;
    }

    private int rowWidth() {
        return panelWidth() - 10;
    }

    private int visibleRows() {
        return Math.max(1, (height - 116) / ROW_STEP);
    }

    private int maxScroll() {
        return Math.max(0, Math.max(data.own.size(), data.opponent.size()) - visibleRows());
    }

    private String entryTip(PreviewEntry entry) {
        StringBuilder tip = new StringBuilder(entry.species == null ? "Pokémon" : entry.species);
        if (entry.types != null && !entry.types.isEmpty()) {
            tip.append(" · ").append(String.join(" / ", entry.types));
        }
        if (entry.ability != null && !entry.ability.isBlank()) {
            tip.append(" · Ability: ").append(entry.ability);
        }
        if (entry.item != null && !entry.item.isBlank()) {
            tip.append(" · Held item: ").append(entry.item);
        }
        if (entry.level > 0) {
            tip.append(" · Lv. ").append(entry.level);
        }
        tip.append(" · Click to add or remove. Selection order sets the lead.");
        return tip.toString();
    }

    @Override
    protected void drawPanels(GuiGraphics drawContext) {
        Theme.panel(drawContext, leftPanelX(), 46, panelWidth(), height - 96);
        Theme.panel(drawContext, rightPanelX(), 46, panelWidth(), height - 96);
    }

    @Override
    protected void init() {
        int rowX = leftPanelX() + 5;
        int rowWidth = rowWidth();
        int end = Math.min(data.own.size(), scroll + visibleRows());
        for (int i = scroll; i < end; i++) {
            PreviewEntry entry = data.own.get(i);
            addRenderableWidget(new UiButton(rowX, ROW_TOP + (i - scroll) * ROW_STEP, rowWidth, 54,
                    "", () -> {
                if (picked.contains(entry.id)) {
                    picked.remove(entry.id);
                } else if (picked.size() < data.pick) {
                    picked.add(entry.id);
                }
                rebuildWidgets();
            }).accent(picked.contains(entry.id)).enabled(!confirmed).tip(entryTip(entry)));
        }
        int buttonWidth = Math.min(190, Math.max(132, width - 118));
        addRenderableWidget(new UiButton(width / 2 - buttonWidth / 2 - 38, height - 28, buttonWidth, 20,
                confirmed ? "Waiting for opponent" : "Confirm Selection", () -> {
            List<UUID> order = new ArrayList<>();
            for (String id : picked) {
                order.add(UUID.fromString(id));
            }
            ClientServices.NETWORK.send(new TeamSelectionPayload(order));
            confirmed = true;
            rebuildWidgets();
        }).accent(true).enabled(!confirmed && picked.size() == data.pick));
        addRenderableWidget(new UiButton(width / 2 + buttonWidth / 2 - 30, height - 28, 68, 20, "Close", this::onClose));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        boolean insidePanels = mouseX >= leftPanelX() && mouseX <= rightPanelX() + panelWidth()
                && mouseY >= 46 && mouseY < height - 48;
        if (insidePanels && maxScroll() > 0) {
            int next = Math.max(0, Math.min(maxScroll(), scroll + (verticalAmount < 0 ? 1 : -1)));
            if (next != scroll) {
                scroll = next;
                rebuildWidgets();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() > closeAt) {
            onClose();
        }
    }

    private void drawEntry(GuiGraphics drawContext, PreviewEntry entry, int x, int y, boolean selected, int order) {
        TeamPreviewRenderer.drawEntry(drawContext, font, entry, x, y, rowWidth(), selected, order);
    }

    @Override
    public void render(GuiGraphics drawContext, int mouseX, int mouseY, float delta) {
        super.render(drawContext, mouseX, mouseY, delta);
        int leftX = leftPanelX();
        int rightX = rightPanelX();
        long left = Math.max(0, (closeAt - System.currentTimeMillis()) / 1000 - 3);
        drawContext.drawCenteredString(font,
                Component.literal("Pick " + data.pick + " in lead order  ·  " + left + "s left"), width / 2, 28, Theme.MUTED);
        drawContext.drawString(font, "Your team", leftX + 10, 52, Theme.ACCENT);
        drawContext.drawString(font, data.opponentName + "'s team", rightX + 10, 52, Theme.ACCENT);
        int ownEnd = Math.min(data.own.size(), scroll + visibleRows());
        for (int i = scroll; i < ownEnd; i++) {
            PreviewEntry entry = data.own.get(i);
            int order = picked.indexOf(entry.id) + 1;
            drawEntry(drawContext, entry, leftX + 5, ROW_TOP + (i - scroll) * ROW_STEP, order > 0, order);
        }
        int opponentEnd = Math.min(data.opponent.size(), scroll + visibleRows());
        for (int i = scroll; i < opponentEnd; i++) {
            PreviewEntry entry = data.opponent.get(i);
            drawEntry(drawContext, entry, rightX + 5, ROW_TOP + (i - scroll) * ROW_STEP, false, 0);
        }
        if (maxScroll() > 0) {
            drawContext.drawString(font, "Scroll · " + (scroll + 1) + "-" +
                    Math.min(Math.max(data.own.size(), data.opponent.size()), scroll + visibleRows()) + "/" +
                    Math.max(data.own.size(), data.opponent.size()), width / 2 - 34, height - 46, Theme.MUTED);
        }
        renderTooltips(drawContext, mouseX, mouseY);
    }
}
