package antan.cobblemon_battle_overhaul.tournament;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.permission.BattlePermissions;
import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.network.TournamentAdminOpenPayload;
import antan.cobblemon_battle_overhaul.network.TournamentViewPayload;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.RuleSummary;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import antan.cobblemon_battle_overhaul.rules.TeamValidator;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import antan.cobblemon_battle_overhaul.platform.Services;
import net.minecraft.server.MinecraftServer;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class TournamentManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Tournament> TOURNAMENTS = new LinkedHashMap<>();
    private static final Map<UUID, String> LOCKS = new HashMap<>();
    private static final Map<String, Long> MATCH_BLOCKED_NOTICES = new HashMap<>();
    private static Path path;

    private TournamentManager() {
    }

    public static void initialize() {
        path = ConfigManager.path().resolveSibling("cobblemon_battle_overhaul_tournaments.json");
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                TournamentStore store = GSON.fromJson(reader, TournamentStore.class);
                TOURNAMENTS.clear();
                if (store != null && store.tournaments != null) {
                    for (Tournament tournament : store.tournaments) {
                        if (tournament != null && tournament.id != null) {
                            if (tournament.entrants == null) {
                                tournament.entrants = new ArrayList<>();
                            }

                            if (tournament.maxEntrants < 2 || tournament.maxEntrants > 256) {
                                tournament.maxEntrants = 32;
                            }
                            for (Tournament.Entrant entrant : tournament.entrants) {
                                if (entrant.signedUpTeam == null) entrant.signedUpTeam = new ArrayList<>();
                                if (entrant.signedUpPokemonNbt == null) entrant.signedUpPokemonNbt = new ArrayList<>();
                            }
                            if (tournament.matches == null) {
                                tournament.matches = new ArrayList<>();
                            } else if ("ACTIVE".equals(tournament.status)) {
                                for (Tournament.TournamentMatch match : tournament.matches) {
                                    if (match != null && match.started && !match.complete) {
                                        match.started = false;
                                        match.score = (match.score == null || match.score.isBlank() ? "" : match.score + " · ")
                                                + "battle interrupted by server restart; replay pending";
                                    }
                                }
                            }
                            if (tournament.results == null) {
                                tournament.results = new ArrayList<>();
                            }
                            TOURNAMENTS.put(tournament.id, tournament);
                            if (tournament.rules == null) {
                                tournament.rules = SettingsJson.fromJson(SettingsJson.toJson(ConfigManager.get().defaultSettings));
                            }
                            if (tournament.entrants != null) {
                                for (Tournament.Entrant entrant : tournament.entrants) {
                                    if (entrant != null && entrant.playerId != null && List.of("REGISTRATION", "ACTIVE").contains(tournament.status)) {
                                        LOCKS.put(entrant.playerId, tournament.id);
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (IOException | JsonParseException exception) {
                CobblemonBattleOverhaul.LOGGER.error("Could not load tournament data: {}", exception.getMessage());
            }
        }
    }

    public static boolean isTeamLocked(UUID playerId) {
        return LOCKS.containsKey(playerId);
    }

    public static String lockedTournament(UUID playerId) {
        return LOCKS.get(playerId);
    }

    public static Tournament get(String id) {
        return TOURNAMENTS.get(id);
    }

    public static List<Tournament> all() {
        return TOURNAMENTS.values().stream().sorted(Comparator.comparingLong(t -> t.createdAt)).toList();
    }

    public static void openCreator(ServerPlayer player) {
        openCreator(player, "CREATE", "", "");
    }

    private static void openCreator(ServerPlayer player, String tab, String selectedId, String message) {
        if (!BattlePermissions.has(player, BattlePermissions.Node.TOURNAMENT_CREATE)) {
            player.displayClientMessage(Component.literal("You do not have permission to use the Tournament Creator.").withStyle(ChatFormatting.RED), true);
            return;
        }
        BattleSettings initial = ConfigManager.get().defaultSettings.copy();
        ChallengeContext context = ChallengeContext.build(player, initial);
        context.disabledOptions.clear();
        Services.NETWORK_SERVER.send(player, new TournamentAdminOpenPayload(context.toJson(), adminView(tab, selectedId, message).toJson()));
    }

    private static TournamentAdminView adminView(String tab, String selectedId, String message) {
        TournamentAdminView view = new TournamentAdminView();
        view.tab = tab == null ? "CREATE" : tab;
        view.selectedId = selectedId == null ? "" : selectedId;
        view.message = message == null ? "" : message;
        List<Tournament> visible = all().stream()
                .filter(t -> "REGISTRATION".equals(t.status) || "ACTIVE".equals(t.status)
                        || "CANCELLED".equals(t.status))
                .sorted(Comparator.comparingLong((Tournament t) -> t.createdAt).reversed())
                .toList();
        for (Tournament tournament : visible) {
            TournamentAdminView.Entry entry = new TournamentAdminView.Entry();
            entry.id = tournament.id;
            entry.name = tournament.name;
            entry.format = tournament.format;
            entry.bracketType = tournament.bracketType;
            entry.status = tournament.status;
            entry.eloWeighted = tournament.eloWeighted;
            entry.signupOpen = tournament.signupOpen;
            entry.entrantCount = tournament.entrants == null ? 0 : tournament.entrants.size();
            entry.maxEntrants = Math.max(2, tournament.maxEntrants);
            entry.createdAt = tournament.createdAt;
            view.tournaments.add(entry);
        }
        if (view.selectedId.isBlank() && !visible.isEmpty()) {
            view.selectedId = visible.get(0).id;
        }
        Tournament selected = TOURNAMENTS.get(view.selectedId);
        if (selected != null) {
            populateAdminBracketPreview(view, selected);
        }
        return view;
    }

    public static void createFromDraft(ServerPlayer player, String draftJson) {
        if (!BattlePermissions.has(player, BattlePermissions.Node.TOURNAMENT_CREATE)) {
            player.displayClientMessage(Component.literal("You do not have permission to create tournaments.").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (draftJson == null || draftJson.length() > (1 << 20)) {
            player.displayClientMessage(Component.literal("Tournament setup data is invalid.").withStyle(ChatFormatting.RED), true);
            return;
        }
        TournamentDraft draft = TournamentDraft.fromJson(draftJson);
        if (draft == null) {
            player.displayClientMessage(Component.literal("Tournament setup data could not be read.").withStyle(ChatFormatting.RED), true);
            return;
        }
        String error = createCustom(draft);
        if (error != null) {
            player.sendSystemMessage(Component.literal(error).withStyle(ChatFormatting.RED));
            return;
        }
        player.displayClientMessage(Component.literal("Tournament " + draft.name.trim() + " was created.").withStyle(ChatFormatting.GREEN), true);
        openCreator(player, "MANAGE", draft.id.trim(), "Tournament created. Players can now sign up.");
    }

    private static final int ADMIN_BRACKET_PREVIEW_LIMIT = 1024;

    private static void populateAdminBracketPreview(TournamentAdminView view, Tournament source) {
        view.bracketPreview.clear();
        view.bracketPreviewTotal = 0;
        view.bracketPreviewTruncated = false;
        view.previewIsProvisional = "REGISTRATION".equals(source.status)
                || ("CANCELLED".equals(source.status) && (source.matches == null || source.matches.isEmpty()));
        if (source.entrants == null || source.entrants.size() < 2) {
            view.previewNote = "Waiting for at least two entrants to preview the bracket.";
            return;
        }

        Tournament preview = new Tournament();
        preview.id = source.id;
        preview.createdAt = source.createdAt;
        preview.format = source.format;
        preview.bracketType = source.bracketType;
        preview.seeding = source.seeding;
        preview.eloWeighted = source.eloWeighted;
        preview.thirdPlaceMatch = source.thirdPlaceMatch;
        preview.grandFinalReset = source.grandFinalReset;
        preview.bestOf = source.bestOf;
        preview.playersPerMatch = source.playersPerMatch;
        preview.swissRounds = source.swissRounds;
        preview.roundRobinLegs = source.roundRobinLegs;
        preview.pointsWin = source.pointsWin;
        preview.pointsDraw = source.pointsDraw;
        preview.pointsLoss = source.pointsLoss;
        preview.entrants = new ArrayList<>();
        for (Tournament.Entrant original : source.entrants) {
            if (original == null) continue;
            Tournament.Entrant copy = new Tournament.Entrant();
            copy.playerId = original.playerId;
            copy.playerName = original.playerName;
            copy.seed = original.seed;
            copy.wins = original.wins;
            copy.losses = original.losses;
            copy.draws = original.draws;
            copy.points = original.points;
            preview.entrants.add(copy);
        }
        preview.matches = new ArrayList<>();
        if (("ACTIVE".equals(source.status) || "CANCELLED".equals(source.status)) && source.matches != null) {
            for (Tournament.TournamentMatch original : source.matches) {
                if (original == null) continue;
                Tournament.TournamentMatch copy = new Tournament.TournamentMatch();
                copy.number = original.number;
                copy.round = original.round;
                copy.stage = original.stage;
                copy.playerA = original.playerA;
                copy.playerB = original.playerB;
                copy.winner = original.winner;
                copy.score = original.score;
                copy.seriesWinsA = original.seriesWinsA;
                copy.seriesWinsB = original.seriesWinsB;
                copy.gamesPlayed = original.gamesPlayed;
                copy.poolNumber = original.poolNumber;
                copy.drawn = original.drawn;
                copy.complete = original.complete;
                copy.bye = original.bye;
                copy.started = original.started;
                copy.advanced = original.advanced;
                copy.loserAdvanced = original.loserAdvanced;
                copy.playerAResolved = original.playerAResolved;
                copy.playerBResolved = original.playerBResolved;
                copy.nextMatchNumber = original.nextMatchNumber;
                copy.nextSlot = original.nextSlot;
                copy.loserNextMatchNumber = original.loserNextMatchNumber;
                copy.loserNextSlot = original.loserNextSlot;
                preview.matches.add(copy);
            }
        }
        if ("REGISTRATION".equals(source.status) || preview.matches.isEmpty()) {
            generateBracket(preview);
        }
        if (preview.matches == null || preview.matches.isEmpty()) {
            view.previewNote = "No matches are available for this tournament format yet.";
            return;
        }

        Map<UUID, String> entrantNames = new HashMap<>();
        for (Tournament.Entrant entrant : source.entrants) {
            if (entrant != null && entrant.playerId != null) {
                entrantNames.put(entrant.playerId, entrant.playerName == null || entrant.playerName.isBlank()
                        ? entrant.playerId.toString().substring(0, 8) : entrant.playerName);
            }
        }

        List<Tournament.TournamentMatch> matches = preview.matches.stream()
                .sorted(Comparator.comparingInt((Tournament.TournamentMatch match) -> match.round)
                        .thenComparingInt(match -> match.poolNumber)
                        .thenComparingInt(match -> match.number))
                .toList();
        view.bracketPreviewTotal = matches.size();
        view.bracketPreviewTruncated = matches.size() > ADMIN_BRACKET_PREVIEW_LIMIT;
        int count = Math.min(matches.size(), ADMIN_BRACKET_PREVIEW_LIMIT);
        for (int i = 0; i < count; i++) {
            Tournament.TournamentMatch match = matches.get(i);
            TournamentAdminView.BracketMatch row = new TournamentAdminView.BracketMatch();
            row.number = match.number;
            row.round = match.round;
            row.poolNumber = match.poolNumber;
            row.stage = match.stage == null ? "" : match.stage;
            row.playerA = entrantNames.getOrDefault(match.playerA, "TBD");
            row.playerB = entrantNames.getOrDefault(match.playerB, "TBD");
            row.winner = entrantNames.getOrDefault(match.winner, "");
            row.score = match.score == null ? "" : match.score;
            row.nextMatchNumber = match.nextMatchNumber;
            row.loserNextMatchNumber = match.loserNextMatchNumber;
            row.bye = match.bye;
            row.complete = match.complete;
            row.drawn = match.drawn;
            view.bracketPreview.add(row);
        }

        if (view.previewIsProvisional) {
            view.previewNote = "Provisional preview · seeding is locked when the tournament starts.";
        } else {
            view.previewNote = "Live bracket · refresh to see the latest match results.";
        }
        if (source.eloWeighted) {
            view.previewNote += " Elo weighted using " + source.format + " ratings.";
        }
        if (view.bracketPreviewTruncated) {
            view.previewNote += " Showing first " + ADMIN_BRACKET_PREVIEW_LIMIT + " of " + matches.size() + " matches.";
        }
    }

    private static String createCustom(TournamentDraft draft) {
        String id = draft.id == null ? "" : draft.id.trim();
        String name = draft.name == null ? "" : draft.name.trim();
        if (!id.matches("[a-zA-Z0-9_-]{1,32}")) {
            return "Tournament ID must be 1-32 letters, numbers, underscores or hyphens.";
        }
        if (name.isBlank() || name.length() > 64) {
            return "Tournament name must contain 1-64 characters.";
        }
        if (TOURNAMENTS.containsKey(id)) {
            return "A tournament with that ID already exists.";
        }
        BattleFormat parsedFormat;
        try {
            parsedFormat = BattleFormat.valueOf(draft.format.toUpperCase());
        } catch (RuntimeException exception) {
            return "Unknown tournament battle format.";
        }
        if (!BattleRuntime.backend().capabilities().formats().contains(parsedFormat)
                || !ConfigManager.get().enabledFormats.contains(parsedFormat.name())) {
            return "That battle format is not enabled or supported by the server.";
        }
        String bracket = draft.bracketType == null ? "" : draft.bracketType.toUpperCase();
        if (!List.of("SINGLE_ELIMINATION", "DOUBLE_ELIMINATION", "ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(bracket)) {
            return "Choose a supported tournament bracket type.";
        }
        if (draft.thirdPlaceMatch && !"SINGLE_ELIMINATION".equals(bracket)) {
            return "A third-place match is currently supported for single-elimination brackets.";
        }
        String seeding = draft.seeding == null ? "" : draft.seeding.toUpperCase();
        if (!List.of("SIGNUP_ORDER", "RANDOM", "MANUAL", "RANKED").contains(seeding)) {
            return "Choose a supported seeding method.";
        }
        if (draft.bestOf < 1 || draft.bestOf > 9 || draft.bestOf % 2 == 0) {
            return "Best-of must be an odd number from 1 to 9.";
        }
        if (draft.swissRounds < 0 || draft.swissRounds > 20) {
            return "Swiss rounds must be automatic or between 1 and 20.";
        }
        if (draft.roundRobinLegs < 1 || draft.roundRobinLegs > 4) {
            return "Round-robin legs must be between 1 and 4.";
        }
        if (draft.playersPerMatch < 2 || draft.playersPerMatch > 16) {
            return "Players per match must be between 2 and 16.";
        }
        if (draft.maxEntrants < 2 || draft.maxEntrants > 256) {
            return "Maximum entrants must be between 2 and 256.";
        }
        if (draft.pointsWin < 0 || draft.pointsWin > 10 || draft.pointsDraw < 0 || draft.pointsDraw > 10
                || draft.pointsLoss < 0 || draft.pointsLoss > 10) {
            return "Tournament points must be between 0 and 10.";
        }
        BattleSettings rules = SettingsJson.fromJson(draft.rulesJson);
        if (rules == null) {
            return "Tournament battle rules could not be read.";
        }
        rules.format = parsedFormat;
        SettingsValidator.normalize(rules);
        List<String> ruleErrors = SettingsValidator.validate(rules, ConfigManager.get(),
                BattleRuntime.backend().capabilities(), true);
        if (!ruleErrors.isEmpty()) {
            return "Invalid tournament battle rules: " + String.join("; ", ruleErrors);
        }
        Tournament tournament = new Tournament();
        tournament.id = id;
        tournament.name = name;
        tournament.format = parsedFormat.name();
        tournament.rules = rules.copy();
        tournament.rulesPreset = "custom";
        tournament.bracketType = bracket;
        tournament.seeding = seeding;
        tournament.eloWeighted = draft.eloWeighted;
        tournament.bestOf = draft.bestOf;
        tournament.maxEntrants = draft.maxEntrants;
        tournament.thirdPlaceMatch = draft.thirdPlaceMatch;
        tournament.grandFinalReset = draft.grandFinalReset;
        tournament.swissRounds = draft.swissRounds;
        tournament.roundRobinLegs = draft.roundRobinLegs;
        tournament.playersPerMatch = draft.playersPerMatch;
        tournament.pointsWin = draft.pointsWin;
        tournament.pointsDraw = draft.pointsDraw;
        tournament.pointsLoss = draft.pointsLoss;
        TOURNAMENTS.put(id, tournament);
        save();
        return null;
    }

    public static String create(String id, String name, String format) {
        if (id == null || !id.matches("[a-zA-Z0-9_-]{1,32}")) {
            return "Tournament ID must be 1-32 letters, numbers, underscores or hyphens.";
        }
        if (TOURNAMENTS.containsKey(id)) {
            return "A tournament with that ID already exists.";
        }
        BattleFormat parsedFormat;
        try {
            parsedFormat = BattleFormat.valueOf(format.toUpperCase());
        } catch (IllegalArgumentException exception) {
            return "Unknown format. Use NORMAL, SINGLE or DOUBLE.";
        }
        if (!BattleRuntime.backend().capabilities().formats().contains(parsedFormat)) {
            return "That format is not supported by the active battle backend.";
        }
        Tournament tournament = new Tournament();
        tournament.id = id;
        tournament.name = name;
        tournament.format = format.toUpperCase();
        tournament.rules = SettingsJson.fromJson(SettingsJson.toJson(ConfigManager.get().defaultSettings));
        if (tournament.rules == null) {
            tournament.rules = new BattleSettings();
        }
        tournament.rules.format = BattleFormat.valueOf(tournament.format);
        tournament.rulesPreset = "default";
        TOURNAMENTS.put(id, tournament);
        save();
        return null;
    }

    public static String configure(String id, String bracket, String seeding, int bestOf, boolean thirdPlace,
                                   boolean grandFinalReset, int swissRounds, int roundRobinLegs) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (!"REGISTRATION".equals(tournament.status)) {
            return "Bracket settings can only be changed before the tournament starts.";
        }
        String normalizedBracket = bracket.toUpperCase();
        if (!List.of("SINGLE_ELIMINATION", "DOUBLE_ELIMINATION", "ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(normalizedBracket)) {
            return "Bracket must be SINGLE_ELIMINATION, DOUBLE_ELIMINATION, ROUND_ROBIN, SWISS or FREE_FOR_ALL.";
        }
        if (thirdPlace && !"SINGLE_ELIMINATION".equals(normalizedBracket)) {
            return "A third-place match is currently supported for single-elimination brackets.";
        }
        String normalizedSeeding = seeding.toUpperCase();
        if (!List.of("SIGNUP_ORDER", "RANDOM", "MANUAL", "RANKED").contains(normalizedSeeding)) {
            return "Seeding must be SIGNUP_ORDER, RANDOM, MANUAL or RANKED.";
        }
        if (bestOf < 1 || bestOf > 9 || bestOf % 2 == 0) {
            return "Best-of must be an odd number from 1 to 9.";
        }
        if (swissRounds < 1 || swissRounds > 20 || roundRobinLegs < 1 || roundRobinLegs > 4) {
            return "Swiss rounds must be 1-20 and round-robin legs 1-4.";
        }
        tournament.bracketType = normalizedBracket;
        tournament.seeding = normalizedSeeding;
        tournament.bestOf = bestOf;
        tournament.thirdPlaceMatch = thirdPlace;
        tournament.grandFinalReset = grandFinalReset;
        tournament.swissRounds = swissRounds;
        tournament.roundRobinLegs = roundRobinLegs;
        save();
        return null;
    }

    public static String applyRulesPreset(String id, String presetName) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (!"REGISTRATION".equals(tournament.status)) {
            return "Tournament rules can only be changed before the tournament starts.";
        }
        BattleSettings selected;
        if ("default".equalsIgnoreCase(presetName)) {
            selected = SettingsJson.fromJson(SettingsJson.toJson(ConfigManager.get().defaultSettings));
        } else {
            BattleSettings preset = ConfigManager.get().serverPresets.get(presetName);
            if (preset == null) {
                return "Server preset not found.";
            }
            selected = SettingsJson.fromJson(SettingsJson.toJson(preset));
        }
        if (selected == null) {
            return "Could not load tournament rules.";
        }
        try {
            selected.format = BattleFormat.valueOf(tournament.format);
        } catch (IllegalArgumentException exception) {
            return "Tournament format is invalid.";
        }
        SettingsValidator.normalize(selected);
        tournament.rules = selected;
        tournament.rulesPreset = presetName;
        save();
        return null;
    }

    public static String setSignup(String id, boolean open) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (!"REGISTRATION".equals(tournament.status)) {
            return "Registration is no longer active.";
        }
        if (open && tournament.entrants.size() >= Math.max(2, tournament.maxEntrants)) {
            return "This tournament has reached its maximum entrant count.";
        }
        tournament.signupOpen = open;
        save();
        return null;
    }

    private static String signupEligibility(ServerPlayer player, Tournament tournament) {
        if (tournament == null) return "This tournament no longer exists.";
        if (!"REGISTRATION".equals(tournament.status)) return "This tournament has already started or finished.";
        int maxEntrants = tournament.maxEntrants < 2 ? 32 : tournament.maxEntrants;
        int entrantCount = tournament.entrants == null ? 0 : tournament.entrants.size();
        if (entrantCount >= maxEntrants) return "This tournament is full (" + entrantCount + "/" + maxEntrants + " entrants).";
        if (!tournament.signupOpen) return "Registration was closed by the tournament administrators.";
        if (tournament.entrants != null && tournament.entrants.stream()
                .anyMatch(entrant -> player.getUUID().equals(entrant.playerId))) {
            return "You are already registered in this tournament.";
        }
        String lockedId = LOCKS.get(player.getUUID());
        if (lockedId != null) {
            Tournament locked = TOURNAMENTS.get(lockedId);
            String lockedName = locked == null ? lockedId : locked.name;
            return "Your team is already locked by tournament " + lockedName + ".";
        }
        if (BattleRuntime.backend().isInBattle(player)) {
            return "You cannot join a tournament while you are in a battle. Finish your current battle first.";
        }
        Optional<List<TeamMember>> teamOptional = BattleRuntime.backend().teamOf(player);
        if (teamOptional.isEmpty()) return "Your Pokémon team could not be read by the battle system.";
        BattleSettings settings = tournament.rules == null ? new BattleSettings()
                : SettingsJson.fromJson(SettingsJson.toJson(tournament.rules));
        if (settings == null) settings = new BattleSettings();
        SettingsValidator.normalize(settings);
        List<String> errors = TeamValidator.validate(teamOptional.get(), settings, ConfigManager.get());
        if (!errors.isEmpty()) {
            return "Your team does not meet the tournament rules: " + String.join("; ", errors);
        }
        return null;
    }

    public static String signup(ServerPlayer player, String id) {
        Tournament tournament = TOURNAMENTS.get(id);
        String eligibilityError = signupEligibility(player, tournament);
        if (eligibilityError != null) {
            if (tournament != null && tournament.entrants != null
                    && tournament.entrants.size() >= Math.max(2, tournament.maxEntrants)) {
                tournament.signupOpen = false;
                save();
            }
            return eligibilityError;
        }
        int maxEntrants = tournament.maxEntrants < 2 ? 32 : tournament.maxEntrants;
        Optional<List<TeamMember>> teamOptional = BattleRuntime.backend().teamOf(player);
        if (teamOptional.isEmpty()) return "Your Pokémon team could not be read by the battle system.";
        Tournament.Entrant entrant = new Tournament.Entrant();
        entrant.playerId = player.getUUID();
        entrant.playerName = player.getName().getString();
        EloManager.rememberName(entrant.playerId, entrant.playerName);
        entrant.seed = tournament.entrants.size() + 1;
        entrant.signedUpTeam = BattleRuntime.backend().partyOverview(player);
        try {
            entrant.signedUpPokemonNbt = TournamentPokemonSnapshot.capture(player);
        } catch (RuntimeException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not snapshot tournament team for {}", player.getUUID(), exception);
            return "Your Pokémon team could not be saved. Please contact an administrator.";
        }
        if (entrant.signedUpPokemonNbt.size() != 6 || entrant.signedUpPokemonNbt.stream().allMatch(String::isBlank)) {
            return "Your Pokémon team could not be snapshotted safely.";
        }
        tournament.entrants.add(entrant);
        LOCKS.put(player.getUUID(), tournament.id);
        if (tournament.entrants.size() >= maxEntrants) {
            tournament.signupOpen = false;
        }
        save();
        return null;
    }

    public static String start(String id) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (!"REGISTRATION".equals(tournament.status)) {
            return "Tournament has already started or finished.";
        }
        if (tournament.entrants.size() < 2) {
            return "At least two entrants are required.";
        }
        tournament.status = "ACTIVE";
        tournament.signupOpen = false;
        tournament.startedAt = System.currentTimeMillis();
        generateBracket(tournament);
        save();
        return null;
    }

    public static String cancel(String id, MinecraftServer server) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (!"REGISTRATION".equals(tournament.status) && !"ACTIVE".equals(tournament.status)) {
            return "Only a tournament that is registering or active can be cancelled.";
        }

        tournament.status = "CANCELLED";
        tournament.signupOpen = false;
        tournament.cancelledAt = System.currentTimeMillis();
        if (tournament.matches != null) {
            for (Tournament.TournamentMatch match : tournament.matches) {
                if (match != null && !match.complete) {

                    match.started = false;
                    match.score = "Tournament cancelled by an administrator";
                }
            }
        }
        if (tournament.entrants != null) {
            for (Tournament.Entrant entrant : tournament.entrants) {
                if (entrant == null || entrant.playerId == null) continue;
                LOCKS.remove(entrant.playerId, tournament.id);
                if (server != null) {
                    ServerPlayer online = server.getPlayerList().getPlayer(entrant.playerId);
                    if (online != null) {
                        online.sendSystemMessage(Component.literal("Tournament " + tournament.name
                                + " has been cancelled by an administrator. Your tournament team lock has been released."
                                + " Any battle already in progress will finish normally.").withStyle(ChatFormatting.YELLOW));
                    }
                }
            }
        }
        String noticePrefix = tournament.id + ":";
        MATCH_BLOCKED_NOTICES.keySet().removeIf(key -> key.startsWith(noticePrefix));
        save();
        return null;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) {
            return;
        }
        enforceTeamLocks(server);
        for (Tournament tournament : TOURNAMENTS.values()) {
            if (!"ACTIVE".equals(tournament.status)) {
                continue;
            }
            startReadyMatch(server, tournament);
        }
    }

    public static boolean onBattleEnded(UUID firstId, UUID secondId, UUID winnerId, MinecraftServer server) {
        for (Tournament tournament : TOURNAMENTS.values()) {
            if (!"ACTIVE".equals(tournament.status)) {
                continue;
            }
            Tournament.TournamentMatch match = tournament.matches.stream()
                    .filter(candidate -> candidate.started && !candidate.complete
                            && ((firstId.equals(candidate.playerA) && secondId.equals(candidate.playerB))
                            || (firstId.equals(candidate.playerB) && secondId.equals(candidate.playerA))))
                    .findFirst().orElse(null);
            if (match == null) {
                continue;
            }
            recordGameResult(tournament, match, winnerId, server);
            save();
            return true;
        }
        return false;
    }

    private static void recordGameResult(Tournament tournament, Tournament.TournamentMatch match, UUID winnerId, MinecraftServer server) {
        if (winnerId == null || (!winnerId.equals(match.playerA) && !winnerId.equals(match.playerB))) {

            match.started = false;
            match.score = "Game ended without a winner; replay pending";
            return;
        }
        match.gamesPlayed++;
        if (winnerId.equals(match.playerA)) {
            match.seriesWinsA++;
        } else {
            match.seriesWinsB++;
        }
        String seriesScore = "Series " + match.seriesWinsA + "-" + match.seriesWinsB
                + " (" + match.gamesPlayed + " game" + (match.gamesPlayed == 1 ? "" : "s") + ")";
        int winsNeeded = Math.max(1, tournament.bestOf / 2 + 1);
        if (match.seriesWinsA >= winsNeeded) {
            applyWinner(tournament, match, match.playerA, seriesScore, server);
        } else if (match.seriesWinsB >= winsNeeded) {
            applyWinner(tournament, match, match.playerB, seriesScore, server);
        } else {
            match.started = false;
            match.score = seriesScore + " · next game pending";
        }
    }

    private static void enforceTeamLocks(MinecraftServer server) {
        for (Map.Entry<UUID, String> entry : new ArrayList<>(LOCKS.entrySet())) {
            Tournament tournament = TOURNAMENTS.get(entry.getValue());
            if (tournament == null || "FINISHED".equals(tournament.status)
                    || "CANCELLED".equals(tournament.status)) {
                LOCKS.remove(entry.getKey());
                continue;
            }
            Tournament.Entrant entrant = tournament.entrants.stream()
                    .filter(candidate -> entry.getKey().equals(candidate.playerId)).findFirst().orElse(null);
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (entrant == null || player == null || PlayerExtensionsKt.isInBattle(player)
                    || entrant.signedUpPokemonNbt == null || entrant.signedUpPokemonNbt.size() != 6) {
                continue;
            }
            if (!snapshotMatches(player, entrant.signedUpPokemonNbt)) {
                TournamentPokemonSnapshot.restore(player, entrant.signedUpPokemonNbt);
                player.displayClientMessage(Component.literal("Your Pokémon team is locked by tournament " + tournament.name + ".").withStyle(ChatFormatting.RED), true);
            }
        }
    }

    private static boolean snapshotMatches(ServerPlayer player, List<String> snapshot) {
        try {
            return snapshot.equals(TournamentPokemonSnapshot.capture(player));
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static void startReadyMatch(MinecraftServer server, Tournament tournament) {
        if (tournament.matches.stream().anyMatch(match -> match.started && !match.complete)) {
            return;
        }
        Tournament.TournamentMatch match = tournament.matches.stream()
                .filter(candidate -> !candidate.complete && !candidate.bye && !candidate.started
                        && candidate.playerA != null && candidate.playerB != null
                        && candidate.playerAResolved && candidate.playerBResolved
                        && List.of("WINNERS", "LOSERS", "GRAND_FINAL", "GRAND_FINAL_RESET", "THIRD_PLACE", "ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(candidate.stage))
                .min(Comparator.comparingInt((Tournament.TournamentMatch candidate) -> candidate.round)
                        .thenComparingInt(candidate -> candidate.number)).orElse(null);
        if (match == null) {
            if ("SWISS".equals(tournament.bracketType)) {
                if (advanceSwissRoundIfReady(tournament)) {
                    save();
                }
            } else if (tournament.matches.stream().filter(candidate -> !candidate.bye).allMatch(candidate -> candidate.complete)) {
                finishAutomatically(tournament);
                save();
            }
            return;
        }
        ServerPlayer first = server.getPlayerList().getPlayer(match.playerA);
        ServerPlayer second = server.getPlayerList().getPlayer(match.playerB);
        boolean firstBusy = first != null && PlayerExtensionsKt.isInBattle(first);
        boolean secondBusy = second != null && PlayerExtensionsKt.isInBattle(second);
        if (first == null || second == null || firstBusy || secondBusy) {
            String noticeKey = tournament.id + ":" + match.number;
            long now = System.currentTimeMillis();
            long lastNotice = MATCH_BLOCKED_NOTICES.getOrDefault(noticeKey, 0L);
            if (now - lastNotice >= 10_000L) {
                if (first == null && second != null) {
                    second.sendSystemMessage(Component.literal("Your tournament match is waiting because your opponent is offline. The match will start when both players are online.")
                            .withStyle(ChatFormatting.YELLOW));
                } else if (second == null && first != null) {
                    first.sendSystemMessage(Component.literal("Your tournament match is waiting because your opponent is offline. The match will start when both players are online.")
                            .withStyle(ChatFormatting.YELLOW));
                } else if (first != null && second != null) {
                    first.sendSystemMessage(Component.literal(firstBusy
                                    ? "You cannot enter your tournament match while you are already in another battle. Finish it first; your tournament match will remain waiting."
                                    : "Your tournament match is waiting because your opponent is already in another battle.")
                            .withStyle(ChatFormatting.YELLOW));
                    second.sendSystemMessage(Component.literal(secondBusy
                                    ? "You cannot enter your tournament match while you are already in another battle. Finish it first; your tournament match will remain waiting."
                                    : "Your tournament match is waiting because your opponent is already in another battle.")
                            .withStyle(ChatFormatting.YELLOW));
                }
                MATCH_BLOCKED_NOTICES.put(noticeKey, now);
            }
            return;
        }
        Tournament.Entrant firstEntrant = entrant(tournament, match.playerA);
        Tournament.Entrant secondEntrant = entrant(tournament, match.playerB);
        boolean firstRestored = firstEntrant != null
                && TournamentPokemonSnapshot.restore(first, firstEntrant.signedUpPokemonNbt);
        boolean secondRestored = secondEntrant != null
                && TournamentPokemonSnapshot.restore(second, secondEntrant.signedUpPokemonNbt);
        if (!firstRestored || !secondRestored) {
            if (!firstRestored) {
                first.sendSystemMessage(Component.literal("Your registered Pokémon team could not be restored for this tournament match. Please contact an administrator; the match has not started.")
                        .withStyle(ChatFormatting.RED));
            } else {
                first.sendSystemMessage(Component.literal("Your tournament match is delayed because your opponent's registered team could not be restored.")
                        .withStyle(ChatFormatting.YELLOW));
            }
            if (!secondRestored) {
                second.sendSystemMessage(Component.literal("Your registered Pokémon team could not be restored for this tournament match. Please contact an administrator; the match has not started.")
                        .withStyle(ChatFormatting.RED));
            } else {
                second.sendSystemMessage(Component.literal("Your tournament match is delayed because your opponent's registered team could not be restored.")
                        .withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        MATCH_BLOCKED_NOTICES.remove(tournament.id + ":" + match.number);
        match.started = true;
        save();
        BattleRuntime.backend().start(first, second, tournament.rules.copy());
        Component notice = Component.literal("Tournament match " + match.number + " started: " + first.getName().getString() + " vs " + second.getName().getString()).withStyle(ChatFormatting.GOLD);
        first.sendSystemMessage(notice);
        second.sendSystemMessage(notice);
    }

    private static Tournament.Entrant entrant(Tournament tournament, UUID id) {
        return tournament.entrants.stream().filter(candidate -> id.equals(candidate.playerId)).findFirst().orElse(null);
    }

    private static void applyWinner(Tournament tournament, Tournament.TournamentMatch match, UUID winnerId, String score, MinecraftServer server) {
        if (match.complete || winnerId == null
                || (!winnerId.equals(match.playerA) && !winnerId.equals(match.playerB))) {
            return;
        }
        match.winner = winnerId;
        match.score = score;
        match.complete = true;
        match.started = false;
        match.drawn = false;
        UUID loserId = winnerId.equals(match.playerA) ? match.playerB : match.playerA;
        BattleFormat eloFormat = EloManager.parseFormat(tournament.format);
        EloManager.Change eloChange = EloManager.recordWin(winnerId, loserId, eloFormat);
        EloManager.notifyWin(server, winnerId, loserId, eloFormat, eloChange);
        Tournament.Entrant winner = entrant(tournament, winnerId);
        Tournament.Entrant loser = entrant(tournament, loserId);
        if (winner != null) {
            EloManager.rememberName(winner.playerId, winner.playerName);
            winner.wins++;
            winner.points += tournament.pointsWin;
            winner.result = "Won match " + match.number;
        }
        if (loser != null) {
            EloManager.rememberName(loser.playerId, loser.playerName);
            loser.losses++;
            loser.points += tournament.pointsLoss;
            loser.result = "Lost match " + match.number;
            if ("SINGLE_ELIMINATION".equals(tournament.bracketType) || "DOUBLE_ELIMINATION".equals(tournament.bracketType)) {
                loser.eliminated = loser.losses >= ("DOUBLE_ELIMINATION".equals(tournament.bracketType) ? 2 : 1);
            }
        }
        if ("THIRD_PLACE".equals(match.stage)) {
            if (winner != null) winner.placement = 3;
            if (loser != null) loser.placement = 4;
            if (winner != null) winner.result = "Third place";
            if (loser != null) loser.result = "Fourth place";
        }
        if ("WINNERS".equals(match.stage) && "SINGLE_ELIMINATION".equals(tournament.bracketType)
                && match.nextMatchNumber <= 0) {
            if (winner != null) winner.placement = 1;
            if (loser != null) loser.placement = 2;
        }
        if ("GRAND_FINAL".equals(match.stage)) {
            handleGrandFinal(tournament, match, winnerId);
        }
        if ("GRAND_FINAL_RESET".equals(match.stage)) {
            Tournament.Entrant champion = entrant(tournament, winnerId);
            Tournament.Entrant runnerUp = entrant(tournament, loserId);
            if (champion != null) champion.result = "Tournament champion";
            if (champion != null) champion.placement = 1;
            if (runnerUp != null) runnerUp.placement = 2;
        }
        TournamentAnnouncer.matchResult(server, tournament, match, winner, loser);
        progressAfterMatch(tournament);
    }

    private static void progressAfterMatch(Tournament tournament) {
        propagateByes(tournament);
        if ("SWISS".equals(tournament.bracketType)) {
            advanceSwissRoundIfReady(tournament);
            return;
        }
        if (tournament.matches.stream().filter(candidate -> !candidate.bye).allMatch(candidate -> candidate.complete)) {
            finishAutomatically(tournament);
        }
    }

    private static void finishAutomatically(Tournament tournament) {
        if ("FINISHED".equals(tournament.status)) {
            return;
        }
        tournament.status = "FINISHED";
        tournament.finishedAt = System.currentTimeMillis();
        tournament.signupOpen = false;
        for (Tournament.Entrant entrant : tournament.entrants) {
            LOCKS.remove(entrant.playerId, tournament.id);
        }

        UUID championId = null;
        UUID runnerUpId = null;
        if ("DOUBLE_ELIMINATION".equals(tournament.bracketType)) {
            Tournament.TournamentMatch reset = tournament.matches.stream()
                    .filter(match -> "GRAND_FINAL_RESET".equals(match.stage) && match.complete)
                    .findFirst().orElse(null);
            Tournament.TournamentMatch grandFinal = tournament.matches.stream()
                    .filter(match -> "GRAND_FINAL".equals(match.stage) && match.complete)
                    .findFirst().orElse(null);
            Tournament.TournamentMatch decisive = reset != null && !reset.bye ? reset : grandFinal;
            if (decisive != null) {
                championId = decisive.winner;
                runnerUpId = decisive.winner == null ? null
                        : decisive.winner.equals(decisive.playerA) ? decisive.playerB : decisive.playerA;
            }
        } else if ("SINGLE_ELIMINATION".equals(tournament.bracketType)) {
            Tournament.TournamentMatch finalMatch = tournament.matches.stream()
                    .filter(match -> "WINNERS".equals(match.stage) && match.complete && match.nextMatchNumber <= 0)
                    .max(Comparator.comparingInt(match -> match.round)).orElse(null);
            if (finalMatch != null) {
                championId = finalMatch.winner;
                runnerUpId = finalMatch.winner == null ? null
                        : finalMatch.winner.equals(finalMatch.playerA) ? finalMatch.playerB : finalMatch.playerA;
            }
        }

        Tournament.Entrant champion = championId == null ? null : entrant(tournament, championId);
        Tournament.Entrant runnerUp = runnerUpId == null ? null : entrant(tournament, runnerUpId);
        if (champion != null) {
            champion.placement = 1;
            champion.result = "Tournament champion";
        }
        if (runnerUp != null) {
            runnerUp.placement = 2;
            runnerUp.result = "Runner-up";
        }

        Tournament.TournamentMatch thirdPlace = tournament.matches.stream()
                .filter(match -> "THIRD_PLACE".equals(match.stage) && match.complete)
                .findFirst().orElse(null);
        if (thirdPlace != null) {
            Tournament.Entrant third = entrant(tournament, thirdPlace.winner);
            UUID fourthId = thirdPlace.winner == null ? null
                    : thirdPlace.winner.equals(thirdPlace.playerA) ? thirdPlace.playerB : thirdPlace.playerA;
            Tournament.Entrant fourth = fourthId == null ? null : entrant(tournament, fourthId);
            if (third != null) { third.placement = 3; third.result = "Third place"; }
            if (fourth != null) { fourth.placement = 4; fourth.result = "Fourth place"; }
        }

        List<Tournament.Entrant> ranked = tournament.entrants.stream().sorted(standingComparator()).toList();
        int nextPlacement = 1;
        for (Tournament.Entrant entrant : ranked) {
            if (entrant.placement <= 0) {
                entrant.placement = nextPlacement;
            }
            nextPlacement = Math.max(nextPlacement + 1, entrant.placement + 1);
        }
        tournament.results.clear();
        for (Tournament.Entrant entrant : tournament.entrants.stream()
                .sorted(Comparator.comparingInt(e -> e.placement)).toList()) {
            tournament.results.add("#" + entrant.placement + " " + entrant.playerName + ": "
                    + entrant.points + " pts · " + entrant.wins + "W-" + entrant.draws + "D-" + entrant.losses + "L");
        }
        TournamentAnnouncer.finished(tournament, champion, runnerUp);
    }

    private static Comparator<Tournament.Entrant> standingComparator() {
        return Comparator.comparingInt((Tournament.Entrant e) -> e.placement > 0 ? e.placement : Integer.MAX_VALUE)
                .thenComparing(Comparator.comparingInt((Tournament.Entrant e) -> e.points).reversed())
                .thenComparing(Comparator.comparingInt((Tournament.Entrant e) -> e.wins).reversed())
                .thenComparingInt(e -> e.losses)
                .thenComparingInt(e -> e.seed);
    }

    public static String finish(String id) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        finishAutomatically(tournament);
        save();
        return null;
    }

    public static String delete(String id) {
        Tournament tournament = TOURNAMENTS.remove(id);
        if (tournament == null) {
            return "Tournament not found.";
        }
        if (tournament.entrants != null) {
            for (Tournament.Entrant entrant : tournament.entrants) {
                LOCKS.remove(entrant.playerId, id);
            }
        }
        save();
        return null;
    }

    public static String setSeed(String id, String playerName, int seed) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null || !"REGISTRATION".equals(tournament.status)) {
            return "Tournament must be in registration to edit seeds.";
        }
        if (seed < 1 || seed > tournament.entrants.size()) {
            return "Seed must be between 1 and the number of entrants.";
        }
        Tournament.Entrant entrant = tournament.entrants.stream()
                .filter(candidate -> candidate.playerName.equalsIgnoreCase(playerName)).findFirst().orElse(null);
        if (entrant == null) {
            return "Entrant not found.";
        }
        Tournament.Entrant occupying = tournament.entrants.stream()
                .filter(candidate -> candidate.seed == seed && candidate != entrant).findFirst().orElse(null);
        if (occupying != null) {
            int oldSeed = entrant.seed;
            occupying.seed = oldSeed;
        }
        entrant.seed = seed;
        tournament.seeding = "MANUAL";
        save();
        return null;
    }

    public static String setMatch(String id, int matchNumber, String playerAName, String playerBName) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null || !"ACTIVE".equals(tournament.status)) {
            return "Tournament bracket can only be edited while active.";
        }
        Tournament.TournamentMatch match = tournament.matches.stream()
                .filter(candidate -> candidate.number == matchNumber).findFirst().orElse(null);
        if (match == null) {
            match = new Tournament.TournamentMatch();
            match.number = matchNumber;
            match.round = 1;
            match.stage = "MANUAL";
            tournament.matches.add(match);
        }
        Tournament.Entrant a = tournament.entrants.stream()
                .filter(candidate -> candidate.playerName.equalsIgnoreCase(playerAName)).findFirst().orElse(null);
        Tournament.Entrant b = tournament.entrants.stream()
                .filter(candidate -> candidate.playerName.equalsIgnoreCase(playerBName)).findFirst().orElse(null);
        if (a == null || b == null || a.playerId.equals(b.playerId)) {
            return "Both players must be different registered entrants.";
        }
        match.playerA = a.playerId;
        match.playerB = b.playerId;
        match.playerAResolved = true;
        match.playerBResolved = true;
        match.stage = "MANUAL";
        save();
        return null;
    }

    public static String setWinner(String id, int matchNumber, String playerName, MinecraftServer server) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null || !"ACTIVE".equals(tournament.status)) {
            return "Active tournament not found.";
        }
        Tournament.TournamentMatch match = tournament.matches.stream()
                .filter(candidate -> candidate.number == matchNumber).findFirst().orElse(null);
        if (match == null || match.complete || match.started) {
            return "Match not found, still in progress, or already complete.";
        }
        Tournament.Entrant winner = tournament.entrants.stream()
                .filter(entrant -> entrant.playerName.equalsIgnoreCase(playerName)).findFirst().orElse(null);
        if (winner == null || !(winner.playerId.equals(match.playerA) || winner.playerId.equals(match.playerB))) {
            return "Winner must be one of the players in that match.";
        }
        applyWinner(tournament, match, winner.playerId, "Admin result", server);
        save();
        return null;
    }

    public static String setDraw(String id, int matchNumber, MinecraftServer server) {
        Tournament tournament = TOURNAMENTS.get(id);
        if (tournament == null || !"ACTIVE".equals(tournament.status)) {
            return "Active tournament not found.";
        }
        if (!List.of("ROUND_ROBIN", "SWISS", "FREE_FOR_ALL").contains(tournament.bracketType)) {
            return "Draws can only be recorded in round-robin, Swiss or free-for-all pool matches.";
        }
        if (tournament.bestOf > 1) {
            return "A draw result can only be recorded for best-of-one matches; best-of series must produce a series winner.";
        }
        Tournament.TournamentMatch match = tournament.matches.stream()
                .filter(candidate -> candidate.number == matchNumber).findFirst().orElse(null);
        if (match == null || match.complete || match.started || match.playerA == null || match.playerB == null) {
            return "Match not found, still in progress, or already complete.";
        }
        Tournament.Entrant first = entrant(tournament, match.playerA);
        Tournament.Entrant second = entrant(tournament, match.playerB);
        if (first == null || second == null) {
            return "Both match entrants must still be registered.";
        }
        match.complete = true;
        match.started = false;
        match.drawn = true;
        match.winner = null;
        match.score = "Draw · series " + match.seriesWinsA + "-" + match.seriesWinsB;
        first.draws++;
        second.draws++;
        first.points += tournament.pointsDraw;
        second.points += tournament.pointsDraw;
        first.result = "Drew match " + match.number;
        second.result = "Drew match " + match.number;
        EloManager.rememberName(first.playerId, first.playerName);
        EloManager.rememberName(second.playerId, second.playerName);
        BattleFormat eloFormat = EloManager.parseFormat(tournament.format);
        EloManager.Change eloChange = EloManager.recordDraw(first.playerId, second.playerId, eloFormat);
        EloManager.notifyDraw(server, first.playerId, second.playerId, eloFormat, eloChange);
        progressAfterMatch(tournament);
        save();
        return null;
    }

    public static TournamentView view(ServerPlayer player, String tab, String selectedId, String message) {
        TournamentView view = new TournamentView();
        view.tab = tab;
        view.selectedId = selectedId == null ? "" : selectedId;
        view.message = message == null ? "" : message;
        view.tournaments = all().stream().filter(t -> switch (tab) {
            case "PAST" -> "FINISHED".equals(t.status);
            case "BRACKETS" -> "ACTIVE".equals(t.status);
            default -> "REGISTRATION".equals(t.status) || "ACTIVE".equals(t.status);
        }).toList();
        view.selected = TOURNAMENTS.get(view.selectedId);
        if (view.selected != null) {
            view.signupOpen = view.selected.signupOpen;
            view.isRegistered = view.selected.entrants != null
                    && view.selected.entrants.stream().anyMatch(entrant -> player.getUUID().equals(entrant.playerId));
        }
        if (view.selected != null && "ACTIVE".equals(tab) && "REGISTRATION".equals(view.selected.status)) {
            String reason = signupEligibility(player, view.selected);
            view.canSignup = reason == null;
            view.signupReason = reason == null ? "Your team is eligible to register." : reason;
            Optional<List<TeamMember>> team = BattleRuntime.backend().teamOf(player);
            if (team.isPresent()) {
                BattleSettings settings = view.selected.rules == null ? new BattleSettings()
                        : SettingsJson.fromJson(SettingsJson.toJson(view.selected.rules));
                if (settings == null) settings = new BattleSettings();
                SettingsValidator.normalize(settings);
                view.teamErrors = TeamValidator.validate(team.get(), settings, ConfigManager.get());
                if (view.teamErrors.isEmpty() && reason != null) view.teamErrors.add(reason);
            } else if (reason != null) {
                view.teamErrors.add(reason);
            }
        }
        if (view.selected != null) {
            BattleSettings selectedSettings = view.selected.rules == null ? new BattleSettings()
                    : SettingsJson.fromJson(SettingsJson.toJson(view.selected.rules));
            if (selectedSettings == null) {
                selectedSettings = new BattleSettings();
            }
            SettingsValidator.normalize(selectedSettings);
            view.rules = RuleSummary.lines(selectedSettings);
            Tournament.Entrant registeredEntrant = view.selected.entrants == null ? null
                    : view.selected.entrants.stream()
                    .filter(entrant -> player.getUUID().equals(entrant.playerId))
                    .findFirst().orElse(null);
            List<PreviewEntry> previewEntries = registeredEntrant != null
                    && registeredEntrant.signedUpTeam != null && !registeredEntrant.signedUpTeam.isEmpty()
                    ? registeredEntrant.signedUpTeam
                    : BattleRuntime.backend().partyOverview(player);
            view.teamMembers = new ArrayList<>(previewEntries);
        }
        return view;
    }

    public static void open(ServerPlayer player, String tab, String selectedId, String message) {
        Services.NETWORK_SERVER.send(player, new TournamentViewPayload(view(player, tab, selectedId, message).toJson()));
    }

    public static void action(ServerPlayer player, String action, String id, String argument) {
        if ("admin_start".equals(action) || "admin_cancel".equals(action)
                || "admin_refresh".equals(action) || "admin_select".equals(action)) {
            if (!BattlePermissions.has(player, BattlePermissions.Node.TOURNAMENT_MANAGE)) {
                player.displayClientMessage(Component.literal("You do not have permission to manage tournaments here.").withStyle(ChatFormatting.RED), true);
                return;
            }
            if ("admin_refresh".equals(action) || "admin_select".equals(action)) {
                openCreator(player, "MANAGE", id, "");
                return;
            }
            if ("admin_cancel".equals(action)) {
                String cancelError = cancel(id, player.getServer());
                openCreator(player, "MANAGE", id, cancelError == null
                        ? "Tournament cancelled. Entrant team locks were released; any already-running battle will finish normally."
                        : cancelError);
                return;
            }
            String startError = start(id);
            openCreator(player, "MANAGE", id, startError == null
                    ? "Tournament started. Registration is now closed and the bracket has been generated."
                    : startError);
            return;
        }
        String message = null;
        String tab = "ACTIVE";
        String selected = id;
        switch (action) {
            case "select" -> {
                tab = argument.isBlank() ? "ACTIVE" : argument;
            }
            case "signup" -> message = signup(player, id);
            case "refresh" -> {
                tab = argument.isBlank() ? "ACTIVE" : argument;
            }
            case "back" -> {
                tab = id.isBlank() ? "ACTIVE" : id;
                selected = "";
            }
            case "tab" -> {
                tab = id;
                selected = "";
            }
            default -> message = "Unknown tournament action.";
        }
        open(player, tab, selected, message == null ? "" : message);
    }

    private static void generateBracket(Tournament tournament) {
        tournament.matches.clear();
        List<Tournament.Entrant> entrants = new ArrayList<>(tournament.entrants);
        if (tournament.eloWeighted) {

            entrants.sort(Comparator.comparingInt((Tournament.Entrant entrant) -> entrantElo(tournament, entrant))
                    .reversed().thenComparingInt(entrant -> entrant.seed));
        } else if ("RANDOM".equals(tournament.seeding)) {
            long randomSeed = ((long) tournament.id.hashCode() << 32) ^ tournament.createdAt;
            java.util.Collections.shuffle(entrants, new java.util.Random(randomSeed));
        } else {
            entrants.sort(Comparator.comparingInt(e -> e.seed));
        }
        for (int i = 0; i < entrants.size(); i++) {
            Tournament.Entrant entrant = entrants.get(i);
            entrant.seed = i + 1;
            entrant.wins = 0;
            entrant.losses = 0;
            entrant.draws = 0;
            entrant.points = 0;
            entrant.placement = 0;
            entrant.eliminated = false;
            entrant.result = "Registered";
        }

        if ("ROUND_ROBIN".equals(tournament.bracketType)) {
            int number = 1;
            for (int leg = 0; leg < tournament.roundRobinLegs; leg++) {
                for (int i = 0; i < entrants.size(); i++) {
                    for (int j = i + 1; j < entrants.size(); j++) {
                        Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                        match.number = number++;
                        match.round = leg + 1;
                        match.stage = "ROUND_ROBIN";
                        match.playerA = entrants.get(i).playerId;
                        match.playerB = entrants.get(j).playerId;
                        match.playerAResolved = true;
                        match.playerBResolved = true;
                        tournament.matches.add(match);
                    }
                }
            }
            if (tournament.eloWeighted) {
                tournament.matches.sort(Comparator
                        .comparingInt((Tournament.TournamentMatch match) -> eloDistance(tournament, match.playerA, match.playerB))
                        .thenComparingInt(match -> match.round)
                        .thenComparingInt(match -> match.number));
                renumberMatches(tournament.matches);
            }
            return;
        }

        if ("SWISS".equals(tournament.bracketType)) {
            generateSwissRound(tournament, 1);
            return;
        }

        if ("FREE_FOR_ALL".equals(tournament.bracketType)) {
            generateFreeForAllPools(tournament, entrants);
            return;
        }

        int size = 1;
        while (size < entrants.size()) {
            size <<= 1;
        }
        List<UUID> seeded = new ArrayList<>(java.util.Collections.nCopies(size, null));
        if (tournament.eloWeighted) {
            int byeCount = size - entrants.size();

            int firstPairedEntrant = byeCount;
            int slot = 0;
            for (int i = 0; i < byeCount; i++) {
                seeded.set(slot++, entrants.get(i).playerId);
                seeded.set(slot++, null);
            }
            for (int i = firstPairedEntrant; i < entrants.size(); i++) {
                seeded.set(slot++, entrants.get(i).playerId);
            }
        } else {
            List<Integer> seedPositions = seedPositions(size);
            for (int i = 0; i < entrants.size(); i++) {
                seeded.set(seedPositions.get(i) - 1, entrants.get(i).playerId);
            }
        }
        int number = 1;
        List<List<Tournament.TournamentMatch>> winnersRounds = new ArrayList<>();
        List<Tournament.TournamentMatch> currentRound = new ArrayList<>();
        for (int i = 0; i < seeded.size(); i += 2) {
            Tournament.TournamentMatch match = new Tournament.TournamentMatch();
            match.number = number++;
            match.round = 1;
            match.stage = "WINNERS";
            match.playerA = seeded.get(i);
            match.playerB = seeded.get(i + 1);
            match.playerAResolved = true;
            match.playerBResolved = true;
            if (match.playerA == null || match.playerB == null) {
                match.bye = true;
                match.complete = true;
                match.winner = match.playerA == null ? match.playerB : match.playerA;
                match.score = "BYE";
            }
            tournament.matches.add(match);
            currentRound.add(match);
        }
        winnersRounds.add(currentRound);
        int winnersRoundNumber = 2;
        while (currentRound.size() > 1) {
            List<Tournament.TournamentMatch> nextRound = new ArrayList<>();
            for (int i = 0; i < currentRound.size(); i += 2) {
                Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                match.number = number++;
                match.round = winnersRoundNumber;
                match.stage = "WINNERS";
                tournament.matches.add(match);
                nextRound.add(match);
                currentRound.get(i).nextMatchNumber = match.number;
                currentRound.get(i).nextSlot = 0;
                if (i + 1 < currentRound.size()) {
                    currentRound.get(i + 1).nextMatchNumber = match.number;
                    currentRound.get(i + 1).nextSlot = 1;
                }
            }
            winnersRounds.add(nextRound);
            currentRound = nextRound;
            winnersRoundNumber++;
        }

        if ("SINGLE_ELIMINATION".equals(tournament.bracketType) && tournament.thirdPlaceMatch
                && entrants.size() >= 4 && winnersRounds.size() >= 2) {
            List<Tournament.TournamentMatch> semifinals = winnersRounds.get(winnersRounds.size() - 2);
            if (semifinals.size() == 2) {
                Tournament.TournamentMatch third = new Tournament.TournamentMatch();
                third.number = number++;
                third.round = winnersRounds.size();
                third.stage = "THIRD_PLACE";
                tournament.matches.add(third);
                semifinals.get(0).loserNextMatchNumber = third.number;
                semifinals.get(0).loserNextSlot = 0;
                semifinals.get(1).loserNextMatchNumber = third.number;
                semifinals.get(1).loserNextSlot = 1;
            }
        }

        if ("DOUBLE_ELIMINATION".equals(tournament.bracketType)) {
            List<List<Tournament.TournamentMatch>> losersRounds = new ArrayList<>();
            List<Tournament.TournamentMatch> firstWinnersRound = winnersRounds.get(0);
            List<Tournament.TournamentMatch> firstLosersRound = new ArrayList<>();
            if (firstWinnersRound.size() == 1) {
                Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                match.number = number++;
                match.round = 1;
                match.stage = "LOSERS";
                match.playerBResolved = true;
                tournament.matches.add(match);
                firstLosersRound.add(match);
                firstWinnersRound.get(0).loserNextMatchNumber = match.number;
                firstWinnersRound.get(0).loserNextSlot = 0;
            } else {
                for (int i = 0; i < firstWinnersRound.size() / 2; i++) {
                    Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                    match.number = number++;
                    match.round = 1;
                    match.stage = "LOSERS";
                    tournament.matches.add(match);
                    firstLosersRound.add(match);
                    Tournament.TournamentMatch firstSource = firstWinnersRound.get(i * 2);
                    Tournament.TournamentMatch secondSource = firstWinnersRound.get(i * 2 + 1);
                    firstSource.loserNextMatchNumber = match.number;
                    firstSource.loserNextSlot = 0;
                    secondSource.loserNextMatchNumber = match.number;
                    secondSource.loserNextSlot = 1;
                }
            }
            losersRounds.add(firstLosersRound);
            int losersRoundNumber = 2;
            int winnersRoundIndex = 1;
            while (losersRoundNumber <= (winnersRounds.size() - 1) * 2) {
                List<Tournament.TournamentMatch> previousLosersRound = losersRounds.get(losersRounds.size() - 1);
                List<Tournament.TournamentMatch> nextLosersRound = new ArrayList<>();
                if (losersRoundNumber % 2 == 0) {
                    List<Tournament.TournamentMatch> droppedWinnersRound = winnersRounds.get(winnersRoundIndex++);
                    for (int i = 0; i < previousLosersRound.size(); i++) {
                        Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                        match.number = number++;
                        match.round = losersRoundNumber;
                        match.stage = "LOSERS";
                        tournament.matches.add(match);
                        nextLosersRound.add(match);
                        previousLosersRound.get(i).nextMatchNumber = match.number;
                        previousLosersRound.get(i).nextSlot = 0;
                        droppedWinnersRound.get(i).loserNextMatchNumber = match.number;
                        droppedWinnersRound.get(i).loserNextSlot = 1;
                    }
                } else {
                    for (int i = 0; i < previousLosersRound.size(); i += 2) {
                        Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                        match.number = number++;
                        match.round = losersRoundNumber;
                        match.stage = "LOSERS";
                        tournament.matches.add(match);
                        nextLosersRound.add(match);
                        previousLosersRound.get(i).nextMatchNumber = match.number;
                        previousLosersRound.get(i).nextSlot = 0;
                        previousLosersRound.get(i + 1).nextMatchNumber = match.number;
                        previousLosersRound.get(i + 1).nextSlot = 1;
                    }
                }
                losersRounds.add(nextLosersRound);
                losersRoundNumber++;
            }
            Tournament.TournamentMatch winnersFinal = winnersRounds.get(winnersRounds.size() - 1).get(0);
            Tournament.TournamentMatch losersFinal = losersRounds.get(losersRounds.size() - 1).get(0);
            Tournament.TournamentMatch grandFinal = new Tournament.TournamentMatch();
            grandFinal.number = number++;
            grandFinal.round = winnersRounds.size() + losersRounds.size();
            grandFinal.stage = "GRAND_FINAL";
            tournament.matches.add(grandFinal);
            winnersFinal.nextMatchNumber = grandFinal.number;
            winnersFinal.nextSlot = 0;
            losersFinal.nextMatchNumber = grandFinal.number;
            losersFinal.nextSlot = 1;
            if (tournament.grandFinalReset) {
                Tournament.TournamentMatch reset = new Tournament.TournamentMatch();
                reset.number = number;
                reset.round = grandFinal.round + 1;
                reset.stage = "GRAND_FINAL_RESET";
                tournament.matches.add(reset);
            }
        }
        propagateByes(tournament);
    }

    private static void generateFreeForAllPools(Tournament tournament, List<Tournament.Entrant> entrants) {
        if (tournament.eloWeighted) {
            entrants.sort(Comparator.comparingInt((Tournament.Entrant entrant) -> entrantElo(tournament, entrant))
                    .thenComparingInt(entrant -> entrant.seed));
        }
        int maxPoolSize = Math.max(2, Math.min(16, tournament.playersPerMatch));
        int poolCount = Math.max(1, (int) Math.ceil((double) entrants.size() / maxPoolSize));
        int baseSize = entrants.size() / poolCount;
        int extra = entrants.size() % poolCount;
        int cursor = 0;
        int matchNumber = 1;
        for (int pool = 1; pool <= poolCount; pool++) {
            int poolSize = baseSize + (pool <= extra ? 1 : 0);
            List<Tournament.Entrant> members = entrants.subList(cursor, cursor + poolSize);
            cursor += poolSize;
            if (members.size() == 1) {
                Tournament.TournamentMatch bye = new Tournament.TournamentMatch();
                bye.number = matchNumber++;
                bye.round = 1;
                bye.poolNumber = pool;
                bye.stage = "FREE_FOR_ALL";
                bye.playerA = members.get(0).playerId;
                bye.playerAResolved = true;
                bye.playerBResolved = true;
                bye.bye = true;
                bye.complete = true;
                bye.winner = members.get(0).playerId;
                bye.score = "Pool bye";
                tournament.matches.add(bye);
                continue;
            }

            for (int i = 0; i < members.size(); i++) {
                for (int j = i + 1; j < members.size(); j++) {
                    Tournament.TournamentMatch match = new Tournament.TournamentMatch();
                    match.number = matchNumber++;
                    match.round = 1;
                    match.poolNumber = pool;
                    match.stage = "FREE_FOR_ALL";
                    match.playerA = members.get(i).playerId;
                    match.playerB = members.get(j).playerId;
                    match.playerAResolved = true;
                    match.playerBResolved = true;
                    tournament.matches.add(match);
                }
            }
        }
        if (tournament.eloWeighted) {
            tournament.matches.sort(Comparator.comparingInt((Tournament.TournamentMatch match) -> match.poolNumber)
                    .thenComparingInt(match -> match.bye ? -1 : eloDistance(tournament, match.playerA, match.playerB))
                    .thenComparingInt(match -> match.number));
            renumberMatches(tournament.matches);
        }
    }

    private static int totalSwissRounds(Tournament tournament) {
        if (tournament.swissRounds > 0) return tournament.swissRounds;
        return Math.max(1, (int) Math.ceil(Math.log(Math.max(2, tournament.entrants.size())) / Math.log(2)));
    }

    private static void generateSwissRound(Tournament tournament, int round) {
        List<Tournament.Entrant> ordered = new ArrayList<>(tournament.entrants);
        ordered.sort(Comparator.comparingInt((Tournament.Entrant e) -> e.points).reversed()
                .thenComparing(Comparator.comparingInt((Tournament.Entrant e) -> e.wins).reversed())
                .thenComparingInt(e -> e.losses)
                .thenComparingInt(e -> e.seed));
        if (ordered.size() % 2 == 1) {
            Tournament.Entrant bye = ordered.stream()
                    .filter(e -> tournament.matches.stream().noneMatch(m -> "SWISS".equals(m.stage)
                            && m.bye && e.playerId.equals(m.playerA)))
                    .min(Comparator.comparingInt((Tournament.Entrant e) -> e.points)
                            .thenComparingInt(e -> e.wins)
                            .thenComparing(Comparator.comparingInt((Tournament.Entrant e) -> e.seed).reversed()))
                    .orElse(ordered.get(ordered.size() - 1));
            ordered.remove(bye);
            Tournament.TournamentMatch byeMatch = new Tournament.TournamentMatch();
            byeMatch.number = nextMatchNumber(tournament);
            byeMatch.round = round;
            byeMatch.stage = "SWISS";
            byeMatch.playerA = bye.playerId;
            byeMatch.playerAResolved = true;
            byeMatch.playerBResolved = true;
            byeMatch.bye = true;
            byeMatch.complete = true;
            byeMatch.winner = bye.playerId;
            byeMatch.score = "Swiss bye";
            tournament.matches.add(byeMatch);
            bye.wins++;
            bye.points += tournament.pointsWin;
            bye.result = "Swiss bye in round " + round;
        }
        while (ordered.size() >= 2) {
            Tournament.Entrant first = ordered.remove(0);
            int opponentIndex = -1;
            if (tournament.eloWeighted) {
                int firstRating = entrantElo(tournament, first);
                int bestPointsGap = Integer.MAX_VALUE;
                int bestRatingGap = Integer.MAX_VALUE;
                for (int i = 0; i < ordered.size(); i++) {
                    Tournament.Entrant candidate = ordered.get(i);
                    if (havePlayed(tournament, first.playerId, candidate.playerId)) continue;
                    int pointsGap = Math.abs(first.points - candidate.points);
                    int ratingGap = Math.abs(firstRating - entrantElo(tournament, candidate));
                    if (pointsGap < bestPointsGap || (pointsGap == bestPointsGap && ratingGap < bestRatingGap)) {
                        bestPointsGap = pointsGap;
                        bestRatingGap = ratingGap;
                        opponentIndex = i;
                    }
                }

                if (opponentIndex < 0 && !ordered.isEmpty()) {
                    for (int i = 0; i < ordered.size(); i++) {
                        Tournament.Entrant candidate = ordered.get(i);
                        int pointsGap = Math.abs(first.points - candidate.points);
                        int ratingGap = Math.abs(firstRating - entrantElo(tournament, candidate));
                        if (pointsGap < bestPointsGap || (pointsGap == bestPointsGap && ratingGap < bestRatingGap)) {
                            bestPointsGap = pointsGap;
                            bestRatingGap = ratingGap;
                            opponentIndex = i;
                        }
                    }
                }
            } else {
                for (int i = 0; i < ordered.size(); i++) {
                    if (!havePlayed(tournament, first.playerId, ordered.get(i).playerId)) {
                        opponentIndex = i;
                        break;
                    }
                }
            }
            if (opponentIndex < 0) opponentIndex = 0;
            Tournament.Entrant second = ordered.remove(opponentIndex);
            Tournament.TournamentMatch match = new Tournament.TournamentMatch();
            match.number = nextMatchNumber(tournament);
            match.round = round;
            match.stage = "SWISS";
            match.playerA = first.playerId;
            match.playerB = second.playerId;
            match.playerAResolved = true;
            match.playerBResolved = true;
            tournament.matches.add(match);
        }
    }

    private static int entrantElo(Tournament tournament, Tournament.Entrant entrant) {
        return entrant == null ? EloManager.DEFAULT_RATING
                : EloManager.rating(entrant.playerId, tournament.format);
    }

    private static int eloDistance(Tournament tournament, UUID first, UUID second) {
        return Math.abs(EloManager.rating(first, tournament.format) - EloManager.rating(second, tournament.format));
    }

    private static void renumberMatches(List<Tournament.TournamentMatch> matches) {
        for (int i = 0; i < matches.size(); i++) {
            matches.get(i).number = i + 1;
        }
    }

    private static boolean havePlayed(Tournament tournament, UUID first, UUID second) {
        return tournament.matches.stream().anyMatch(match -> "SWISS".equals(match.stage)
                && ((first.equals(match.playerA) && second.equals(match.playerB))
                || (first.equals(match.playerB) && second.equals(match.playerA))));
    }

    private static int nextMatchNumber(Tournament tournament) {
        return tournament.matches.stream().mapToInt(match -> match.number).max().orElse(0) + 1;
    }

    private static boolean advanceSwissRoundIfReady(Tournament tournament) {
        int currentRound = tournament.matches.stream().filter(match -> "SWISS".equals(match.stage))
                .mapToInt(match -> match.round).max().orElse(0);
        if (currentRound <= 0) return false;
        List<Tournament.TournamentMatch> currentMatches = tournament.matches.stream()
                .filter(match -> "SWISS".equals(match.stage) && match.round == currentRound).toList();
        if (currentMatches.isEmpty() || currentMatches.stream().anyMatch(match -> !match.complete)) return false;
        if (currentRound >= totalSwissRounds(tournament)) {
            finishAutomatically(tournament);
        } else {
            generateSwissRound(tournament, currentRound + 1);
        }
        return true;
    }

    private static List<Integer> seedPositions(int size) {
        List<Integer> positions = new ArrayList<>(List.of(1, 2));
        int currentSize = 2;
        while (currentSize < size) {
            int nextSize = currentSize * 2;
            List<Integer> expanded = new ArrayList<>(nextSize);
            for (int seed : positions) {
                expanded.add(seed);
                expanded.add(nextSize + 1 - seed);
            }
            positions = expanded;
            currentSize = nextSize;
        }
        return positions;
    }

    private static void propagateByes(Tournament tournament) {
        boolean changed;
        do {
            changed = false;
            for (Tournament.TournamentMatch match : tournament.matches) {
                if (match.complete) {
                    if (!match.advanced) {
                        advanceWinnerFeed(tournament, match);
                        changed = true;
                    }
                    if (("DOUBLE_ELIMINATION".equals(tournament.bracketType)
                            || ("SINGLE_ELIMINATION".equals(tournament.bracketType) && tournament.thirdPlaceMatch))
                            && "WINNERS".equals(match.stage) && match.loserNextMatchNumber > 0 && !match.loserAdvanced) {
                        advanceLoserFeed(tournament, match);
                        changed = true;
                    }
                }
            }
            for (Tournament.TournamentMatch match : tournament.matches) {
                if (!match.complete && !match.started && match.playerAResolved && match.playerBResolved
                        && (match.playerA == null || match.playerB == null)) {
                    match.bye = true;
                    match.complete = true;
                    match.winner = match.playerA == null ? match.playerB : match.playerA;
                    match.started = false;
                    changed = true;
                }
            }
        } while (changed);
    }

    private static void advanceWinnerFeed(Tournament tournament, Tournament.TournamentMatch match) {
        if (match.advanced) {
            return;
        }
        Tournament.TournamentMatch next = tournament.matches.stream()
                .filter(candidate -> candidate.number == match.nextMatchNumber && match.nextMatchNumber > 0)
                .findFirst().orElse(null);
        if (next != null) {
            setSlot(next, match.nextSlot, match.winner);
        }
        match.advanced = true;
    }

    private static void advanceLoserFeed(Tournament tournament, Tournament.TournamentMatch match) {
        if (match.loserAdvanced) {
            return;
        }
        Tournament.TournamentMatch next = tournament.matches.stream()
                .filter(candidate -> candidate.number == match.loserNextMatchNumber && match.loserNextMatchNumber > 0)
                .findFirst().orElse(null);
        if (next != null) {
            UUID loser = match.playerA == null || match.playerB == null ? null
                    : (match.winner == null ? null : match.winner.equals(match.playerA) ? match.playerB : match.playerA);
            setSlot(next, match.loserNextSlot, loser);
        }
        match.loserAdvanced = true;
    }

    private static void setSlot(Tournament.TournamentMatch match, int slot, UUID playerId) {
        if (slot == 0) {
            match.playerA = playerId;
            match.playerAResolved = true;
        } else if (slot == 1) {
            match.playerB = playerId;
            match.playerBResolved = true;
        }
    }

    private static void handleGrandFinal(Tournament tournament, Tournament.TournamentMatch match, UUID winnerId) {
        Tournament.TournamentMatch reset = tournament.matches.stream()
                .filter(candidate -> "GRAND_FINAL_RESET".equals(candidate.stage)).findFirst().orElse(null);
        boolean winnersBracketChampionWon = winnerId.equals(match.playerA);
        if (reset == null) {
            return;
        }
        if (winnersBracketChampionWon) {
            reset.bye = true;
            reset.complete = true;
            reset.winner = winnerId;
            reset.playerA = match.playerA;
            reset.playerB = match.playerB;
            reset.playerAResolved = true;
            reset.playerBResolved = true;
        } else {
            reset.playerA = match.playerA;
            reset.playerB = match.playerB;
            reset.playerAResolved = true;
            reset.playerBResolved = true;
            reset.bye = false;
            reset.complete = false;
        }
    }

    private static void save() {
        if (path == null) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(new TournamentStore(new ArrayList<>(TOURNAMENTS.values()))));
        } catch (IOException exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not save tournament data: {}", exception.getMessage());
        }
    }

    private record TournamentStore(List<Tournament> tournaments) {
    }
}
