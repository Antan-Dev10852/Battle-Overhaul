package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.network.PresetActionPayload;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import java.util.ArrayList;
import java.util.List;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class PresetsScreen extends ThemedScreen {
    private static final int PER_PAGE = 6;

    private ChallengeContext context;
    private int page;
    private String eraseConfirmName = "";

    public PresetsScreen(ChallengeContext context) {
        super(Component.literal("Battle Presets"));
        this.context = context;
    }

    private int contentWidth() {
        return Math.min(330, Math.max(220, width - 16));
    }

    private int panelLeft() {
        return (width - contentWidth()) / 2;
    }

    public void updateContext(ChallengeContext updated) {
        context.presets = updated.presets;
        eraseConfirmName = "";
        context.personalNames = updated.personalNames;
        page = Math.min(page, Math.max(0, (context.presets.size() - 1) / PER_PAGE));
        rebuildWidgets();
    }

    @Override
    protected void drawPanels(GuiGraphics drawContext) {
        int x = panelLeft();
        int panelWidth = contentWidth();
        Theme.panel(drawContext, x, 28, panelWidth, Math.max(80, height - 90));
        Theme.section(drawContext, font, "PRESET LIBRARY", x + 12, 34, panelWidth - 24);
        List<String> names = new ArrayList<>(context.presets.keySet());
        int pageCount = Math.max(1, (names.size() + PER_PAGE - 1) / PER_PAGE);
        String count = names.size() + " available  ·  page " + (page + 1) + "/" + pageCount;
        drawContext.drawString(font, font.plainSubstrByWidth(count, panelWidth - 24), x + 12, 48, Theme.MUTED);
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < names.size(); i++) {
            int y = 61 + i * 24;
            Theme.panel(drawContext, x + 8, y, panelWidth - 16, 21);
        }
    }

    @Override
    public void render(GuiGraphics drawContext, int mouseX, int mouseY, float delta) {
        super.render(drawContext, mouseX, mouseY, delta);
        if (context.presets.isEmpty()) {
            drawContext.drawCenteredString(font, "No presets yet", width / 2, height / 2 - 8, Theme.TEXT);
            drawContext.drawCenteredString(font, "Create a preset to save a battle ruleset.",
                    width / 2, height / 2 + 15, Theme.MUTED);
        }
        renderTooltips(drawContext, mouseX, mouseY);
    }

    @Override
    protected void init() {
        int panelLeft = panelLeft();
        int panelWidth = contentWidth();
        List<String> names = new ArrayList<>(context.presets.keySet());
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < names.size(); i++) {
            String name = names.get(start + i);
            boolean personal = context.personalNames.contains(name);
            boolean canErase = personal || context.admin;
            int y = 61 + i * 24;
            BattleSettings preset = context.presets.get(name);
            int rowX = panelLeft + 8;
            int eraseWidth = Math.min(80, Math.max(58, (panelWidth - 40) / 4));
            int eraseX = panelLeft + panelWidth - 8 - eraseWidth;
            int presetWidth = eraseX - rowX - 4;
            addRenderableWidget(new UiButton(rowX, y, presetWidth, 20, (personal ? "" : "[Server] ") + name, () -> {
                    eraseConfirmName = "";
                    if (!personal && context.admin) {
                        minecraft.setScreen(new ChallengeConfigScreen(ChallengeConfigScreen.Mode.PRESET, null, "",
                                name, context.withSettings(preset), true));
                    } else {
                        minecraft.setScreen(new ChallengeConfigScreen(ChallengeConfigScreen.Mode.PRESET, null, "",
                                personal ? name : "", context.withSettings(preset)));
                    }
                })
                    .accent(personal).tip(!personal && context.admin ? "Administrator: edit this server preset's rules"
                            : "Open this preset in the editor"));
            boolean confirmingErase = name.equals(eraseConfirmName);
            addRenderableWidget(new UiButton(eraseX, y, eraseWidth, 20, confirmingErase ? "Confirm" : "Erase", () -> {
                if (!canErase) return;
                if (!name.equals(eraseConfirmName)) {
                    eraseConfirmName = name;
                    rebuildWidgets();
                    return;
                }
                eraseConfirmName = "";
                int action = personal ? PresetActionPayload.DELETE : PresetActionPayload.DELETE_SERVER;
                ClientServices.NETWORK.send(new PresetActionPayload(action, name, "{}"));
            }).enabled(canErase).tip(confirmingErase ? "Click again to permanently erase this preset"
                    : personal ? "Erase this personal preset" : "Administrator: erase this server preset for everyone"));
        }
        int y = height - 52;
        addRenderableWidget(new UiButton(panelLeft + 8, y, 40, 20, "<", () -> {
            eraseConfirmName = "";
            page--;
            rebuildWidgets();
        }).enabled(page > 0));
        addRenderableWidget(new UiButton(panelLeft + panelWidth - 48, y, 40, 20, ">", () -> {
            eraseConfirmName = "";
            page++;
            rebuildWidgets();
        }).enabled(start + PER_PAGE < names.size()));
        int createWidth = Math.min(210, panelWidth - 112);
        addRenderableWidget(new UiButton(width / 2 - createWidth / 2, y, createWidth, 20, "New Preset", () ->
                minecraft.setScreen(new ChallengeConfigScreen(ChallengeConfigScreen.Mode.PRESET, null, "", "",
                        context.withSettings(new BattleSettings())))).accent(true));
        addRenderableWidget(new UiButton(width / 2 - 50, height - 28, 100, 20, "Close", this::onClose));
    }
}
