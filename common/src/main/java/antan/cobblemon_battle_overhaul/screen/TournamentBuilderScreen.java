package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.network.TournamentActionPayload;
import antan.cobblemon_battle_overhaul.network.TournamentCreatePayload;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import antan.cobblemon_battle_overhaul.screen.ui.UiCycle;
import antan.cobblemon_battle_overhaul.screen.ui.UiTextInput;
import antan.cobblemon_battle_overhaul.screen.ui.UiToggle;
import antan.cobblemon_battle_overhaul.tournament.TournamentAdminView;
import antan.cobblemon_battle_overhaul.tournament.TournamentDraft;
import java.util.ArrayList;
import java.util.List;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class TournamentBuilderScreen extends ThemedScreen {
    private static final List<String> BRACKETS = List.of(
            "SINGLE_ELIMINATION", "DOUBLE_ELIMINATION", "ROUND_ROBIN", "SWISS", "FREE_FOR_ALL");
    private static final List<String> SEEDING = List.of("SIGNUP_ORDER", "RANDOM", "MANUAL", "RANKED");
    private static final List<Integer> BEST_OF = List.of(1, 3, 5, 7, 9);
    private static final List<Integer> SWISS_ROUNDS = integerRange(0, 20);
    private static final List<Integer> ROUND_ROBIN_LEGS = integerRange(1, 4);
    private static final List<Integer> PLAYERS_PER_MATCH = integerRange(2, 16);
    private static final List<Integer> POINTS = integerRange(0, 10);
    private static final int MAX_ENTRANTS_LIMIT = 256;

    private final TournamentDraft draft;
    private final ChallengeContext context;
    private TournamentAdminView adminView;
    private String id = "tournament";
    private String name = "Tournament";
    private String maxEntrantsText = "32";
    private String tab = "CREATE";
    private String localMessage = "";
    private int listPage;
    private int bracketPage;
    private String cancelConfirmId = "";

    public TournamentBuilderScreen(ChallengeContext context) {
        this(new TournamentDraft(), context, null);
    }

    public TournamentBuilderScreen(TournamentDraft draft, ChallengeContext context) {
        this(draft, context, null);
    }

    public TournamentBuilderScreen(ChallengeContext context, TournamentAdminView adminView) {
        this(new TournamentDraft(), context, adminView);
    }

    private TournamentBuilderScreen(TournamentDraft draft, ChallengeContext context, TournamentAdminView adminView) {
        super(Component.literal("Tournament Creator"));
        this.draft = draft == null ? new TournamentDraft() : draft;
        this.context = context;
        this.adminView = adminView == null ? new TournamentAdminView() : adminView;
        this.tab = "MANAGE".equals(this.adminView.tab) ? "MANAGE" : "CREATE";
        if (this.draft.rulesJson == null || this.draft.rulesJson.isBlank() || "{}".equals(this.draft.rulesJson)) {
            this.draft.rulesJson = SettingsJson.toJson(context.settings);
        }
        this.id = safe(this.draft.id);
        this.name = safe(this.draft.name);
        this.maxEntrantsText = String.valueOf(this.draft.maxEntrants < 2 ? 32 : this.draft.maxEntrants);
        if (this.context.settings != null && this.context.settings.format != null) {
            this.draft.format = this.context.settings.format.name();
        }
    }

    private static List<Integer> integerRange(int minimum, int maximum) {
        List<Integer> values = new ArrayList<>();
        for (int i = minimum; i <= maximum; i++) values.add(i);
        return values;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String display(String value) {
        if (value == null || value.isBlank()) return "Unknown";
        String[] parts = value.toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (result.length() > 0) result.append(' ');
            if (!part.isEmpty()) result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }

    private int leftX() {
        return width / 2 - 155;
    }

    private int rightX() {
        return width / 2 + 5;
    }

    private int managePanelWidth() {
        return Math.min(520, Math.max(304, width - 16));
    }

    private int managePanelLeft() {
        return (width - managePanelWidth()) / 2;
    }

    private int manageListX() {
        return managePanelLeft() + 10;
    }

    private int manageDetailsX() {
        return managePanelLeft() + 178;
    }

    private int manageDetailsWidth() {
        return managePanelWidth() - 190;
    }

    private int visibleBracketRows() {
        return Math.max(1, Math.min(12, (height - 338) / 11));
    }

    @Override
    protected void drawPanels(GuiGraphics drawContext) {
        if ("MANAGE".equals(tab)) {
            int panelLeft = managePanelLeft();
            int panelWidth = managePanelWidth();
            Theme.panel(drawContext, panelLeft, 56, panelWidth, height - 102);
            Theme.panel(drawContext, panelLeft, height - 42, panelWidth, 40);
            Theme.panel(drawContext, manageListX() - 4, 80, 158, Math.max(80, height - 132));
            Theme.panel(drawContext, manageDetailsX() - 4, 80,
                    Math.max(110, manageDetailsWidth() + 8), Math.max(80, height - 132));
            drawContext.drawString(font, "TOURNAMENTS", manageListX(), 64, Theme.ACCENT);
            drawContext.drawString(font,
                    manageDetailsWidth() < 220 ? "BRACKET PREVIEW" : "TOURNAMENT DETAILS · BRACKET PREVIEW",
                    manageDetailsX(), 64, Theme.ACCENT);
        } else {
            Theme.panel(drawContext, width / 2 - 165, 56, 330, height - 102);
            Theme.panel(drawContext, width / 2 - 165, height - 42, 330, 40);
            drawContext.drawString(font, "TOURNAMENT SETUP", leftX(), 67, Theme.ACCENT);
            drawContext.drawString(font, "MAX ENTRANTS", leftX() + 220, 67, Theme.MUTED);
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(new UiButton(width / 2 - 155, 32, 88, 20, "Create", () -> setTab("CREATE"))
                .accent("CREATE".equals(tab)).tip("Configure a new tournament"));
        addRenderableWidget(new UiButton(width / 2 - 61, 32, 100, 20, "Existing", () -> setTab("MANAGE"))
                .accent("MANAGE".equals(tab)).tip("View and start tournaments that have already been created"));

        if ("MANAGE".equals(tab)) {
            initManageTab();
        } else {
            initCreateTab();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int direction = verticalAmount < 0 ? 1 : -1;
        if ("MANAGE".equals(tab)) {
            List<TournamentAdminView.Entry> entries = adminView == null ? List.of() : adminView.tournaments;
            int visibleRows = Math.max(1, Math.min(10, (height - 190) / 24));
            int listPages = Math.max(1, (int) Math.ceil(entries.size() / (double) visibleRows));
            boolean overList = mouseX >= manageListX() - 4 && mouseX <= manageListX() + 154
                    && mouseY >= 80 && mouseY < height - 52;
            if (overList && listPages > 1) {
                int next = Math.max(0, Math.min(listPages - 1, listPage + direction));
                if (next != listPage) {
                    listPage = next;
                    rebuildWidgets();
                }
                return true;
            }

            int previewCount = adminView == null || adminView.bracketPreview == null
                    ? 0 : adminView.bracketPreview.size();
            int rowsPerPage = visibleBracketRows();
            int previewPages = Math.max(1, (int) Math.ceil(previewCount / (double) rowsPerPage));
            boolean overPreview = mouseX >= manageDetailsX() - 4
                    && mouseX <= manageDetailsX() + manageDetailsWidth() + 4
                    && mouseY >= 190 && mouseY < height - 52;
            if (overPreview && previewPages > 1) {
                int next = Math.max(0, Math.min(previewPages - 1, bracketPage + direction));
                if (next != bracketPage) {
                    bracketPage = next;
                    rebuildWidgets();
                }
                return true;
            }
        }

        setTab("CREATE".equals(tab) ? "MANAGE" : "CREATE");
        return true;
    }

    private void setTab(String next) {
        if (next.equals(tab)) {
            if ("MANAGE".equals(next)) refreshAdminList();
            return;
        }
        tab = next;
        localMessage = "";
        if ("MANAGE".equals(tab)) {
            refreshAdminList();
        } else {
            rebuildWidgets();
        }
    }

    private void refreshAdminList() {
        String selected = adminView == null ? "" : safe(adminView.selectedId);
        ClientServices.NETWORK.send(new TournamentActionPayload("admin_refresh", selected, ""));
    }

    private void initCreateTab() {
        int left = leftX();
        int right = rightX();
        int columnWidth = 150;

        addRenderableWidget(new UiTextInput(left, 82, 96, 20, "Tournament ID")
                .maxLength(32).text(id).onChange(value -> {
                    id = value;
                    draft.id = value;
                }).tip("Unique ID using letters, numbers, underscores or hyphens"));
        addRenderableWidget(new UiTextInput(left + 100, 82, 116, 20, "Tournament name")
                .maxLength(64).text(name).onChange(value -> {
                    name = value;
                    draft.name = value;
                }).tip("Name displayed to players"));
        addRenderableWidget(new UiTextInput(left + 220, 82, 90, 20, "Max entrants")
                .maxLength(3).text(maxEntrantsText).onChange(value -> maxEntrantsText = value)
                .tip("Maximum number of players who can register (2-256). Registration closes automatically at this limit."));

        List<BattleFormat> formats = new ArrayList<>();
        for (String format : context.formats) {
            try {
                formats.add(BattleFormat.valueOf(format));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (formats.isEmpty()) formats.add(BattleFormat.NORMAL);
        BattleFormat selectedFormat;
        try {
            selectedFormat = BattleFormat.valueOf(draft.format);
        } catch (RuntimeException exception) {
            selectedFormat = formats.get(0);
        }
        if (!formats.contains(selectedFormat)) selectedFormat = formats.get(0);
        draft.format = selectedFormat.name();
        if (context.settings != null) context.settings.format = selectedFormat;

        addRenderableWidget(new UiCycle<>(left, 108, columnWidth, 20, "Format", formats, selectedFormat,
                BattleFormat::display, value -> {
                    draft.format = value.name();
                    context.settings.format = value;
                    draft.rulesJson = SettingsJson.toJson(context.settings);
                }).tip("Battle format for every tournament match"));
        addRenderableWidget(new UiCycle<>(right, 108, columnWidth, 20, "Bracket", BRACKETS, draft.bracketType,
                TournamentBuilderScreen::display, value -> {
                    draft.bracketType = value;
                    if (!"SINGLE_ELIMINATION".equals(value)) draft.thirdPlaceMatch = false;
                    rebuildWidgets();
                }).tip("Choose the tournament progression format"));
        addRenderableWidget(new UiCycle<>(left, 132, columnWidth, 20, "Seeding", SEEDING, draft.seeding,
                TournamentBuilderScreen::display, value -> draft.seeding = value)
                .tip("Choose normal entrant ordering. Elo-weighted bracket overrides this to pair similar format ratings."));
        addRenderableWidget(new UiCycle<>(right, 132, columnWidth, 20, "Best of", BEST_OF, draft.bestOf,
                value -> String.valueOf(value), value -> draft.bestOf = value)
                .tip("Number of battles in each match series"));
        addRenderableWidget(new UiToggle(left, 156, columnWidth, 20, "Third-place match", draft.thirdPlaceMatch,
                value -> draft.thirdPlaceMatch = value).enabled("SINGLE_ELIMINATION".equals(draft.bracketType))
                .tip("Create a match between semifinal losers"));
        addRenderableWidget(new UiToggle(right, 156, columnWidth, 20, "Grand-final reset", draft.grandFinalReset,
                value -> draft.grandFinalReset = value).enabled("DOUBLE_ELIMINATION".equals(draft.bracketType))
                .tip("Play a reset final if the losers-bracket champion wins the first final"));
        addRenderableWidget(new UiCycle<>(left, 180, columnWidth, 20, "Swiss rounds", SWISS_ROUNDS, draft.swissRounds,
                value -> value == 0 ? "Auto" : String.valueOf(value), value -> draft.swissRounds = value)
                .enabled("SWISS".equals(draft.bracketType)).tip("Number of Swiss rounds; Auto uses the entrant count"));
        addRenderableWidget(new UiCycle<>(right, 180, columnWidth, 20, "RR legs", ROUND_ROBIN_LEGS, draft.roundRobinLegs,
                value -> String.valueOf(value), value -> draft.roundRobinLegs = value)
                .enabled("ROUND_ROBIN".equals(draft.bracketType)).tip("How many times every pair meets"));
        addRenderableWidget(new UiCycle<>(left, 204, columnWidth, 20, "Pool size", PLAYERS_PER_MATCH, draft.playersPerMatch,
                value -> String.valueOf(value), value -> draft.playersPerMatch = value)
                .enabled("FREE_FOR_ALL".equals(draft.bracketType))
                .tip("Maximum entrants per pool; each pool plays a round-robin of 1v1 duels"));
        addRenderableWidget(new UiCycle<>(right, 204, columnWidth, 20, "Win points", POINTS, draft.pointsWin,
                value -> String.valueOf(value), value -> draft.pointsWin = value)
                .tip("Standings points awarded for a win"));
        addRenderableWidget(new UiCycle<>(left, 228, columnWidth, 20, "Draw points", POINTS, draft.pointsDraw,
                value -> String.valueOf(value), value -> draft.pointsDraw = value)
                .enabled(List.of("ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(draft.bracketType))
                .tip("Standings points awarded for a draw"));
        addRenderableWidget(new UiCycle<>(right, 228, columnWidth, 20, "Loss points", POINTS, draft.pointsLoss,
                value -> String.valueOf(value), value -> draft.pointsLoss = value)
                .tip("Standings points awarded for a loss"));
        addRenderableWidget(new UiToggle(left, 252, columnWidth, 20, "Elo-weighted bracket", draft.eloWeighted,
                value -> draft.eloWeighted = value)
                .tip("Pair players with similar Elo in this tournament's battle format. Knockout brackets pair adjacent ratings; Swiss respects points and avoids rematches; FFA groups similar ratings."));
        int footerY = height - 32;
        int footerLeft = width / 2 - 155;
        addRenderableWidget(new UiButton(footerLeft, footerY, 56, 20, "Close", this::onClose));
        addRenderableWidget(new UiButton(footerLeft + 64, footerY, 96, 20, "Edit Rules", this::editRules)
                .tip("Open the full battle rules editor"));
        addRenderableWidget(new UiButton(footerLeft + 168, footerY, 142, 20, "Create Tournament", this::create)
                .accent(true).tip("Validate and create this tournament on the server"));
    }

    private void initManageTab() {
        List<TournamentAdminView.Entry> entries = adminView == null ? List.of() : adminView.tournaments;
        int visibleRows = Math.max(1, Math.min(10, (height - 190) / 24));
        int pages = Math.max(1, (int) Math.ceil(entries.size() / (double) visibleRows));
        listPage = Math.max(0, Math.min(listPage, pages - 1));
        int start = listPage * visibleRows;
        for (int row = 0; row < visibleRows && start + row < entries.size(); row++) {
            TournamentAdminView.Entry entry = entries.get(start + row);
            String label = shortText(entry.name, 16) + " " + entry.entrantCount + "/" + entry.maxEntrants;
            addRenderableWidget(new UiButton(manageListX(), 86 + row * 24, 150, 20, label,
                    () -> selectTournament(entry.id)).accent(entry.id.equals(adminView.selectedId))
                    .tip(entry.name + " · " + entry.status + " · " + entry.id));
        }
        if (pages > 1) {
            addRenderableWidget(new UiButton(manageListX(), height - 74, 48, 20, "Prev", () -> {
                listPage = Math.max(0, listPage - 1);
                rebuildWidgets();
            }).enabled(listPage > 0));
            addRenderableWidget(new UiButton(manageListX() + 54, height - 74, 48, 20, "Next", () -> {
                listPage = Math.min(pages - 1, listPage + 1);
                rebuildWidgets();
            }).enabled(listPage + 1 < pages));
        }

        TournamentAdminView.Entry selected = selectedEntry();
        if (selected != null) {
            boolean canStart = "REGISTRATION".equals(selected.status) && selected.entrantCount >= 2;
            boolean canCancel = "REGISTRATION".equals(selected.status) || "ACTIVE".equals(selected.status);
            if (canCancel) {
                boolean confirmingCancel = selected.id.equals(cancelConfirmId);
                int cancelWidth = Math.min(112, Math.max(68, manageDetailsWidth() - 4));
                addRenderableWidget(new UiButton(manageDetailsX() + manageDetailsWidth() - cancelWidth, 84,
                        cancelWidth, 20, confirmingCancel ? "Confirm" : "Cancel", this::cancelSelected)
                        .tip(confirmingCancel ? "Confirm cancellation and release all tournament team locks"
                                : "Cancel this tournament. Existing battles finish normally; no tournament result is awarded."));
            }
            int actionButtonWidth = manageDetailsWidth() >= 210 ? 80 : 48;
            int actionGap = manageDetailsWidth() >= 210 ? 6 : 4;
            String refreshLabel = actionButtonWidth < 60 ? "Ref" : "Refresh";
            String startLabel = actionButtonWidth < 60 ? "Start" : "Start Now";
            addRenderableWidget(new UiButton(manageDetailsX(), height - 106, actionButtonWidth, 20,
                    refreshLabel, this::refreshAdminList).tip("Refresh tournament status, entrants and bracket"));
            addRenderableWidget(new UiButton(manageDetailsX() + actionButtonWidth + actionGap, height - 106,
                    actionButtonWidth, 20, startLabel, this::startSelected)
                    .accent(true).enabled(canStart)
                    .tip(canStart ? "Start this tournament now, even below its entrant cap"
                            : "A tournament needs at least two entrants and must still be in registration"));

            int previewCount = adminView.bracketPreview == null ? 0 : adminView.bracketPreview.size();
            int rowsPerPage = visibleBracketRows();
            int previewPages = Math.max(1, (int) Math.ceil(previewCount / (double) rowsPerPage));
            bracketPage = Math.max(0, Math.min(bracketPage, previewPages - 1));
            if (previewPages > 1) {
                int pageButtonWidth = manageDetailsWidth() >= 150 ? 48 : 42;
                int pageButtonGap = manageDetailsWidth() >= 150 ? 6 : 4;
                addRenderableWidget(new UiButton(manageDetailsX(), height - 74, pageButtonWidth, 20, "Prev", () -> {
                    bracketPage = Math.max(0, bracketPage - 1);
                    rebuildWidgets();
                }).enabled(bracketPage > 0));
                addRenderableWidget(new UiButton(manageDetailsX() + pageButtonWidth + pageButtonGap, height - 74,
                        pageButtonWidth, 20, "Next", () -> {
                            bracketPage = Math.min(previewPages - 1, bracketPage + 1);
                            rebuildWidgets();
                        }).enabled(bracketPage + 1 < previewPages));
            }
        } else {
            addRenderableWidget(new UiButton(manageDetailsX(), height - 106, 80, 20, "Refresh", this::refreshAdminList));
        }
        addRenderableWidget(new UiButton(manageListX(), height - 32, 56, 20, "Close", this::onClose));
    }

    private static String shortText(String value, int max) {
        String safe = value == null ? "" : value;
        return safe.length() <= max ? safe : safe.substring(0, Math.max(1, max - 1)) + "…";
    }

    private TournamentAdminView.Entry selectedEntry() {
        if (adminView == null || adminView.tournaments == null) return null;
        for (TournamentAdminView.Entry entry : adminView.tournaments) {
            if (entry.id.equals(adminView.selectedId)) return entry;
        }
        return null;
    }

    private void selectTournament(String selectedId) {
        if (adminView == null) adminView = new TournamentAdminView();
        adminView.selectedId = selectedId;
        cancelConfirmId = "";
        localMessage = "Loading bracket preview...";
        bracketPage = 0;
        rebuildWidgets();
        ClientServices.NETWORK.send(new TournamentActionPayload("admin_select", selectedId, ""));
    }

    private void startSelected() {
        TournamentAdminView.Entry selected = selectedEntry();
        if (selected != null) {
            ClientServices.NETWORK.send(new TournamentActionPayload("admin_start", selected.id, ""));
        }
    }

    private void cancelSelected() {
        TournamentAdminView.Entry selected = selectedEntry();
        if (selected == null || !("REGISTRATION".equals(selected.status) || "ACTIVE".equals(selected.status))) {
            cancelConfirmId = "";
            return;
        }
        if (!selected.id.equals(cancelConfirmId)) {
            cancelConfirmId = selected.id;
            localMessage = "Click Confirm to cancel " + shortText(selected.name, 28) + ".";
            rebuildWidgets();
            return;
        }
        cancelConfirmId = "";
        localMessage = "";
        ClientServices.NETWORK.send(new TournamentActionPayload("admin_cancel", selected.id, ""));
    }

    private void editRules() {
        draft.id = id.trim();
        draft.name = name.trim();
        try {
            int parsedMax = Integer.parseInt(maxEntrantsText.trim());
            if (parsedMax < 2 || parsedMax > MAX_ENTRANTS_LIMIT) {
                localMessage = "Maximum entrants must be between 2 and 256.";
                return;
            }
            draft.maxEntrants = parsedMax;
        } catch (NumberFormatException exception) {
            localMessage = "Maximum entrants must be a number from 2 to 256.";
            return;
        }
        draft.rulesJson = SettingsJson.toJson(context.settings);
        context.settings.format = BattleFormat.valueOf(draft.format);
        minecraft.setScreen(new ChallengeConfigScreen(ChallengeConfigScreen.Mode.TOURNAMENT, draft,
                context.withSettings(context.settings)));
    }

    private void create() {
        draft.id = id.trim();
        draft.name = name.trim();
        try {
            draft.maxEntrants = Integer.parseInt(maxEntrantsText.trim());
        } catch (NumberFormatException exception) {
            localMessage = "Maximum entrants must be a number from 2 to 256.";
            return;
        }
        if (draft.maxEntrants < 2 || draft.maxEntrants > MAX_ENTRANTS_LIMIT) {
            localMessage = "Maximum entrants must be between 2 and 256.";
            return;
        }
        localMessage = "";
        if (draft.rulesJson == null || draft.rulesJson.isBlank() || "{}".equals(draft.rulesJson)) {
            draft.rulesJson = SettingsJson.toJson(context.settings);
        }
        ClientServices.NETWORK.send(new TournamentCreatePayload(draft.toJson()));
    }

    @Override
    public void render(GuiGraphics drawContext, int mouseX, int mouseY, float delta) {
        super.render(drawContext, mouseX, mouseY, delta);
        if ("MANAGE".equals(tab)) {
            renderManageDetails(drawContext);
        } else {
            String bracket = display(draft.bracketType);
            String helper = switch (draft.bracketType) {
                case "SINGLE_ELIMINATION" -> "One loss eliminates an entrant.";
                case "DOUBLE_ELIMINATION" -> "Entrants leave after two losses; includes a grand final.";
                case "ROUND_ROBIN" -> "Every entrant plays every other entrant.";
                case "SWISS" -> "Entrants are paired across rounds using standings.";
                default -> "Create grouped free-for-all tournament rounds.";
            };
            String eloSummary = draft.eloWeighted ? " · Elo weighted" : "";

            if (height >= 350) {
                drawContext.drawString(font, bracket + " · " + helper + eloSummary,
                        width / 2 - 155, height - 58, Theme.MUTED);
            }
            if (!localMessage.isBlank()) {
                drawContext.drawString(font, localMessage,
                        width / 2 - 155, height - 72, 0xFFFF7777);
            }
        }
        renderTooltips(drawContext, mouseX, mouseY);
    }

    private void renderManageDetails(GuiGraphics drawContext) {
        TournamentAdminView.Entry selected = selectedEntry();
        int x = manageDetailsX();
        if (selected == null) {
            String message = adminView == null || adminView.tournaments.isEmpty()
                    ? "No tournaments have been created yet."
                    : "Select a tournament from the list to preview its bracket.";
            drawContext.drawString(font, message, x, 90, Theme.MUTED);
        } else {
            boolean canCancel = "REGISTRATION".equals(selected.status) || "ACTIVE".equals(selected.status);
            int titleChars = Math.max(5, (manageDetailsWidth() - (canCancel ? 82 : 0)) / 6);
            drawContext.drawString(font, shortText(selected.name, titleChars), x, 88, Theme.TEXT);
            drawContext.drawString(font, "ID: " + selected.id, x, 105, Theme.MUTED);
            drawContext.drawString(font,
                    "Status: " + display(selected.status) + " · Entrants: "
                            + selected.entrantCount + "/" + selected.maxEntrants,
                    x, 122, "ACTIVE".equals(selected.status) ? Theme.ACCENT
                            : "CANCELLED".equals(selected.status) ? 0xFFFFC76A : Theme.TEXT);
            drawContext.drawString(font,
                    "Format: " + display(selected.format) + " · " + display(selected.bracketType),
                    x, 139, Theme.TEXT);
            String signupStatus = "Signups: " + (selected.signupOpen ? "Open" : "Closed")
                    + (selected.eloWeighted ? " · Elo weighted" : " · Standard seeding");
            drawContext.drawString(font, signupStatus, x, 156,
                    selected.signupOpen ? 0xFF75D69A : Theme.MUTED);
            drawContext.drawString(font, "BRACKET PREVIEW", x, 180, Theme.ACCENT);

            String note = adminView == null ? "" : safe(adminView.previewNote);
            if (!note.isBlank()) {
                drawContext.drawString(font, shortText(note, 88), x, 194, Theme.MUTED);
            }
            List<TournamentAdminView.BracketMatch> preview = adminView == null
                    || adminView.bracketPreview == null ? List.of() : adminView.bracketPreview;
            if (preview.isEmpty()) {
                String empty = adminView == null || adminView.previewNote.isBlank()
                        ? "No bracket matches to display yet." : adminView.previewNote;
                drawContext.drawString(font, shortText(empty, 88), x, 216, Theme.MUTED);
            } else {
                int rowsPerPage = visibleBracketRows();
                int start = bracketPage * rowsPerPage;
                int end = Math.min(preview.size(), start + rowsPerPage);
                for (int i = start; i < end; i++) {
                    TournamentAdminView.BracketMatch match = preview.get(i);
                    String stageValue = safe(match.stage);
                    String stage = switch (stageValue) {
                        case "WINNERS" -> "W";
                        case "LOSERS" -> "L";
                        case "GRAND_FINAL" -> "GF";
                        case "GRAND_FINAL_RESET" -> "GF Reset";
                        case "THIRD_PLACE" -> "3rd";
                        case "ROUND_ROBIN" -> "RR";
                        case "SWISS" -> "Swiss";
                        case "FREE_FOR_ALL" -> "Pool " + Math.max(1, match.poolNumber);
                        default -> display(match.stage);
                    };
                    String location = "FREE_FOR_ALL".equals(stageValue)
                            ? stage : "R" + Math.max(1, match.round) + " " + stage;
                    String matchup = match.bye ? match.playerA + " — BYE"
                            : match.playerA + " vs " + match.playerB;
                    String progression;
                    if (match.drawn) {
                        progression = " · Draw";
                    } else if (match.complete && !safe(match.winner).isBlank()) {
                        progression = " · Won: " + match.winner;
                    } else if (match.nextMatchNumber > 0 && match.loserNextMatchNumber > 0) {
                        progression = " · W→M" + match.nextMatchNumber + " L→M" + match.loserNextMatchNumber;
                    } else if (match.nextMatchNumber > 0) {
                        progression = " → M" + match.nextMatchNumber;
                    } else if (match.loserNextMatchNumber > 0) {
                        progression = " · Loser → M" + match.loserNextMatchNumber;
                    } else if ("WINNERS".equals(stageValue) || "GRAND_FINAL".equals(stageValue)) {
                        progression = " · Title match";
                    } else {
                        progression = "";
                    }
                    String line = location + " · M" + match.number + ": " + matchup + progression;
                    String score = safe(match.score);
                    if (!score.isBlank() && match.complete && !match.bye) {
                        line += " [" + score + "]";
                    }
                    int color = match.complete ? Theme.MUTED : Theme.TEXT;
                    int maxLineChars = Math.max(20, manageDetailsWidth() / 6);
                    drawContext.drawString(font, shortText(line, maxLineChars), x,
                            212 + (i - start) * 11, color);
                }
                int pages = Math.max(1, (int) Math.ceil(preview.size() / (double) rowsPerPage));
                String count = "Matches " + (start + 1) + "-" + end + " / "
                        + adminView.bracketPreviewTotal + " · Page " + (bracketPage + 1) + "/" + pages;
                drawContext.drawString(font, count, x, height - 88, Theme.MUTED);
            }
        }
        String serverMessage = adminView == null ? "" : safe(adminView.message);
        String message = !localMessage.isBlank() ? localMessage : serverMessage;
        if (!message.isBlank()) {
            drawContext.drawString(font, shortText(message, 104), manageListX(), height - 58,
                    message.toLowerCase().contains("started") ? 0xFF75D69A : Theme.MUTED);
        }
    }
}
