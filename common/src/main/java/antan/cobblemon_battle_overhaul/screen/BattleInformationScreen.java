package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.information.BattleInformationView;
import antan.cobblemon_battle_overhaul.network.BattleInformationRequestPayload;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.client.PokemonIcons;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import java.util.List;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class BattleInformationScreen extends ThemedScreen {
    private static final String[] TABS = {"ELO", "TOURNAMENTS", "LEADERBOARDS", "REPLAYS"};
    private static final String[] TAB_LABELS = {"Elo Ratings", "Tournament History", "Leaderboards", "Battle Replays"};
    private String[] pools() {
        List<String> available = view == null || view.eloPools == null ? List.of() : view.eloPools;
        List<String> values = new java.util.ArrayList<>();
        values.add("GLOBAL");
        for (String pool : available) {
            if (pool != null && !pool.isBlank() && !values.contains(pool)) values.add(pool);
        }
        return values.toArray(String[]::new);
    }

    private String poolLabel(String pool) {
        return "GLOBAL".equals(pool) ? "Global" : antan.cobblemon_battle_overhaul.battle.EloManager.poolLabel(pool);
    }

    private BattleInformationView view;
    private int ratingsScroll;
    private boolean autoPlay;
    private boolean playbackRequestPending;
    private long playbackRequestAt;
    private long nextPlaybackAt;

    public BattleInformationScreen(BattleInformationView view) {
        super(Component.literal("Battle Information Viewer"));
        this.view = view;
    }

    public void updateView(BattleInformationView updated) {
        if (updated == null) return;
        view = updated;
        playbackRequestPending = false;
        if (!"REPLAY".equals(view.tab) || view.replay == null) {
            autoPlay = false;
        } else if (autoPlay) {
            nextPlaybackAt = System.currentTimeMillis() + 850L;
        }
        rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        if (!autoPlay) return;
        if (!"REPLAY".equals(view.tab) || view.replay == null) {
            autoPlay = false;
            playbackRequestPending = false;
            rebuildWidgets();
            return;
        }

        long now = System.currentTimeMillis();
        if (playbackRequestPending) {

            if (now - playbackRequestAt < 4000L) return;
            playbackRequestPending = false;
        }
        if (now < nextPlaybackAt) return;

        int lastPage = Math.max(0, view.totalPages - 1);
        if (view.page >= lastPage) {
            autoPlay = false;
            rebuildWidgets();
            return;
        }
        playbackRequestPending = true;
        playbackRequestAt = now;
        request("REPLAY", safe(view.replayId), view.page + 1);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private int contentWidth() {
        return Math.min(500, Math.max(220, width - 16));
    }

    private int left() {
        return Math.max(8, (width - contentWidth()) / 2);
    }

    private void request(String tab, String pool, int page) {
        if (!"REPLAY".equals(tab)) {
            autoPlay = false;
            playbackRequestPending = false;
        }
        ClientServices.NETWORK.send(new BattleInformationRequestPayload(tab, pool, Math.max(0, page)));
    }

    @Override
    protected void drawPanels(GuiGraphics context) {
        Theme.panel(context, left(), 52, contentWidth(), Math.max(100, height - 92));
    }

    @Override
    protected void init() {
        int gap = 4;
        int tabWidth = Math.min(117, (width - 16 - gap * (TABS.length - 1)) / TABS.length);
        int tabX = width / 2 - (tabWidth * TABS.length + gap * (TABS.length - 1)) / 2;
        for (int i = 0; i < TABS.length; i++) {
            String tab = TABS[i];
            addRenderableWidget(new UiButton(tabX + i * (tabWidth + gap), 27, tabWidth, 19, TAB_LABELS[i],
                    () -> request(tab, "GLOBAL", 0))
                    .accent(tab.equals(view.tab) || ("REPLAY".equals(view.tab) && "REPLAYS".equals(tab)))
                    .tip(switch (tab) {
                        case "TOURNAMENTS" -> "View your completed tournament placements and records";
                        case "LEADERBOARDS" -> "Browse the highest ratings in every Elo pool";
                        case "REPLAYS" -> "Watch completed battles turn by turn";
                        default -> "View your Global Elo and individual format ratings";
                    }));
        }

        if ("LEADERBOARDS".equals(view.tab)) {
            String[] availablePools = pools();
            int current = Math.max(0, java.util.Arrays.asList(availablePools).indexOf(safe(view.leaderboard)));
            int selectorWidth = Math.min(250, contentWidth() - 32);
            int selectorX = width / 2 - selectorWidth / 2;
            int arrowWidth = 24;
            String selected = availablePools.length == 0 ? "GLOBAL" : availablePools[current];
            addRenderableWidget(new UiButton(selectorX, 55, arrowWidth, 18, "<", () -> {
                int next = Math.floorMod(current - 1, availablePools.length);
                request("LEADERBOARDS", availablePools[next], 0);
            }).enabled(availablePools.length > 1));
            addRenderableWidget(new UiButton(selectorX + arrowWidth + 4, 55,
                    selectorWidth - (arrowWidth * 2) - 8, 18, poolLabel(selected),
                    () -> request("LEADERBOARDS", availablePools[Math.floorMod(current + 1, availablePools.length)], 0))
                    .accent(true).tip("Click or scroll to change Elo pool"));
            addRenderableWidget(new UiButton(selectorX + selectorWidth - arrowWidth, 55, arrowWidth, 18, ">", () -> {
                int next = Math.floorMod(current + 1, availablePools.length);
                request("LEADERBOARDS", availablePools[next], 0);
            }).enabled(availablePools.length > 1));
        }

        if ("REPLAYS".equals(view.tab) && view.replays != null) {
            int rowY = 107;
            for (BattleInformationView.ReplayEntry replay : view.replays) {
                String id = safe(replay.id);
                addRenderableWidget(new UiButton(left() + contentWidth() - 91, rowY, 66, 18, "Watch",
                        () -> request("REPLAY", id, 0)).accent(true).tip("Open this battle replay"));
                rowY += 39;
            }
        }

        int page = Math.max(0, view.page);
        int pages = Math.max(1, view.totalPages);
        int footerY = height - 28;
        int center = width / 2;
        if ("TOURNAMENTS".equals(view.tab) || "LEADERBOARDS".equals(view.tab) || "REPLAYS".equals(view.tab)) {
            addRenderableWidget(new UiButton(center - 154, footerY, 72, 19, "Previous",
                    () -> request(safe(view.tab), safe(view.leaderboard), Math.max(0, page - 1)))
                    .enabled(page > 0));
            addRenderableWidget(new UiButton(center - 78, footerY, 72, 19, "Next",
                    () -> request(safe(view.tab), safe(view.leaderboard), Math.min(pages - 1, page + 1)))
                    .enabled(page + 1 < pages));
        }
        if ("REPLAY".equals(view.tab) && view.replay != null) {
            int controlGap = 4;
            int controlWidth = Math.min(66, Math.max(40, (width - 16 - controlGap * 4) / 5));
            int controlX = center - (controlWidth * 5 + controlGap * 4) / 2;
            addRenderableWidget(new UiButton(controlX, footerY, controlWidth, 19, "Back", () -> {
                autoPlay = false;
                request("REPLAYS", "GLOBAL", 0);
            }));
            addRenderableWidget(new UiButton(controlX + controlWidth + controlGap, footerY, controlWidth, 19,
                    replayTurnButton("previous"), () -> navigateReplay(Math.max(0, page - 1))).enabled(page > 0));
            addRenderableWidget(new UiButton(controlX + (controlWidth + controlGap) * 2, footerY, controlWidth, 19,
                    autoPlay ? "Pause" : "Play", this::togglePlayback).accent(autoPlay)
                    .tip("Play the replay automatically, one turn at a time"));
            addRenderableWidget(new UiButton(controlX + (controlWidth + controlGap) * 3, footerY, controlWidth, 19,
                    replayTurnButton("next"), () -> navigateReplay(Math.min(pages - 1, page + 1)))
                    .enabled(page + 1 < pages));
            addRenderableWidget(new UiButton(controlX + (controlWidth + controlGap) * 4, footerY, controlWidth, 19,
                    "Close", () -> {
                autoPlay = false;
                onClose();
            }));
        } else {
            addRenderableWidget(new UiButton(center + 2, footerY, 76, 19, "Refresh",
                    () -> request(safe(view.tab), safe(view.leaderboard), page)));
            addRenderableWidget(new UiButton(center + 84, footerY, 76, 19, "Close", this::onClose));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        int direction = verticalAmount < 0 ? 1 : -1;
        boolean insideContent = mouseX >= left() + 8 && mouseX <= left() + contentWidth() - 8;

        if ("ELO".equals(view.tab) && insideContent && mouseY >= 137 && mouseY < height - 38) {
            int rowCount = view.formats == null ? 0 : view.formats.size();
            int visibleRows = Math.max(1, (height - 188) / 17);
            ratingsScroll = Math.max(0, Math.min(Math.max(0, rowCount - visibleRows), ratingsScroll + direction));
            return true;
        }

        if ("LEADERBOARDS".equals(view.tab) && insideContent && mouseY >= 50 && mouseY <= 78) {
            String[] pools = pools();
            int current = java.util.Arrays.asList(pools).indexOf(safe(view.leaderboard));
            if (current < 0) current = 0;
            String next = pools[Math.floorMod(current + direction, pools.length)];
            request("LEADERBOARDS", next, 0);
            return true;
        }

        if (insideContent && mouseY >= 80 && mouseY < height - 38
                && ("TOURNAMENTS".equals(view.tab) || "LEADERBOARDS".equals(view.tab)
                || "REPLAYS".equals(view.tab) || "REPLAY".equals(view.tab))) {
            if (Math.max(1, view.totalPages) > 1) {
                int nextPage = Math.max(0, Math.min(view.totalPages - 1, Math.max(0, view.page) + direction));
                if (nextPage != view.page) {
                    if ("REPLAY".equals(view.tab)) {
                        navigateReplay(nextPage);
                    } else {
                        request(safe(view.tab), safe(view.leaderboard), nextPage);
                    }
                }
            }
            return true;
        }

        int current = java.util.Arrays.asList(TABS).indexOf(safe(view.tab));
        if (current < 0) current = 0;
        String next = TABS[Math.floorMod(current + direction, TABS.length)];
        request(next, safe(view.leaderboard), 0);
        return true;
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        switch (safe(view.tab)) {
            case "TOURNAMENTS" -> renderTournamentHistory(context);
            case "LEADERBOARDS" -> renderLeaderboard(context);
            case "REPLAYS" -> renderReplays(context);
            case "REPLAY" -> renderReplay(context);
            default -> renderRatings(context);
        }
        renderTooltips(context, mouseX, mouseY);
    }

    private void renderRatings(GuiGraphics context) {
        int x = left() + 18;
        int right = left() + contentWidth() - 18;
        context.drawString(font, "YOUR RATINGS", x, 69, Theme.ACCENT);
        Theme.panel(context, x, 84, contentWidth() - 36, 36);
        context.drawString(font, "GLOBAL ELO", x + 12, 96, Theme.MUTED);
        context.drawString(font, Integer.toString(view.globalRating), right - 48, 94,
                Theme.ACCENT);
        context.drawString(font, "FORMAT RATINGS  ·  MINIMUM 1000", x, 126, Theme.ACCENT);
        List<BattleInformationView.FormatRating> formats = view.formats == null ? List.of() : view.formats;
        int y = 143;
        int visibleRows = Math.max(1, (height - 188) / 17);
        ratingsScroll = Math.max(0, Math.min(Math.max(0, formats.size() - visibleRows), ratingsScroll));
        context.enableScissor(x, 140, right, height - 40);
        for (int i = ratingsScroll; i < Math.min(formats.size(), ratingsScroll + visibleRows); i++) {
            BattleInformationView.FormatRating rating = formats.get(i);
            Theme.panel(context, x, y - 3, contentWidth() - 36, 17);
            context.drawString(font, font.plainSubstrByWidth(safe(rating.format), contentWidth() - 76),
                    x + 10, y + 2, Theme.TEXT);
            String value = Integer.toString(rating.rating);
            context.drawString(font, value, right - font.width(value) - 10,
                    y + 2, Theme.TEXT);
            y += 17;
        }
        context.disableScissor();
    }

    private void renderTournamentHistory(GuiGraphics context) {
        int x = left() + 16;
        int right = left() + contentWidth() - 16;
        context.drawString(font, "YOUR COMPLETED TOURNAMENTS", x, 67, Theme.ACCENT);
        int innerWidth = contentWidth() - 32;
        float scale = contentWidth() / 500.0f;
        int placementX = x + Math.round(215 * scale);
        int recordX = x + Math.round(300 * scale);
        int pointsX = right - 25;
        context.drawString(font, "Tournament", x, 92, Theme.MUTED);
        context.drawString(font, "Placement", placementX, 92, Theme.MUTED);
        context.drawString(font, "Record", recordX, 92, Theme.MUTED);
        context.drawString(font, "Pts", pointsX, 92, Theme.MUTED);
        List<BattleInformationView.TournamentResult> rows = view.tournaments == null ? List.of() : view.tournaments;
        if (rows.isEmpty()) {
            context.drawCenteredString(font, Component.literal("No completed tournament results yet"),
                    width / 2, 142, Theme.MUTED);
            return;
        }
        int y = 111;
        for (BattleInformationView.TournamentResult row : rows) {
            String displayName = safe(row.name) + " · " + safe(row.format);
            int nameWidth = Math.max(48, placementX - x - 8);
            int placementWidth = Math.max(32, recordX - placementX - 8);
            int recordWidth = Math.max(20, pointsX - recordX - 7);
            String name = font.plainSubstrByWidth(displayName, nameWidth);
            String placement = row.placement > 0 ? "#" + row.placement : safe(row.result);
            String record = row.wins + "-" + row.draws + "-" + row.losses;
            context.drawString(font, name, x, y, Theme.TEXT);
            context.drawString(font, font.plainSubstrByWidth(placement, placementWidth), placementX, y,
                    row.placement == 1 ? 0xFFFFD75E : Theme.TEXT);
            context.drawString(font, font.plainSubstrByWidth(record, recordWidth), recordX, y, Theme.MUTED);
            context.drawString(font, Integer.toString(row.points), pointsX, y, Theme.TEXT);
            y += 19;
        }
        context.drawString(font, "Page " + (view.page + 1) + " / " + Math.max(1, view.totalPages),
                x, height - 43, Theme.MUTED);
    }

    private void renderReplays(GuiGraphics context) {
        int x = left() + 18;
        int right = left() + contentWidth() - 18;
        context.drawString(font, "RECENT BATTLES", x, 70, Theme.ACCENT);
        if (!safe(view.message).isBlank()) {
            context.drawCenteredString(font, Component.literal(view.message), width / 2, 94, Theme.MUTED);
        }
        List<BattleInformationView.ReplayEntry> rows = view.replays == null ? List.of() : view.replays;
        if (rows.isEmpty()) {
            context.drawCenteredString(font,
                    Component.literal("No completed battles have been recorded yet"), width / 2, 136, Theme.MUTED);
            return;
        }
        int watchButtonX = left() + contentWidth() - 91;
        int turnsX = watchButtonX - 40;
        int matchupWidth = Math.max(52, turnsX - x - 12);
        context.drawString(font, "MATCH", x, 91, Theme.MUTED);
        context.drawString(font, "TURNS", turnsX, 91, Theme.MUTED);
        context.drawString(font, "WATCH",
                watchButtonX + (66 - font.width("WATCH")) / 2, 91, Theme.MUTED);
        int y = 112;
        for (BattleInformationView.ReplayEntry row : rows) {
            Theme.panel(context, x - 5, y - 5, contentWidth() - 36, 34);
            String matchup = safe(row.firstPlayer) + "  vs  " + safe(row.secondPlayer);
            context.drawString(font, font.plainSubstrByWidth(matchup, matchupWidth), x + 2, y,
                    Theme.TEXT);
            String format = safe(row.format) + "  ·  " + (safe(row.winner).isBlank() ? "Finished" : "Winner: " + safe(row.winner));
            context.drawString(font, font.plainSubstrByWidth(format, matchupWidth), x + 2, y + 11,
                    Theme.MUTED);
            String turns = Integer.toString(Math.max(0, row.turns));
            context.drawString(font, turns,
                    turnsX + Math.max(0, (28 - font.width(turns)) / 2), y + 3, Theme.TEXT);
            y += 39;
        }
        context.drawString(font, "Page " + (view.page + 1) + " / " + Math.max(1, view.totalPages),
                x, height - 43, Theme.MUTED);
    }

    private void renderReplay(GuiGraphics context) {
        BattleInformationView.ReplayDetail replay = view.replay;
        if (replay == null) {
            context.drawCenteredString(font, Component.literal("Replay data unavailable"),
                    width / 2, 130, Theme.MUTED);
            return;
        }
        int x = left() + 16;
        int panelWidth = contentWidth() - 32;
        String title = safe(replay.firstPlayer) + "  vs  " + safe(replay.secondPlayer);
        context.drawCenteredString(font, Component.literal(font.plainSubstrByWidth(title, panelWidth - 12)),
                width / 2, 66, Theme.TEXT);
        String winnerLabel = safe(replay.winner).isBlank() || "Draw".equalsIgnoreCase(replay.winner)
                ? "Draw" : "Winner: " + safe(replay.winner);
        String meta = safe(replay.format) + "  ·  " + replay.turns + " turns  ·  "
                + Math.max(0, replay.durationSeconds) + "s  ·  " + replayDate(replay.playedAt)
                + "  ·  " + winnerLabel;
        context.drawCenteredString(font, Component.literal(font.plainSubstrByWidth(meta, panelWidth - 12)),
                width / 2, 79, Theme.ACCENT);

        int half = (panelWidth - 8) / 2;
        Theme.panel(context, x, 96, half, 66);
        Theme.panel(context, x + half + 8, 96, half, 66);
        context.drawString(font, safe(replay.firstPlayer) + "'s team", x + 8, 101, Theme.ACCENT);
        context.drawString(font, safe(replay.secondPlayer) + "'s team", x + half + 16, 101,
                Theme.ACCENT);
        renderTeamGrid(context, replay.firstTeam, x + 8, 113, half - 16);
        renderTeamGrid(context, replay.secondTeam, x + half + 16, 113, half - 16);

        int logY = 169;
        int logHeight = Math.max(70, height - logY - 47);
        Theme.panel(context, x, logY, panelWidth, logHeight);
        context.drawString(font, "BATTLE LOG", x + 9, logY + 7, Theme.ACCENT);
        String position = replay.turnIndexed ? "Turn " + replay.turnNumber + " / " + Math.max(1, replay.turns)
                : "Log page " + (view.page + 1) + " / " + Math.max(1, view.totalPages);
        context.drawString(font, position, x + panelWidth - 116, logY + 7, Theme.MUTED);
        List<String> events = replay.log == null ? List.of() : replay.log;
        int y = logY + 23;
        int lineHeight = 10;
        int maxRows = Math.max(1, (logHeight - 27) / lineHeight);
        for (int i = 0; i < Math.min(events.size(), maxRows); i++) {
            String line = formatReplayEvent(events.get(i));
            int color = line.startsWith("Turn ") ? Theme.ACCENT : Theme.TEXT;
            context.drawString(font, font.plainSubstrByWidth(line, panelWidth - 18),
                    x + 9, y, color);
            y += lineHeight;
        }
        if (events.isEmpty()) {
            context.drawString(font, "No battle events were captured.", x + 9, y, Theme.MUTED);
        }
    }

    private void renderTeamGrid(GuiGraphics context, List<PreviewEntry> team, int x, int y, int maxWidth) {
        if (team == null || team.isEmpty()) {
            context.drawString(font, "Team unavailable", x, y, Theme.MUTED);
            return;
        }
        int cellWidth = Math.max(44, maxWidth / 2 - 3);
        for (int i = 0; i < Math.min(6, team.size()); i++) {
            PreviewEntry entry = team.get(i);
            if (entry == null) continue;
            int column = i / 3;
            int row = i % 3;
            int cellX = x + column * (maxWidth / 2);
            int cellY = y + row * 17;
            PokemonIcons.drawPokemon(context, entry, cellX, cellY, 16, false);
            String label = entry.species + " L" + entry.level;
            context.drawString(font, font.plainSubstrByWidth(label, cellWidth - 19),
                    cellX + 19, cellY + 4, Theme.TEXT);
        }
    }

    private void navigateReplay(int page) {
        autoPlay = false;
        playbackRequestPending = false;
        request("REPLAY", safe(view.replayId), page);
        rebuildWidgets();
    }

    private void togglePlayback() {
        if (autoPlay) {
            autoPlay = false;
            playbackRequestPending = false;
            rebuildWidgets();
            return;
        }
        if (view.replay == null) return;
        autoPlay = true;
        playbackRequestPending = false;
        if (view.page >= Math.max(0, view.totalPages - 1)) {
            playbackRequestPending = true;
            playbackRequestAt = System.currentTimeMillis();
            request("REPLAY", safe(view.replayId), 0);
        } else {
            nextPlaybackAt = System.currentTimeMillis() + 250L;
        }
        rebuildWidgets();
    }

    private String replayTurnButton(String direction) {
        boolean turnIndexed = view.replay != null && view.replay.turnIndexed;
        if ("previous".equals(direction)) return turnIndexed ? "Prev Turn" : "Prev Log";
        return turnIndexed ? "Next Turn" : "Next Log";
    }

    private String formatReplayEvent(String raw) {
        if (raw == null) return "";
        String line = raw.trim();
        if (line.isEmpty() || isReplayNoise(line)) return "";
        if (line.startsWith("|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length > 1) {
                String event = parts[1];
                if ("turn".equals(event) && parts.length > 2) return "Turn " + parts[2];
                if ("move".equals(event) && parts.length > 3)
                    return replayPokemonLabel(parts[2]) + " used " + parts[3] + "!";
                if (("switch".equals(event) || "drag".equals(event)) && parts.length > 3)
                    return replayPokemonLabel(parts[2], parts[3]) + " was sent out!";
                if (("replace".equals(event) || "detailschange".equals(event)
                        || "-formechange".equals(event)) && parts.length > 3)
                    return replayPokemonLabel(parts[2], parts[3]) + " changed form.";
                if ("faint".equals(event) && parts.length > 2) return replayPokemonLabel(parts[2]) + " fainted!";
                if ("win".equals(event) && parts.length > 2) return "Winner: " + replayPlayerLabel(parts[2]);
                if ("player".equals(event) && parts.length > 3) return replayPlayerLabel(parts[2]) + " joined the battle.";
                if ("tie".equals(event)) return "The battle ended in a tie.";
                if ("-damage".equals(event) && parts.length > 3)
                    return replayPokemonLabel(parts[2]) + " took damage · " + parts[3];
                if ("-heal".equals(event) && parts.length > 3)
                    return replayPokemonLabel(parts[2]) + " restored HP · " + parts[3];
                if ("-status".equals(event) && parts.length > 3)
                    return replayPokemonLabel(parts[2]) + " is now " + parts[3];
                if ("-boost".equals(event) && parts.length > 4)
                    return replayPokemonLabel(parts[2]) + "'s " + parts[3] + " rose by " + parts[4];
                if ("-unboost".equals(event) && parts.length > 4)
                    return replayPokemonLabel(parts[2]) + "'s " + parts[3] + " fell by " + parts[4];
                if ("-supereffective".equals(event) && parts.length > 2)
                    return "It's super effective against " + replayPokemonLabel(parts[2]) + "!";
                if ("-resisted".equals(event) && parts.length > 2)
                    return replayPokemonLabel(parts[2]) + " resisted the hit.";
                if ("-immune".equals(event) && parts.length > 2)
                    return replayPokemonLabel(parts[2]) + " is immune!";
                if ("-crit".equals(event) && parts.length > 2)
                    return "A critical hit on " + replayPokemonLabel(parts[2]) + "!";
                if ("-miss".equals(event) && parts.length > 2)
                    return replayPokemonLabel(parts[2]) + " avoided the attack.";
                if (event.startsWith("-"))
                    return replaceReplayIdentifiers(String.join(" · ", java.util.Arrays.copyOfRange(parts, 2, parts.length)));
                return replaceReplayIdentifiers(String.join(" · ", java.util.Arrays.copyOfRange(parts, 1, parts.length)));
            }
        }
        if (line.startsWith(">")) return "Action: " + replaceReplayIdentifiers(line.substring(1).replace('|', ' '));
        return replaceReplayIdentifiers(line.replace('|', ' '));
    }

    private boolean isReplayNoise(String line) {
        String value = line.toLowerCase(java.util.Locale.ROOT);
        return value.startsWith("pp_update") || value.startsWith("t: ") || "upkeep".equals(value)
                || value.startsWith("sideupdate") || value.startsWith("|request|")
                || value.startsWith("|inactive|");
    }

    private String replayPokemonLabel(String raw) {
        return replayPokemonLabel(raw, "");
    }

    private String replayPokemonLabel(String raw, String details) {
        if (raw == null || raw.isBlank()) return "Pokémon";
        String actor = raw.trim();
        String side = "";
        String identifier = actor;
        int colon = actor.indexOf(':');
        if (colon >= 0) {
            side = actor.substring(0, colon).trim().toLowerCase(java.util.Locale.ROOT);
            identifier = actor.substring(colon + 1).trim();
        }
        String species = "";
        if (view != null && view.replay != null && view.replay.pokemonNames != null) {
            species = view.replay.pokemonNames.getOrDefault(identifier.toLowerCase(java.util.Locale.ROOT), "");
        }
        if (species.isBlank()) species = replaySpeciesFromDetails(details);
        if (species.isBlank()) species = isUuid(identifier) ? "Pokémon" : identifier;
        String trainer = replayPlayerForSide(side);
        if (trainer.isBlank() && view != null && view.replay != null && view.replay.pokemonOwners != null) {
            trainer = view.replay.pokemonOwners.getOrDefault(identifier.toLowerCase(java.util.Locale.ROOT), "");
        }
        if (!trainer.isBlank()) return trainer + "'s " + species;
        return species;
    }

    private String replayPlayerForSide(String side) {
        if (view == null || view.replay == null || side == null) return "";
        String value = side.toLowerCase(java.util.Locale.ROOT);
        if (value.startsWith("p1")) return safe(view.replay.firstPlayer);
        if (value.startsWith("p2")) return safe(view.replay.secondPlayer);
        return "";
    }

    private String replayPlayerLabel(String raw) {
        if (raw == null || raw.isBlank() || view == null || view.replay == null) return "Player";
        String value = raw.trim();
        String side = value.toLowerCase(java.util.Locale.ROOT);
        if (side.equals("p1") || side.equals("p1a")) return safe(view.replay.firstPlayer);
        if (side.equals("p2") || side.equals("p2a")) return safe(view.replay.secondPlayer);
        if (view != null && view.replay != null) {
            if (value.equalsIgnoreCase(safe(view.replay.firstPlayerId))) return safe(view.replay.firstPlayer);
            if (value.equalsIgnoreCase(safe(view.replay.secondPlayerId))) return safe(view.replay.secondPlayer);
        }
        return isUuid(value) ? "Player" : replaceReplayIdentifiers(value);
    }

    private String replaySpeciesFromDetails(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String value = raw.trim();
        int comma = value.indexOf(',');
        if (comma >= 0) value = value.substring(0, comma).trim();
        return value;
    }

    private boolean isUuid(String value) {
        return value != null && value.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    private String replaceReplayIdentifiers(String input) {
        if (input == null || input.isBlank() || view == null || view.replay == null) return input == null ? "" : input;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(
                "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String id = matcher.group();
            String replacement = "Pokémon";
            if (id.equalsIgnoreCase(safe(view.replay.firstPlayerId))) replacement = safe(view.replay.firstPlayer);
            else if (id.equalsIgnoreCase(safe(view.replay.secondPlayerId))) replacement = safe(view.replay.secondPlayer);
            else if (view.replay.pokemonNames != null) {
                String key = id.toLowerCase(java.util.Locale.ROOT);
                replacement = view.replay.pokemonNames.getOrDefault(key, "Pokémon");
                if (!"Pokémon".equals(replacement) && view.replay.pokemonOwners != null) {
                    String owner = view.replay.pokemonOwners.getOrDefault(key, "");
                    if (!owner.isBlank()) replacement = owner + "'s " + replacement;
                }
            }
            matcher.appendReplacement(output, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String replayDate(long timestamp) {
        if (timestamp <= 0) return "Unknown date";
        try {
            return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                    .withZone(java.time.ZoneId.systemDefault())
                    .format(java.time.Instant.ofEpochMilli(timestamp));
        } catch (RuntimeException ignored) {
            return "Unknown date";
        }
    }

    private void renderLeaderboard(GuiGraphics context) {
        int x = left() + 18;
        int rowLeft = x - 4;
        int rowWidth = contentWidth() - 36;
        int rowRight = rowLeft + rowWidth;
        int ratingRight = rowRight - 12;
        int ratingColumnWidth = 68;
        int ratingLeft = ratingRight - ratingColumnWidth;
        int nameX = x + 62;
        int nameGap = 10;
        int nameColumnWidth = Math.max(0, ratingLeft - nameX - nameGap);

        String pool = "GLOBAL".equals(view.leaderboard) ? "GLOBAL" : poolLabel(view.leaderboard);
        context.drawString(font, font.plainSubstrByWidth(pool + " LEADERBOARD", contentWidth() - 36),
                x, 82, Theme.ACCENT);
        context.drawString(font, "RANK", x + 2, 104, Theme.MUTED);
        context.drawString(font, "PLAYER", nameX, 104, Theme.MUTED);
        String eloHeader = "ELO";
        context.drawString(font, eloHeader,
                ratingRight - font.width(eloHeader), 104, Theme.MUTED);

        List<BattleInformationView.LeaderboardEntry> rows = view.leaders == null ? List.of() : view.leaders;
        if (rows.isEmpty()) {
            context.drawCenteredString(font, Component.literal("No ratings recorded in this pool yet"),
                    width / 2, 151, Theme.MUTED);
            return;
        }

        int y = 124;
        for (BattleInformationView.LeaderboardEntry row : rows) {
            if (row.self) {
                Theme.panel(context, rowLeft, y - 4, rowWidth, 19);
            }

            String rank = "#" + row.rank;
            String suffix = row.self ? " (you)" : "";
            int suffixWidth = font.width(suffix);
            if (suffixWidth > nameColumnWidth) {
                suffix = "";
                suffixWidth = 0;
            }
            String playerName = font.plainSubstrByWidth(safe(row.player),
                    Math.max(0, nameColumnWidth - suffixWidth));
            String name = playerName + suffix;
            int color = row.self ? Theme.ACCENT : Theme.TEXT;

            context.drawString(font, rank, x + 2, y, Theme.MUTED);
            context.drawString(font, name, nameX, y, color);

            String rating = font.plainSubstrByWidth(Integer.toString(row.rating), ratingColumnWidth);
            int ratingX = ratingRight - font.width(rating);
            context.drawString(font, rating, ratingX, y, color);
            y += 20;
        }
        context.drawString(font, "Page " + (view.page + 1) + " / " + Math.max(1, view.totalPages),
                x, height - 43, Theme.MUTED);
    }
}
