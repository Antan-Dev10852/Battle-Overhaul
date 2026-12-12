package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.network.TournamentActionPayload;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.Tipped;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import antan.cobblemon_battle_overhaul.tournament.Tournament;
import antan.cobblemon_battle_overhaul.tournament.TournamentView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class TournamentScreen extends ThemedScreen {
    private static final int PANEL_TOP = 52;
    private static final int PANEL_BOTTOM_GAP = 40;
    private static final int LIST_ROW_HEIGHT = 32;
    private static final int LIST_ROW_STEP = 37;

    private TournamentView view;
    private int tournamentScroll;
    private int detailScroll;
    private int teamScroll;
    private int rulesScroll;

    public TournamentScreen(TournamentView view) {
        super(Component.literal("Tournaments"));
        this.view = view;
    }

    public void updateView(TournamentView updated) {
        if (updated == null) {
            return;
        }
        boolean sameSelection = view != null
                && safe(view.tab).equals(safe(updated.tab))
                && safe(view.selectedId).equals(safe(updated.selectedId));
        view = updated;
        tournamentScroll = clamp(tournamentScroll, 0, Math.max(0, tournaments().size() - visibleTournamentRows()));
        if (!sameSelection) {
            detailScroll = 0;
            teamScroll = 0;
            rulesScroll = 0;
        }
        detailScroll = clamp(detailScroll, 0, maxDetailScroll());
        teamScroll = clamp(teamScroll, 0, maxTeamScroll());
        rulesScroll = clamp(rulesScroll, 0, maxRuleScroll());
        rebuildWidgets();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private int contentWidth() {
        return Math.min(600, Math.max(224, width - 16));
    }

    private int listWidth() {
        return Math.min(145, Math.max(96, contentWidth() / 3));
    }

    private int leftX() {
        return Math.max(8, (width - contentWidth()) / 2);
    }

    private int rightX() {
        return leftX() + listWidth() + 8;
    }

    private int rightWidth() {
        return contentWidth() - listWidth() - 8;
    }

    private int footerY() {
        return height - 28;
    }

    private int visibleTournamentRows() {
        return Math.max(1, (height - 138) / LIST_ROW_STEP);
    }

    private int detailTop() {
        return 158;
    }

    private int detailBottom() {
        return Math.max(detailTop() + 12, height - 106);
    }

    private int visibleDetailLines() {
        return Math.max(1, (detailBottom() - detailTop()) / 12);
    }

    private int visibleTeamRows() {
        return Math.max(1, (detailBottom() - detailTop()) / TeamPreviewRenderer.ROW_STEP);
    }

    private int maxTeamScroll() {
        return Math.max(0, size(view == null ? null : view.teamMembers) - visibleTeamRows());
    }

    private int maxRuleScroll() {
        return Math.max(0, size(view == null ? null : view.rules) - visibleDetailLines());
    }

    private int maxDetailScroll() {
        Tournament selected = selected();
        if (selected == null) {
            return 0;
        }
        if (isRegistrationView(selected)) {
            return Math.max(0, size(view.rules) - visibleDetailLines());
        }
        return Math.max(0, Math.max(size(selected.entrants), size(selected.matches)) - visibleMatchRows());
    }

    private int visibleMatchRows() {
        return Math.max(1, (detailBottom() - detailTop()) / 39);
    }

    private static int size(List<?> values) {
        return values == null ? 0 : values.size();
    }

    private List<Tournament> tournaments() {
        return view == null || view.tournaments == null ? List.of() : view.tournaments;
    }

    private Tournament selected() {
        return view == null ? null : view.selected;
    }

    private boolean isRegistrationView(Tournament tournament) {
        return "ACTIVE".equals(view.tab) && "REGISTRATION".equals(tournament.status);
    }

    @Override
    protected void drawPanels(GuiGraphics context) {
        Theme.panel(context, leftX(), PANEL_TOP, listWidth(), height - PANEL_TOP - PANEL_BOTTOM_GAP);
        Theme.panel(context, rightX(), PANEL_TOP, rightWidth(), height - PANEL_TOP - PANEL_BOTTOM_GAP);
    }

    @Override
    protected void init() {
        int center = width / 2;
        String[] tabs = {"ACTIVE", "BRACKETS", "PAST"};
        String[] labels = {"Signups", "Live Brackets", "Past Results"};
        int tabGap = 4;
        int tabWidth = Math.min(104, (width - 16 - tabGap * 2) / 3);
        int tabX = center - (tabWidth * 3 + tabGap * 2) / 2;
        for (int i = 0; i < tabs.length; i++) {
            String tab = tabs[i];
            addRenderableWidget(new UiButton(tabX + i * (tabWidth + tabGap), 27, tabWidth, 19, labels[i], () -> send("tab", tab, ""))
                    .accent(tab.equals(view.tab))
                    .tip(switch (tab) {
                        case "ACTIVE" -> "Browse open tournaments and register your team";
                        case "BRACKETS" -> "Follow active tournament brackets and match results";
                        default -> "Review completed tournaments and final standings";
                    }));
        }

        List<Tournament> tournaments = tournaments();
        tournamentScroll = clamp(tournamentScroll, 0,
                Math.max(0, tournaments.size() - visibleTournamentRows()));
        int rowStart = 80;
        for (int i = 0; i < visibleTournamentRows() && tournamentScroll + i < tournaments.size(); i++) {
            Tournament tournament = tournaments.get(tournamentScroll + i);
            boolean selected = view.selectedId != null && view.selectedId.equals(tournament.id);
            int rowY = rowStart + i * LIST_ROW_STEP;
            addRenderableWidget(new TournamentRowButton(leftX() + 8, rowY, listWidth() - 16, LIST_ROW_HEIGHT,
                    tournament, selected, () -> send("select", tournament.id, safe(view.tab))));
        }

        Tournament selected = selected();
        if (selected != null && isRegistrationView(selected)) {
            addRenderableWidget(new UiButton(rightX() + 8, height - 67, 138, 20, view.isRegistered ? "Registered" : "Confirm Signup",
                    () -> send("signup", selected.id, ""))
                    .accent(true)
                    .enabled(view.canSignup)
                    .tip(view.isRegistered ? "Your tournament entry is already registered"
                            : (safe(view.signupReason).isBlank() ? "Register the team shown in this preview" : safe(view.signupReason))));
        }

        int footerX = center - (selected == null ? 86 : 137);
        if (selected != null) {
            addRenderableWidget(new UiButton(footerX, footerY(), 88, 20, "Back to List",
                    () -> send("back", safe(view.tab), ""))
                    .tip("Return to the tournament list"));
            footerX += 94;
        }
        addRenderableWidget(new UiButton(footerX, footerY(), 78, 20, "Refresh",
                () -> send("refresh", safe(view.selectedId), safe(view.tab)))
                .tip("Refresh tournament details and bracket state"));
        footerX += 84;
        addRenderableWidget(new UiButton(footerX, footerY(), 78, 20, "Close", this::onClose));
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        drawTournamentList(context);
        Tournament selected = selected();
        if (selected == null) {
            drawEmptySelection(context);
        } else {
            drawDetails(context, selected);
        }
        if (view.message != null && !view.message.isBlank()) {
            context.drawString(font, font.plainSubstrByWidth(view.message, rightWidth() - 18),
                    rightX() + 9, height - 48, Theme.ACCENT);
        }
        renderTooltips(context, mouseX, mouseY);
    }

    private void drawTournamentList(GuiGraphics context) {
        int x = leftX() + 9;
        context.drawString(font, "TOURNAMENTS", x, 60, Theme.ACCENT);
        List<Tournament> tournaments = tournaments();
        if (tournaments.isEmpty()) {
            String message = switch (safe(view.tab)) {
                case "BRACKETS" -> "No live brackets";
                case "PAST" -> "No past tournaments";
                default -> "No open tournaments";
            };
            drawWrapped(context, message, x, 86, listWidth() - 20, Theme.MUTED, 11, 3);
            return;
        }
        int end = Math.min(tournaments.size(), tournamentScroll + visibleTournamentRows());
        if (tournamentScroll > 0) {
            context.drawString(font, "↑ Scroll for newer", x, 70, Theme.MUTED);
        }
        if (tournaments.size() > visibleTournamentRows()) {
            String page = "Showing " + (tournamentScroll + 1) + "-" + end + " of " + tournaments.size();
            context.drawString(font, font.plainSubstrByWidth(page, listWidth() - 18),
                    x, height - 51, Theme.MUTED);
        }
    }

    private void drawEmptySelection(GuiGraphics context) {
        int x = rightX() + 14;
        context.drawCenteredString(font, Component.literal("Select a tournament"), rightX() + rightWidth() / 2,
                112, Theme.TEXT);
        drawWrapped(context, "Choose an entry from the list to view its rules, registered players, bracket and results.",
                x + 14, 132, rightWidth() - 56, Theme.MUTED, 12, 5);
        context.drawCenteredString(font, Component.literal("Tournament details will appear here"),
                rightX() + rightWidth() / 2, 220, Theme.TEXT_DISABLED);
    }

    private void drawDetails(GuiGraphics context, Tournament tournament) {
        int x = rightX() + 9;
        int right = rightX() + rightWidth() - 9;
        String name = tournament.name == null || tournament.name.isBlank() ? tournament.id : tournament.name;
        context.drawString(font, font.plainSubstrByWidth(name, rightWidth() - 20),
                x, 60, Theme.TEXT);
        String status = display(tournament.status);
        int statusColor = statusColor(tournament.status);
        int statusX = right - font.width(status);
        context.drawString(font, status, statusX, 60, statusColor);
        context.drawString(font,
                display(tournament.format) + "  ·  " + display(tournament.bracketType), x, 75, Theme.MUTED);

        int statWidth = Math.min(126, Math.max(54, (rightWidth() - 34) / 2));
        int secondStatX = x + statWidth + 14;
        drawStat(context, "FORMAT", display(tournament.format), x, 99, statWidth);
        drawStat(context, "BRACKET", display(tournament.bracketType), secondStatX, 99, statWidth);
        drawStat(context, "ENTRANTS", String.valueOf(size(tournament.entrants)), x, 124, statWidth);
        drawStat(context, "SERIES", "Best of " + Math.max(1, tournament.bestOf), secondStatX, 124, statWidth);

        if (isRegistrationView(tournament)) {
            drawRegistration(context, tournament);
        } else {
            drawBracket(context, tournament);
        }
    }

    private void drawStat(GuiGraphics context, String label, String value, int x, int y, int availableWidth) {
        context.drawString(font, label, x, y, Theme.MUTED);
        context.drawString(font, font.plainSubstrByWidth(value, availableWidth), x, y + 10, Theme.TEXT);
    }

    private void drawRegistration(GuiGraphics context, Tournament tournament) {
        int x = rightX() + 9;
        int leftColumnWidth = Math.min(220, Math.max(100, (rightWidth() - 26) / 2));
        int split = x + leftColumnWidth;
        int rightEdge = rightX() + rightWidth() - 8;
        int top = detailTop();
        int bottom = detailBottom();
        context.drawString(font, "YOUR TEAM", x, 148, Theme.ACCENT);
        context.drawString(font, "TOURNAMENT RULES", split, 148, Theme.ACCENT);

        context.enableScissor(x, top, split - 8, bottom);
        List<antan.cobblemon_battle_overhaul.preview.PreviewEntry> members = view.teamMembers == null
                ? List.of() : view.teamMembers;
        int teamEnd = Math.min(members.size(), teamScroll + visibleTeamRows());
        for (int i = teamScroll; i < teamEnd; i++) {
            TeamPreviewRenderer.drawEntry(context, font, members.get(i), x,
                    top + (i - teamScroll) * TeamPreviewRenderer.ROW_STEP, Math.max(96, leftColumnWidth - 8), false, 0);
        }
        context.disableScissor();

        context.enableScissor(split + 8, top, rightEdge, bottom);
        drawLines(context, view.rules, split + 8, top, Math.max(20, rightEdge - split - 8), rulesScroll, Theme.TEXT);
        context.disableScissor();

        if (view.isRegistered) {
            context.drawString(font, "Your entry is confirmed. Your registered team is locked.",
                    x, height - 91, Theme.ACCENT);
        } else if (view.teamErrors != null && !view.teamErrors.isEmpty()) {
            context.drawString(font, "TEAM DOES NOT MEET THE RULES", x, height - 91, 0xFFFF6B75);
            String firstError = view.teamErrors.get(0);
            context.drawString(font, font.plainSubstrByWidth(firstError, rightWidth() - 20),
                    x, height - 80, 0xFFFF9A9F);
        } else if (!view.signupOpen) {
            context.drawString(font, "Registration is currently closed.", x, height - 86, Theme.MUTED);
        } else if (!view.canSignup) {
            String reason = safe(view.signupReason);
            if (reason.isBlank()) reason = "You are not eligible to join this tournament.";
            context.drawString(font, "CANNOT JOIN TOURNAMENT", x, height - 92, 0xFFFF6B75);
            drawWrapped(context, reason, x, height - 81, rightWidth() - 20, 0xFFFF9A9F, 10, 2);
        } else {
            context.drawString(font, "Review your team and rules before confirming.",
                    x, height - 86, Theme.MUTED);
        }
        if (members.isEmpty()) {
            context.drawString(font, "No team members detected", x, top, Theme.MUTED);
        }
        if (view.rules == null || view.rules.isEmpty()) {
            context.drawString(font, "No additional rules", split, top, Theme.MUTED);
        }
        if (members.size() > visibleTeamRows()) {
            context.drawString(font, "Scroll for full team", x, bottom - 10, Theme.MUTED);
        }
    }

    private void drawBracket(GuiGraphics context, Tournament tournament) {
        int entrantsX = rightX() + 9;
        int standingsWidth = Math.min(124, Math.max(84, rightWidth() / 3));
        int matchesX = rightX() + standingsWidth;
        int matchesWidth = Math.max(48, rightX() + rightWidth() - matchesX - 8);
        context.drawString(font, "STANDINGS", entrantsX, 148, Theme.ACCENT);
        context.drawString(font, "MATCHES", matchesX, 148, Theme.ACCENT);

        List<Tournament.Entrant> entrants = new ArrayList<>(tournament.entrants == null ? List.of() : tournament.entrants);
        if ("PAST".equals(view.tab) || "FINISHED".equals(tournament.status)) {
            entrants.sort(Comparator.comparingInt((Tournament.Entrant entrant) -> entrant.placement > 0
                            ? entrant.placement : Integer.MAX_VALUE)
                    .thenComparing(Comparator.comparingInt((Tournament.Entrant entrant) -> entrant.points).reversed())
                    .thenComparing(Comparator.comparingInt((Tournament.Entrant entrant) -> entrant.wins).reversed())
                    .thenComparingInt(entrant -> entrant.losses)
                    .thenComparingInt(entrant -> entrant.seed));
        } else if (List.of("ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(tournament.bracketType)) {
            entrants.sort(Comparator.comparingInt((Tournament.Entrant entrant) -> entrant.points).reversed()
                    .thenComparing(Comparator.comparingInt((Tournament.Entrant entrant) -> entrant.wins).reversed())
                    .thenComparingInt(entrant -> entrant.losses)
                    .thenComparingInt(entrant -> entrant.seed));
        } else {
            entrants.sort(Comparator.comparingInt(entrant -> entrant.seed));
        }
        List<Tournament.TournamentMatch> matches = new ArrayList<>(tournament.matches == null ? List.of() : tournament.matches);
        matches.sort(Comparator.comparingInt((Tournament.TournamentMatch match) -> stageOrder(match.stage))
                .thenComparingInt(match -> match.round)
                .thenComparingInt(match -> match.number));

        int top = detailTop();
        int bottom = detailBottom();
        context.enableScissor(entrantsX, top, matchesX - 8, bottom);
        int entrantStart = detailScroll;
        int entrantEnd = Math.min(entrants.size(), entrantStart + visibleMatchRows());
        for (int i = entrantStart; i < entrantEnd; i++) {
            Tournament.Entrant entrant = entrants.get(i);
            int y = top + (i - entrantStart) * 18;
            String name = entrant.playerName == null ? "Unknown" : entrant.playerName;
            String line = (i + 1) + ". " + name;
            context.drawString(font, font.plainSubstrByWidth(line, Math.max(24, standingsWidth - 14)), entrantsX, y, entrant.eliminated ? Theme.TEXT_DISABLED : Theme.TEXT);
            context.drawString(font, entrant.points + " pts  " + entrant.wins + "W-" + entrant.draws
                            + "D-" + entrant.losses + "L",
                    entrantsX + 5, y + 9, Theme.MUTED);
        }
        context.disableScissor();

        context.enableScissor(matchesX, top, rightX() + rightWidth() - 8, bottom);
        int matchStart = detailScroll;
        int matchEnd = Math.min(matches.size(), matchStart + visibleMatchRows());
        for (int i = matchStart; i < matchEnd; i++) {
            Tournament.TournamentMatch match = matches.get(i);
            int y = top + (i - matchStart) * 39;
            context.blitSprite(Theme.id("button"), matchesX, y, matchesWidth, 36);
            String stage = stageName(match.stage) + (match.poolNumber > 0 ? "  P" + match.poolNumber : "")
                    + "  R" + match.round + "  #" + match.number;
            context.drawString(font, font.plainSubstrByWidth(stage, matchesWidth - 10),
                    matchesX + 5, y + 4, stageColor(match.stage));
            String playerA = nameOf(tournament, match.playerA);
            String playerB = match.bye ? "BYE" : nameOf(tournament, match.playerB);
            String pairing = playerA + "  vs  " + playerB;
            context.drawString(font, font.plainSubstrByWidth(pairing, matchesWidth - 10),
                    matchesX + 5, y + 15, Theme.TEXT);
            String series = "  " + match.seriesWinsA + "-" + match.seriesWinsB;
            String outcome = match.drawn ? "Draw"
                    : match.complete ? "Winner: " + nameOf(tournament, match.winner) + series
                    : match.bye ? "Advanced by bye" : match.started ? "Match in progress" + series :
                    (match.score != null && !match.score.isBlank() ? match.score : "Awaiting match") + series;
            context.drawString(font, font.plainSubstrByWidth(outcome, matchesWidth - 10),
                    matchesX + 5, y + 26, match.complete ? Theme.ACCENT : Theme.MUTED);
        }
        context.disableScissor();

        if (entrants.isEmpty()) {
            context.drawString(font, "No registered entrants", entrantsX, top, Theme.MUTED);
        }
        if (matches.isEmpty()) {
            context.drawString(font, "The bracket has not been generated yet.", matchesX, top, Theme.MUTED);
        }
        if (Math.max(entrants.size(), matches.size()) > visibleMatchRows()) {
            context.drawString(font, "Scroll to view more", matchesX, height - 91, Theme.MUTED);
        }
    }

    private static int stageOrder(String stage) {
        if (stage == null) {
            return 9;
        }
        return switch (stage) {
            case "WINNERS" -> 0;
            case "LOSERS" -> 1;
            case "ROUND_ROBIN" -> 2;
            case "SWISS" -> 3;
            case "GRAND_FINAL" -> 4;
            case "GRAND_FINAL_RESET" -> 5;
            case "THIRD_PLACE" -> 6;
            case "FREE_FOR_ALL" -> 7;
            default -> 7;
        };
    }

    private static String stageName(String stage) {
        if (stage == null) {
            return "Match";
        }
        return switch (stage) {
            case "WINNERS" -> "Winners";
            case "LOSERS" -> "Losers";
            case "GRAND_FINAL" -> "Grand Final";
            case "GRAND_FINAL_RESET" -> "Final Reset";
            case "THIRD_PLACE" -> "3rd Place";
            case "ROUND_ROBIN" -> "Round Robin";
            case "SWISS" -> "Swiss";
            case "FREE_FOR_ALL" -> "FFA Pool";
            default -> display(stage);
        };
    }

    private static int stageColor(String stage) {
        if ("LOSERS".equals(stage)) {
            return 0xFFFFA15C;
        }
        if ("GRAND_FINAL".equals(stage) || "GRAND_FINAL_RESET".equals(stage)) {
            return Theme.ACCENT;
        }
        return Theme.MUTED;
    }

    private static String display(String value) {
        if (value == null || value.isBlank()) {
            return "Unknown";
        }
        String normalized = value.toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        StringBuilder result = new StringBuilder();
        for (String word : normalized.split(" ")) {
            if (word.isBlank()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static int statusColor(String status) {
        return switch (safe(status)) {
            case "REGISTRATION" -> 0xFF65D6A2;
            case "ACTIVE" -> Theme.ACCENT;
            case "FINISHED" -> Theme.MUTED;
            default -> Theme.TEXT;
        };
    }

    private static String nameOf(Tournament tournament, UUID id) {
        if (id == null || tournament.entrants == null) {
            return "TBD";
        }
        return tournament.entrants.stream()
                .filter(entrant -> id.equals(entrant.playerId))
                .map(entrant -> entrant.playerName == null ? "Unknown" : entrant.playerName)
                .findFirst().orElse("TBD");
    }

    private void drawLines(GuiGraphics context, List<String> lines, int x, int y, int width, int scroll, int color) {
        if (lines == null) {
            return;
        }
        int end = Math.min(lines.size(), scroll + visibleDetailLines());
        for (int i = scroll; i < end; i++) {
            String line = lines.get(i);
            context.drawString(font, font.plainSubstrByWidth(line, width), x, y + (i - scroll) * 12, color);
        }
    }

    private void drawWrapped(GuiGraphics context, String value, int x, int y, int width, int color, int lineHeight, int maxLines) {
        List<FormattedCharSequence> wrapped = font.split(Component.literal(value), width);
        for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
            context.drawString(font, wrapped.get(i), x, y + i * lineHeight, color);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int direction = verticalAmount < 0 ? 1 : -1;
        boolean insideListViewport = mouseX >= leftX() + 4 && mouseX < rightX() - 4
                && mouseY >= 76 && mouseY < height - 48;
        if (insideListViewport && tournaments().size() > visibleTournamentRows()) {
            int next = clamp(tournamentScroll + direction, 0,
                    Math.max(0, tournaments().size() - visibleTournamentRows()));
            if (next != tournamentScroll) {
                tournamentScroll = next;
                rebuildWidgets();
            }
            return true;
        }

        Tournament currentSelection = selected();
        boolean insideDetailViewport = mouseX >= rightX() + 4 && mouseX < rightX() + rightWidth() - 4
                && mouseY >= detailTop() && mouseY < detailBottom();
        if (insideDetailViewport && currentSelection != null) {
            if (isRegistrationView(currentSelection)) {
                int split = rightX() + 9 + Math.min(220, Math.max(100, (rightWidth() - 26) / 2));
                if (mouseX < split && maxTeamScroll() > 0) {
                    int next = clamp(teamScroll + direction, 0, maxTeamScroll());
                    if (next != teamScroll) teamScroll = next;
                    return true;
                }
                if (mouseX >= split && maxRuleScroll() > 0) {
                    int next = clamp(rulesScroll + direction, 0, maxRuleScroll());
                    if (next != rulesScroll) rulesScroll = next;
                    return true;
                }
            } else if (maxDetailScroll() > 0) {
                int next = clamp(detailScroll + direction, 0, maxDetailScroll());
                if (next != detailScroll) detailScroll = next;
                return true;
            }
        }

        String[] tabs = {"ACTIVE", "BRACKETS", "PAST"};
        int current = java.util.Arrays.asList(tabs).indexOf(safe(view.tab));
        if (current < 0) current = 0;
        String next = tabs[Math.floorMod(current + direction, tabs.length)];
        send("tab", next, "");
        return true;
    }

    private void send(String action, String tournamentId, String argument) {
        ClientServices.NETWORK.send(new TournamentActionPayload(action, tournamentId, argument));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class TournamentRowButton extends AbstractWidget implements Tipped {
        private static final ResourceLocation NORMAL = Theme.id("button");
        private static final ResourceLocation HOVER = Theme.id("button_hover");
        private static final ResourceLocation DISABLED = Theme.id("button_disabled");
        private static final ResourceLocation ACCENT = Theme.id("button_accent");
        private static final ResourceLocation ACCENT_HOVER = Theme.id("button_accent_hover");

        private final Tournament tournament;
        private final boolean selected;
        private final Runnable action;

        private TournamentRowButton(int x, int y, int width, int height, Tournament tournament,
                                    boolean selected, Runnable action) {
            super(x, y, width, height, Component.literal(tournament.name == null ? tournament.id : tournament.name));
            this.tournament = tournament;
            this.selected = selected;
            this.action = action;
        }

        @Override
        public String tip() {
            String name = tournament.name == null ? tournament.id : tournament.name;
            int entrants = size(tournament.entrants);
            return name + " · " + display(tournament.status) + " · " + entrants + " entrants";
        }

        @Override
        protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
            ResourceLocation sprite = !active ? DISABLED
                    : selected ? (isHovered() ? ACCENT_HOVER : ACCENT)
                    : isHovered() ? HOVER : NORMAL;
            context.blitSprite(sprite, getX(), getY(), getWidth(), getHeight());
            String name = tournament.name == null || tournament.name.isBlank() ? tournament.id : tournament.name;
            String shown = Minecraft.getInstance().font.plainSubstrByWidth(name, getWidth() - 10);
            context.drawString(Minecraft.getInstance().font, shown,
                    getX() + 5, getY() + 5, active ? Theme.TEXT : Theme.TEXT_DISABLED);
            String subtitle = display(tournament.status) + "  ·  " + size(tournament.entrants) + " entrants";
            context.drawString(Minecraft.getInstance().font, subtitle,
                    getX() + 5, getY() + 18, active ? Theme.MUTED : Theme.TEXT_DISABLED);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            action.run();
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            antan.cobblemon_battle_overhaul.screen.ui.UiSounds.playButtonClick(soundManager);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput builder) {
            builder.add(NarratedElementType.TITLE, getMessage());
        }
    }
}
