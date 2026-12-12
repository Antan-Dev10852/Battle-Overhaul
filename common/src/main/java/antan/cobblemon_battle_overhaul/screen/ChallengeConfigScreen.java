package antan.cobblemon_battle_overhaul.screen;

import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.client.PokemonIcons;
import antan.cobblemon_battle_overhaul.network.ChallengeResponsePayload;
import antan.cobblemon_battle_overhaul.network.ChallengeSubmitPayload;
import antan.cobblemon_battle_overhaul.network.PresetActionPayload;
import antan.cobblemon_battle_overhaul.network.TournamentCreatePayload;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.PokemonTypes;
import antan.cobblemon_battle_overhaul.rules.RuleSummary;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.screen.ui.Theme;
import antan.cobblemon_battle_overhaul.screen.ui.ThemedScreen;
import antan.cobblemon_battle_overhaul.screen.ui.UiButton;
import antan.cobblemon_battle_overhaul.screen.ui.UiCycle;
import antan.cobblemon_battle_overhaul.screen.ui.UiTextInput;
import antan.cobblemon_battle_overhaul.screen.ui.UiToggle;
import antan.cobblemon_battle_overhaul.tournament.TournamentDraft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import antan.cobblemon_battle_overhaul.client.ClientServices;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class ChallengeConfigScreen extends ThemedScreen {
    public enum Mode {
        CHALLENGE,
        COUNTER,
        PRESET,
        TOURNAMENT
    }

    private static final ResourceLocation CARD = Theme.id("button_accent");
    private static final ResourceLocation CARD_FAINTED = Theme.id("button_disabled");
    private static final List<Integer> LEVEL_CAPS = List.of(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100);
    private static final List<Integer> TIMERS = List.of(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 300, 420, 600, 900, 1200, 1800, 2400, 3600, 5400, 7200, 10800, 14400, 21600, 28800, 43200, 86400);
    private static final List<Integer> ABILITY_LIMITS = List.of(0, 1, 2, 3, 4, 5, 6);
    private static final List<Integer> TOTAL_LEVELS = List.of(0, 100, 150, 200, 250, 300, 350, 400, 450, 500, 550, 600);
    private static final int CLAUSES_PER_PAGE = 8;
    private static final int TEAM_ROW_HEIGHT = 54;
    private static final int TEAM_ROW_STEP = 55;

    private final Mode mode;
    private final UUID peer;
    private final String peerName;
    private ChallengeContext context;
    private BattleSettings settings;
    private String presetName;
    private final boolean editingServerPreset;
    private final List<String> teamNames = new ArrayList<>();
    private final List<String> teamTypes = new ArrayList<>();
    private TournamentDraft tournamentDraft;
    private String selectedPreset = "";
    private int presetScroll;
    private int clausePage;
    private int basicScroll;
    private int tab;

    public ChallengeConfigScreen(Mode mode, UUID peer, String peerName, String presetName, ChallengeContext context) {
        this(mode, peer, peerName, presetName, context, false);
    }

    public ChallengeConfigScreen(Mode mode, UUID peer, String peerName, String presetName, ChallengeContext context,
                                 boolean editingServerPreset) {
        super(Component.literal(titleFor(mode, peerName)));
        this.mode = mode;
        this.peer = peer;
        this.peerName = peerName == null ? "" : peerName;
        this.presetName = presetName == null ? "" : presetName;
        this.editingServerPreset = editingServerPreset;
        this.context = context;
        this.settings = context.settings.copy();
        this.tab = mode == Mode.PRESET ? 1 : 0;
        for (PreviewEntry entry : context.team) {
            teamNames.add(capitalize(entry.species));
            teamTypes.add(String.join("/", entry.types.stream().map(ChallengeConfigScreen::capitalize).toList()));
        }
    }

    public ChallengeConfigScreen(Mode mode, TournamentDraft draft, ChallengeContext context) {
        super(Component.literal("Tournament Battle Rules"));
        this.mode = mode;
        this.peer = null;
        this.peerName = "";
        this.presetName = "";
        this.editingServerPreset = false;
        this.context = context;
        this.settings = context.settings.copy();
        this.tournamentDraft = draft;
        this.tab = 1;
    }

    private static String titleFor(Mode mode, String peerName) {
        return switch (mode) {
            case CHALLENGE -> "Challenge " + peerName;
            case COUNTER -> "Counteroffer to " + peerName;
            case PRESET -> "Battle Preset Editor";
            case TOURNAMENT -> "Tournament Battle Rules";
        };
    }

    public void updateContext(ChallengeContext updated) {
        context.presets = updated.presets;
        context.personalNames = updated.personalNames;
        context.randomBattles = updated.randomBattles;
        context.randomBattleSettings = updated.randomBattleSettings;
        rebuildWidgets();
    }

    private int colX(int slot) {
        return slot % 2 == 0 ? width / 2 - 155 : width / 2 + 5;
    }

    private int rowY(int slot) {
        return 56 + (slot / 2) * 24;
    }

    private int presetTop() {
        return 70;
    }

    private int presetListTop() {
        return 70 + (context.randomBattles ? 22 : 0);
    }

    private int presetRows() {
        return Math.max(1, (height - 84 - presetListTop()) / 22);
    }

    private static String capitalize(String value) {
        return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    @Override
    protected void drawPanels(GuiGraphics drawContext) {
        int cx = width / 2;
        Theme.panel(drawContext, cx - 165, 50, 330, height - 112);
        Theme.panel(drawContext, cx - 165, height - 58, 330, 56);
        if (tab == 1) {
            int rows = basicRowCount();
            int visibleRows = basicVisibleRows();
            if (rows > visibleRows) {
                int trackX = cx + 158;
                int trackY = 56;
                int trackHeight = Math.max(20, visibleRows * 24 - 4);
                int thumbHeight = Math.max(12, trackHeight * visibleRows / rows);
                int thumbTravel = trackHeight - thumbHeight;
                int thumbY = trackY + thumbTravel * basicScroll / (rows - visibleRows);
                drawContext.fill(trackX, trackY, trackX + 2, trackY + trackHeight, 0x66454B63);
                drawContext.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, Theme.ACCENT);
            }
        }
        if (tab != 0) {
            return;
        }
        int left = cx - 160;
        drawContext.drawString(font, mode == Mode.TOURNAMENT ? "Tournament Rules" : "Your Team", left + 2, 56, Theme.ACCENT);
        drawContext.drawString(font, "Rulesets", cx + 8, 56, Theme.ACCENT);
        if (mode == Mode.TOURNAMENT) {
            int infoY = 78;
            for (var line : font.split(Component.literal("Choose a preset as a starting point, then edit every supported tournament battle rule on the Basic, Limits and Clauses tabs."), 150)) {
                drawContext.drawString(font, line, left + 2, infoY, Theme.MUTED);
                infoY += 11;
            }
        } else if (settings.randomTeams) {
            drawContext.drawString(font, "Random battle teams", left + 2, 78, Theme.ACCENT);
            int y = 96;
            for (var line : font.split(Component.literal("Both players receive teams generated by this mod. Your actual party is not used or changed."), 150)) {
                drawContext.drawString(font, line, left + 2, y, Theme.MUTED);
                y += 11;
            }
        } else if (context.team.isEmpty()) {
            drawContext.drawString(font, "No Pokemon found", left + 2, 74, Theme.MUTED);
        }
        for (int i = 0; mode != Mode.TOURNAMENT && !settings.randomTeams && i < context.team.size() && i < 6; i++) {
            PreviewEntry entry = context.team.get(i);
            int y = presetTop() + i * TEAM_ROW_STEP;
            drawContext.blitSprite(entry.fainted ? CARD_FAINTED : CARD, left, y, 154, TEAM_ROW_HEIGHT);
            PokemonIcons.drawPokemon(drawContext, entry, left + 1, y + 1, 52, false);
            int color = entry.fainted ? Theme.TEXT_DISABLED : Theme.TEXT;
            drawContext.drawString(font,
                    font.plainSubstrByWidth(teamNames.get(i), 76), left + 54, y + 13, color);
            String shown = font.plainSubstrByWidth(teamTypes.get(i), 76);
            drawContext.drawString(font, shown, left + 54, y + 29,
                    entry.fainted ? Theme.TEXT_DISABLED : Theme.MUTED);
            if (!entry.ability.isEmpty()) {
                String ability = font.plainSubstrByWidth("Ability: " + capitalize(entry.ability), 76);
                drawContext.drawString(font, ability, left + 54, y + 41,
                        entry.fainted ? Theme.TEXT_DISABLED : Theme.ACCENT);
            }
            PokemonIcons.drawItem(drawContext, entry, left + 134, y + 19);
        }
        String selected = selectedPreset.isEmpty() ? "Pick a ruleset or customize on the next tabs" : "Selected: " + selectedPreset;
        if (mode != Mode.TOURNAMENT) {
            drawContext.drawString(font, font.plainSubstrByWidth(selected, 316), left + 2, height - 80, Theme.MUTED);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int direction = verticalAmount < 0 ? 1 : -1;
        int center = width / 2;
        boolean insideMainPanel = mouseX >= center - 165 && mouseX <= center + 165
                && mouseY >= 50 && mouseY < height - 62;

        if (tab == 1 && insideMainPanel) {
            int maxScroll = Math.max(0, basicRowCount() - basicVisibleRows());
            if (maxScroll > 0) {
                int next = Math.max(0, Math.min(maxScroll, basicScroll + direction));
                if (next != basicScroll) {
                    basicScroll = next;
                    rebuildWidgets();
                }
                return true;
            }
        }

        if (tab == 0 && mouseX >= center + 4 && mouseX <= center + 164
                && mouseY >= presetListTop() && mouseY < height - 62) {
            int max = Math.max(0, context.presets.size() - presetRows());
            if (max > 0) {
                int next = Math.max(0, Math.min(max, presetScroll + direction));
                if (next != presetScroll) {
                    presetScroll = next;
                    rebuildWidgets();
                }
                return true;
            }
        }

        if (tab == 3 && insideMainPanel) {
            int pages = Math.max(1, (clauseEntries().size() + CLAUSES_PER_PAGE - 1) / CLAUSES_PER_PAGE);
            if (pages > 1) {
                int next = Math.max(0, Math.min(pages - 1, clausePage + direction));
                if (next != clausePage) {
                    clausePage = next;
                    rebuildWidgets();
                }
                return true;
            }
        }

        tab = Math.floorMod(tab + direction, 4);
        rebuildWidgets();
        return true;
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderTooltips(context, mouseX, mouseY);
    }

    @Override
    protected void init() {
        List<String> tabs = List.of("Rules", "Basic", "Limits", "Clauses");
        for (int i = 0; i < tabs.size(); i++) {
            final int index = i;
            addRenderableWidget(new UiButton(width / 2 - 165 + i * 66, 26, 64, 18, tabs.get(i), () -> {
                tab = index;
                rebuildWidgets();
            }).accent(tab == i));
        }
        switch (tab) {
            case 0 -> presets();
            case 1 -> basic();
            case 2 -> restrictions();
            case 3 -> clauses();
            default -> presets();
        }
        bottom();
    }

    private void presets() {
        int cx = width / 2;
        List<String> names = new ArrayList<>(context.presets.keySet());
        if (context.randomBattles) {
            addRenderableWidget(new UiButton(cx + 8, 70, 130, 20, "Random Battles", () -> {
                settings = randomBattleSettings();
                selectedPreset = "Random Battles";
                rebuildWidgets();
            }).accent(settings.randomTeams).tip("Use teams generated by this mod for both players through a direct challenge."));
        }
        int listTop = presetListTop();
        int rows = presetRows();
        presetScroll = Math.max(0, Math.min(presetScroll, Math.max(0, names.size() - rows)));
        for (int i = 0; i < rows && presetScroll + i < names.size(); i++) {
            String name = names.get(presetScroll + i);
            BattleSettings preset = context.presets.get(name);
            boolean personal = context.personalNames.contains(name);
            addRenderableWidget(new UiButton(cx + 8, listTop + i * 22, 130, 20, personal ? name + " (mine)" : name, () -> {
                settings = preset.copy();
                settings.eloPool = antan.cobblemon_battle_overhaul.battle.EloManager.presetPoolKey(name);
                if (mode == Mode.TOURNAMENT && tournamentDraft != null) {
                    settings.format = BattleFormat.valueOf(tournamentDraft.format);
                }
                selectedPreset = name;
                rebuildWidgets();
            }).accent(name.equals(selectedPreset)).tip(String.join(", ", RuleSummary.lines(preset))));
        }
        addRenderableWidget(new UiButton(cx + 142, listTop, 18, 20, "^", () -> {
            presetScroll = Math.max(0, presetScroll - 1);
            rebuildWidgets();
        }).enabled(presetScroll > 0));
        addRenderableWidget(new UiButton(cx + 142, listTop + 22, 18, 20, "v", () -> {
            presetScroll++;
            rebuildWidgets();
        }).enabled(presetScroll + rows < names.size()));
    }

    private BattleSettings randomBattleSettings() {
        BattleSettings randomSettings = context.randomBattleSettings.copy();
        if (!context.formats.isEmpty() && !context.formats.contains(randomSettings.format.name())) {
            randomSettings.format = BattleFormat.valueOf(context.formats.get(0));
        }
        randomSettings.maxPokemonPerTeam = Math.max(1, Math.min(randomSettings.maxPokemonPerTeam, context.maxTeamSize));
        randomSettings.teamSize = Math.max(1, Math.min(randomSettings.teamSize, randomSettings.maxPokemonPerTeam));
        randomSettings.randomTeams = true;
        randomSettings.eloPool = antan.cobblemon_battle_overhaul.battle.EloManager.presetPoolKey("Random Battles");
        randomSettings.teamPreview = false;
        return randomSettings;
    }

    private void basic() {
        List<Entry> entries = basicEntries();
        int rows = (entries.size() + 1) / 2;
        int visibleRows = basicVisibleRows();
        basicScroll = Math.max(0, Math.min(Math.max(0, rows - visibleRows), basicScroll));
        int first = basicScroll * 2;
        int last = Math.min(entries.size(), (basicScroll + visibleRows) * 2);
        for (int index = first; index < last; index++) {
            int localSlot = index - first;
            entries.get(index).add(localSlot);
        }
    }

    private List<Entry> basicEntries() {
        List<Entry> entries = new ArrayList<>();
        List<BattleFormat> formats = new ArrayList<>();
        for (String name : context.formats) {
            formats.add(BattleFormat.valueOf(name));
        }
        if (formats.isEmpty()) {
            formats.add(BattleFormat.NORMAL);
        }
        if (!formats.contains(settings.format)) {
            settings.format = formats.get(0);
        }
        entries.add(slot -> addRenderableWidget(new UiCycle<>(colX(slot), rowY(slot), 150, 20, "Format", formats, settings.format,
                BattleFormat::display, v -> {
                    settings.format = v;
                    if (tournamentDraft != null) {
                        tournamentDraft.format = v.name();
                    }
                }).tip("Battle format").enabled(!context.disabledOptions.contains("format"))));
        entries.add(slot -> intCycle(slot, "Bring", "Pokemon each player brings", "teamSize", settings.teamSize,
                range(1, context.maxTeamSize), String::valueOf, v -> settings.teamSize = v));
        entries.add(slot -> intCycle(slot, "Max Team", "Maximum Pokemon allowed in a team", "maxPokemonPerTeam", settings.maxPokemonPerTeam,
                range(1, context.maxTeamSize), String::valueOf, v -> settings.maxPokemonPerTeam = v));
        entries.add(slot -> intCycle(slot, "Level Cap", "Highest Pokemon level allowed", "levelCap", settings.levelCap,
                LEVEL_CAPS, ChallengeConfigScreen::offOr, v -> settings.levelCap = v));
        if (context.levelNormalization) {
            entries.add(slot -> intCycle(slot, "Normalize", "Scale every Pokemon to this level", "normalizeLevel", settings.normalizeLevel,
                    LEVEL_CAPS, ChallengeConfigScreen::offOr, v -> settings.normalizeLevel = v));
        }
        if (context.setMode) {
            entries.add(slot -> toggle(slot, "Set Mode", "Prevent free switching after a knock out", "setMode", settings.setMode,
                    v -> settings.setMode = v));
        }
        if (context.turnTimer) {
            List<Integer> turnTimers = TIMERS.stream().filter(t -> t == 0 || t >= 5 && t <= context.maxTurnTimerSeconds).toList();
            List<Integer> playerTimers = TIMERS.stream().filter(t -> t == 0 || t >= 5 && t <= context.maxPlayerTimerSeconds).toList();
            List<Integer> battleTimers = TIMERS.stream().filter(t -> t == 0 || t >= 5 && t <= context.maxBattleTimerSeconds).toList();
            entries.add(slot -> intCycle(slot, "Turn Timer", "Time allowed to choose each turn; expiry submits the default legal action", "turnTimerSeconds", settings.turnTimerSeconds,
                    turnTimers, ChallengeConfigScreen::timerFormat, v -> settings.turnTimerSeconds = v));
            entries.add(slot -> intCycle(slot, "Player Time", "Total time each player may spend choosing actions; expiry forfeits the battle", "playerTimerSeconds", settings.playerTimerSeconds,
                    playerTimers, ChallengeConfigScreen::timerFormat, v -> settings.playerTimerSeconds = v));
            entries.add(slot -> intCycle(slot, "Battle Time", "Maximum duration of the entire battle; expiry ends in a draw", "battleTimerSeconds", settings.battleTimerSeconds,
                    battleTimers, ChallengeConfigScreen::timerFormat, v -> settings.battleTimerSeconds = v));
        }

        if (context.teamPreview) {
            entries.add(slot -> toggle(slot, "Team Preview", "Pick and order your team before the battle", "teamPreview", settings.teamPreview,
                    v -> settings.teamPreview = v));
        }
        if (context.opponentInfo) {
            entries.add(slot -> toggle(slot, "Hide Info", "Hide everything except species in team preview", "hideOpponentInfo",
                    settings.hideOpponentInfo, v -> settings.hideOpponentInfo = v));
            entries.add(slot -> toggle(slot, "Show Items", "Show opponent held items in team preview", "showItems", settings.showItems,
                    v -> settings.showItems = v));
            entries.add(slot -> toggle(slot, "Show Abilities", "Show opponent abilities in team preview", "showAbilities",
                    settings.showAbilities, v -> settings.showAbilities = v));
        }
        if (context.spectators) {
            entries.add(slot -> toggle(slot, "Spectators", "Allow spectators", "allowSpectators", settings.allowSpectators,
                    v -> settings.allowSpectators = v));
        }
        return entries;
    }

    private int basicVisibleRows() {

        return Math.max(1, Math.min(5, (height - 138) / 24 + 1));
    }

    private int basicRowCount() {
        return (basicEntries().size() + 1) / 2;
    }

    private void restrictions() {
        toggle(0, "Legendary", "Allow legendary Pokemon", "allowLegendary", settings.allowLegendary, v -> settings.allowLegendary = v);
        toggle(1, "Mythical", "Allow mythical Pokemon", "allowMythical", settings.allowMythical, v -> settings.allowMythical = v);
        toggle(2, "Paradox", "Allow paradox Pokemon", "allowParadox", settings.allowParadox, v -> settings.allowParadox = v);
        toggle(3, "Dup. Species", "Allow duplicate species", "allowDuplicateSpecies", settings.allowDuplicateSpecies,
                v -> settings.allowDuplicateSpecies = v);
        toggle(4, "Dup. Items", "Allow duplicate held items", "allowDuplicateItems", settings.allowDuplicateItems,
                v -> settings.allowDuplicateItems = v);
        toggle(5, "Held Items", "Allow held items", "allowHeldItems", settings.allowHeldItems, v -> settings.allowHeldItems = v);
        textField(6, "Banned species", "Comma separated species names", "bannedSpecies", settings.bannedSpecies,
                v -> settings.bannedSpecies = v);
        textField(7, "Banned types", "Comma separated type names", "bannedTypes", settings.bannedTypes,
                v -> settings.bannedTypes = v);
        textField(8, "Banned abilities", "Comma separated ability names", "bannedAbilities", settings.bannedAbilities,
                v -> settings.bannedAbilities = v);
        textField(9, "Banned moves", "Comma separated move names", "bannedMoves", settings.bannedMoves,
                v -> settings.bannedMoves = v);
        textField(10, "Banned items", "Comma separated held item names", "bannedItems", settings.bannedItems,
                v -> settings.bannedItems = v);
    }

    private interface Entry {
        void add(int slot);
    }

    private List<Entry> clauseEntries() {
        List<Entry> list = new ArrayList<>();
        list.add(slot -> monotype(slot));
        list.add(slot -> toggle(slot, "Species Clause", "No two Pokemon of the same species", "speciesClause",
                settings.speciesClause, v -> settings.speciesClause = v));
        list.add(slot -> toggle(slot, "Item Clause", "No duplicate held items", "itemClause",
                settings.itemClause, v -> settings.itemClause = v));
        list.add(slot -> toggle(slot, "Double Item", "No more than two of the same held item", "doubleItemClause",
                settings.doubleItemClause, v -> settings.doubleItemClause = v));
        list.add(slot -> intCycle(slot, "Ability Clause", "Maximum Pokemon sharing the same ability", "abilityClause",
                settings.abilityClause, ABILITY_LIMITS, v -> v == 0 ? "Off" : "Max " + v, v -> settings.abilityClause = v));
        list.add(slot -> toggle(slot, "OHKO Clause", "Bans one-hit knockout moves", "ohkoClause",
                settings.ohkoClause, v -> settings.ohkoClause = v));
        list.add(slot -> toggle(slot, "Evasion Clause", "Bans evasion moves, abilities and items", "evasionClause",
                settings.evasionClause, v -> settings.evasionClause = v));
        list.add(slot -> toggle(slot, "Evasion Moves", "Bans Double Team and Minimize", "evasionMovesClause",
                settings.evasionMovesClause, v -> settings.evasionMovesClause = v));
        list.add(slot -> toggle(slot, "Evasion Abilities", "Bans Sand Veil and Snow Cloak", "evasionAbilitiesClause",
                settings.evasionAbilitiesClause, v -> settings.evasionAbilitiesClause = v));
        list.add(slot -> toggle(slot, "Evasion Items", "Bans Bright Powder and Lax Incense", "evasionItemsClause",
                settings.evasionItemsClause, v -> settings.evasionItemsClause = v));
        list.add(slot -> toggle(slot, "Accuracy Moves", "Bans moves that lower accuracy", "accuracyMovesClause",
                settings.accuracyMovesClause, v -> settings.accuracyMovesClause = v));
        list.add(slot -> toggle(slot, "Sleep Moves", "Bans every move that induces sleep", "sleepMovesClause",
                settings.sleepMovesClause, v -> settings.sleepMovesClause = v));
        list.add(slot -> toggle(slot, "Gravity Sleep", "Bans Gravity combined with inaccurate sleep moves", "gravitySleepClause",
                settings.gravitySleepClause, v -> settings.gravitySleepClause = v));
        list.add(slot -> toggle(slot, "Moody Clause", "Bans the ability Moody", "moodyClause",
                settings.moodyClause, v -> settings.moodyClause = v));
        list.add(slot -> toggle(slot, "Swagger Clause", "Bans the move Swagger", "swaggerClause",
                settings.swaggerClause, v -> settings.swaggerClause = v));
        list.add(slot -> toggle(slot, "Baton Pass", "Only one Pokemon may know Baton Pass", "batonPassClause",
                settings.batonPassClause, v -> settings.batonPassClause = v));
        list.add(slot -> toggle(slot, "Z-Move Clause", "Bans Z-Crystals", "zMoveClause",
                settings.zMoveClause, v -> settings.zMoveClause = v));
        list.add(slot -> toggle(slot, "Gems Clause", "Bans type Gems", "gemsClause",
                settings.gemsClause, v -> settings.gemsClause = v));
        list.add(slot -> toggle(slot, "Little Cup", "Only basic Pokemon that can evolve, level 5 or lower", "littleCup",
                settings.littleCup, v -> settings.littleCup = v));
        list.add(slot -> toggle(slot, "Not Fully Evolved", "Only Pokemon that can still evolve", "notFullyEvolved",
                settings.notFullyEvolved, v -> settings.notFullyEvolved = v));
        list.add(slot -> toggle(slot, "NFE Clause", "Bans Pokemon that can still evolve", "nfeClause",
                settings.nfeClause, v -> settings.nfeClause = v));
        list.add(slot -> intCycle(slot, "Total Level", "Maximum combined level of the brought team", "maxTotalLevel",
                settings.maxTotalLevel, TOTAL_LEVELS, ChallengeConfigScreen::offOr, v -> settings.maxTotalLevel = v));
        if (context.sleepClause) {
            list.add(slot -> toggle(slot, "Sleep Clause", "Only one opposing Pokemon may be asleep", "sleepClause",
                    settings.sleepClause, v -> settings.sleepClause = v));
        }
        if (context.showdownRules) {
            list.add(slot -> toggle(slot, "Freeze Clause", "Only one opposing Pokemon may be frozen", "freezeClause",
                    settings.freezeClause, v -> settings.freezeClause = v));
            list.add(slot -> toggle(slot, "Inverse Battle", "Type effectiveness is inverted", "inverseBattle",
                    settings.inverseBattle, v -> settings.inverseBattle = v));
            list.add(slot -> toggle(slot, "Terastal Clause", "Terastallization is disabled", "terastalClause",
                    settings.terastalClause, v -> settings.terastalClause = v));
            list.add(slot -> toggle(slot, "Mega Rayquaza", "Rayquaza cannot Mega Evolve", "megaRayquazaClause",
                    settings.megaRayquazaClause, v -> settings.megaRayquazaClause = v));
        }
        if (context.endlessClause) {
            list.add(slot -> toggle(slot, "Endless Battle", "Prevents endless battles", "endlessBattleClause",
                    settings.endlessBattleClause, v -> settings.endlessBattleClause = v));
        }
        return list;
    }

    private void monotype(int slot) {
        List<String> values = new ArrayList<>();
        values.add("");
        values.add("any");
        values.addAll(PokemonTypes.ALL);
        addRenderableWidget(new UiCycle<>(colX(slot), rowY(slot), 150, 20, "Monotype", values, settings.monotype,
                v -> v.isEmpty() ? "Off" : v.equals("any") ? "Same Type" : capitalize(v), v -> settings.monotype = v)
                .tip("Every Pokemon must share a type. Same Type allows any shared type, or pick one specific type.")
                .enabled(!context.disabledOptions.contains("monotype")));
    }

    private void clauses() {
        int cx = width / 2;
        List<Entry> entries = clauseEntries();
        int pages = Math.max(1, (entries.size() + CLAUSES_PER_PAGE - 1) / CLAUSES_PER_PAGE);
        clausePage = Math.max(0, Math.min(clausePage, pages - 1));
        for (int i = 0; i < CLAUSES_PER_PAGE && clausePage * CLAUSES_PER_PAGE + i < entries.size(); i++) {
            entries.get(clausePage * CLAUSES_PER_PAGE + i).add(i);
        }
        int y = rowY(CLAUSES_PER_PAGE);
        addRenderableWidget(new UiButton(cx - 155, y, 40, 20, "<", () -> {
            clausePage--;
            rebuildWidgets();
        }).enabled(clausePage > 0));
        addRenderableWidget(new UiButton(cx - 60, y, 120, 20, "Page " + (clausePage + 1) + " / " + pages, () -> { })
                .enabled(false));
        addRenderableWidget(new UiButton(cx + 115, y, 40, 20, ">", () -> {
            clausePage++;
            rebuildWidgets();
        }).enabled(clausePage < pages - 1));
    }

    private void bottom() {
        int cx = width / 2;
        int y = height - 28;
        if (mode == Mode.TOURNAMENT) {
            addRenderableWidget(new UiButton(cx - 160, y, 100, 20, "Back to Setup", () -> {
                tournamentDraft.format = settings.format.name();
                tournamentDraft.rulesJson = SettingsJson.toJson(settings);
                minecraft.setScreen(new TournamentBuilderScreen(tournamentDraft, context.withSettings(settings)));
            }).tip("Return to tournament and bracket settings"));
            addRenderableWidget(new UiButton(cx + 5, y, 155, 20, "Create Tournament", () -> {
                tournamentDraft.format = settings.format.name();
                tournamentDraft.rulesJson = SettingsJson.toJson(settings);
                ClientServices.NETWORK.send(new TournamentCreatePayload(tournamentDraft.toJson()));
            }).accent(true).tip("Validate and create the tournament with these rules"));
            return;
        }
        int presetY = height - 52;
        if (editingServerPreset) {
            addRenderableWidget(new UiButton(cx - 160, presetY, 160, 20, "Server: " + presetName, () -> { })
                    .enabled(false).tip("Editing the existing server preset"));
            addRenderableWidget(new UiButton(cx + 5, presetY, 155, 20, "Save Rule Changes", () ->
                    ClientServices.NETWORK.send(new PresetActionPayload(PresetActionPayload.SAVE_SERVER, presetName,
                            SettingsJson.toJson(settings)))).accent(true)
                    .tip("Update this server preset for everyone"));
        } else {
            addRenderableWidget(new UiTextInput(cx - 160, presetY, 160, 20, "Preset name")
                    .maxLength(24).text(presetName).onChange(value -> presetName = value)
                    .tip("Name used when saving this configuration as a preset"));
            boolean admin = context.admin;
            addRenderableWidget(new UiButton(cx + 5, presetY, 155, 20, admin ? "Save Server Preset" : "Save as Preset", () ->
                    ClientServices.NETWORK.send(new PresetActionPayload(admin ? PresetActionPayload.CREATE_SERVER
                            : PresetActionPayload.SAVE, presetName, SettingsJson.toJson(settings))))
                    .tip(admin ? "Publish this preset for every player on the server"
                            : "Save the current rules as a personal preset"));
        }

        addRenderableWidget(new UiButton(cx - 160, y, 100, 20, "Close", this::onClose));
        if (mode != Mode.PRESET) {
            String label = mode == Mode.CHALLENGE ? "Send Challenge" : "Send Counteroffer";
            addRenderableWidget(new UiButton(cx + 5, y, 155, 20, label, () -> {
                String json = SettingsJson.toJson(settings);
                if (mode == Mode.CHALLENGE) {
                    ClientServices.NETWORK.send(new ChallengeSubmitPayload(peer, json));
                } else {
                    ClientServices.NETWORK.send(new ChallengeResponsePayload(peer, ChallengeResponsePayload.COUNTER, json));
                }
                onClose();
            }).accent(true));
        }
    }

    private void toggle(int slot, String label, String tip, String key, boolean current, Consumer<Boolean> setter) {
        addRenderableWidget(new UiToggle(colX(slot), rowY(slot), 150, 20, label, current, setter)
                .tip(tip).enabled(!context.disabledOptions.contains(key)));
    }

    private void intCycle(int slot, String label, String tip, String key, int current, List<Integer> values,
                          Function<Integer, String> format, Consumer<Integer> setter) {
        List<Integer> options = new ArrayList<>(values);
        if (!options.contains(current)) {
            options.add(current);
            Collections.sort(options);
        }
        addRenderableWidget(new UiCycle<>(colX(slot), rowY(slot), 150, 20, label, options, current, format, setter)
                .tip(tip).enabled(!context.disabledOptions.contains(key)));
    }

    private void textField(int slot, String placeholder, String tip, String key, List<String> current,
                           Consumer<List<String>> setter) {
        addRenderableWidget(new UiTextInput(colX(slot), rowY(slot), 150, 20, placeholder)
                .maxLength(600).text(String.join(",", current)).onChange(value -> setter.accept(parse(value)))
                .tip(tip).editable(!context.disabledOptions.contains(key)));
    }

    private static List<String> parse(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static List<Integer> range(int low, int high) {
        return IntStream.rangeClosed(low, Math.max(low, high)).boxed().toList();
    }

    private static String offOr(Integer value) {
        return value == 0 ? "Off" : String.valueOf(value);
    }

    private static String timerFormat(Integer value) {
        if (value == 0) return "Off";
        if (value < 60) return value + "s";
        return String.format(java.util.Locale.ROOT, "%d:%02d", value / 60, value % 60);
    }
}
