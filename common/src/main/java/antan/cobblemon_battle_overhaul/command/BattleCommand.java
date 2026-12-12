package antan.cobblemon_battle_overhaul.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.battle.BattleLauncher;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import antan.cobblemon_battle_overhaul.tournament.TournamentItems;
import antan.cobblemon_battle_overhaul.network.InvitationPayload;
import antan.cobblemon_battle_overhaul.network.OpenChallengePayload;
import antan.cobblemon_battle_overhaul.network.ServerReceivers;
import antan.cobblemon_battle_overhaul.network.TeamPreviewPayload;
import antan.cobblemon_battle_overhaul.preview.PreviewData;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import java.util.List;
import antan.cobblemon_battle_overhaul.platform.Services;
import antan.cobblemon_battle_overhaul.preset.PresetManager;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.RuleSummary;
import java.util.UUID;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.EntityArgument;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import antan.cobblemon_battle_overhaul.queue.QueueManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class BattleCommand {
    private BattleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("battle")
                        .then(Commands.literal("challenge")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BattleCommand::challenge)))
                        .then(Commands.literal("accept")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BattleCommand::accept)))
                        .then(Commands.literal("decline")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BattleCommand::decline)))
                        .then(Commands.literal("rematch")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BattleCommand::rematch)))
                        .then(Commands.literal("cancel").executes(BattleCommand::cancel))
                        .then(Commands.literal("queue")
                                .then(Commands.literal("join")
                                        .then(Commands.argument("preset", StringArgumentType.greedyString())
                                                .suggests((context, builder) -> SharedSuggestionProvider
                                                        .suggest(QueueManager.poolNames(), builder))
                                                .executes(BattleCommand::queueJoin)))
                                .then(Commands.literal("leave").executes(BattleCommand::queueLeave))
                                .then(Commands.literal("status").executes(BattleCommand::queueStatus)))
                        .then(Commands.literal("resume").executes(BattleCommand::resume))
                        .then(Commands.literal("settings").executes(BattleCommand::settings))
                        .then(Commands.literal("presets").executes(BattleCommand::presets))
                        .then(Commands.literal("rules").executes(BattleCommand::rules))
                        .then(Commands.literal("elo")
                                .executes(BattleCommand::eloSelf)
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(BattleCommand::eloOther)))
                        .then(Commands.literal("test")
                                .then(Commands.literal("menu").executes(BattleCommand::testMenu))
                                .then(Commands.literal("invite").executes(BattleCommand::testInvite))
                                .then(Commands.literal("preview").executes(BattleCommand::testPreview)))
                        .then(Commands.literal("tournament")
                                .then(Commands.literal("create")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("name", StringArgumentType.word())
                                                        .then(Commands.argument("format", StringArgumentType.word())
                                                                .executes(BattleCommand::tournamentCreate)))))
                                .then(Commands.literal("configure")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("bracket", StringArgumentType.word())
                                                        .then(Commands.argument("seeding", StringArgumentType.word())
                                                                .then(Commands.argument("bestOf", IntegerArgumentType.integer(1, 9))
                                                                        .then(Commands.argument("thirdPlace", BoolArgumentType.bool())
                                                                                .then(Commands.argument("grandFinalReset", BoolArgumentType.bool())
                                                                                        .then(Commands.argument("swissRounds", IntegerArgumentType.integer(1, 20))
                                                                                                .then(Commands.argument("roundRobinLegs", IntegerArgumentType.integer(1, 4))
                                                                                                        .executes(BattleCommand::tournamentConfigure))))))))))
                                .then(Commands.literal("rules")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("preset", StringArgumentType.word())
                                                        .executes(BattleCommand::tournamentRules))))
                                .then(Commands.literal("start")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word()).executes(BattleCommand::tournamentStart)))
                                .then(Commands.literal("finish")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word()).executes(BattleCommand::tournamentFinish)))
                                .then(Commands.literal("cancel")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word()).executes(BattleCommand::tournamentCancel)))
                                .then(Commands.literal("delete")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word()).executes(BattleCommand::tournamentDelete)))
                                .then(Commands.literal("signup")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.literal("open").executes(ctx -> tournamentSignup(ctx, true)))
                                                .then(Commands.literal("close").executes(ctx -> tournamentSignup(ctx, false)))))
                                .then(Commands.literal("seed")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("player", StringArgumentType.word())
                                                        .then(Commands.argument("seed", IntegerArgumentType.integer(1))
                                                                .executes(BattleCommand::tournamentSeed)))))
                                .then(Commands.literal("match")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("match", IntegerArgumentType.integer(1))
                                                        .then(Commands.argument("playerA", StringArgumentType.word())
                                                                .then(Commands.argument("playerB", StringArgumentType.word())
                                                                        .executes(BattleCommand::tournamentMatch))))))
                                .then(Commands.literal("winner")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("match", IntegerArgumentType.integer(1))
                                                        .then(Commands.argument("player", StringArgumentType.word())
                                                                .executes(BattleCommand::tournamentWinner)))))
                                .then(Commands.literal("draw")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("match", IntegerArgumentType.integer(1))
                                                        .executes(BattleCommand::tournamentDraw))))
                                .then(Commands.literal("give")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("player", EntityArgument.player()).executes(BattleCommand::tournamentGive)))
                                .then(Commands.literal("give-creator")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("player", EntityArgument.player()).executes(BattleCommand::tournamentGiveCreator)))
                                .then(Commands.literal("give-info")
                                        .requires(source -> source.hasPermission(ConfigManager.get().permissions.admin))
                                        .then(Commands.argument("player", EntityArgument.player()).executes(BattleCommand::giveInformationViewer)))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    TournamentManager.open(player, "ACTIVE", "", "");
                                    return 1;
                                }))
                        .then(Commands.literal("reload")
                                .requires(source -> source.hasPermission(ConfigManager.get().reloadPermissionLevel))
                                .executes(BattleCommand::reload)));
    }

    private static int challenge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer from = context.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        ChallengeManager.openConfig(from, target);
        return 1;
    }

    private static int accept(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        UUID from = EntityArgument.getPlayer(context, "player").getUUID();
        ChallengeManager.accept(player, from);
        return 1;
    }

    private static int decline(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        UUID from = EntityArgument.getPlayer(context, "player").getUUID();
        ChallengeManager.decline(player, from);
        return 1;
    }

    private static int rematch(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerPlayer other = EntityArgument.getPlayer(context, "player");
        ChallengeManager.rematch(player, other);
        return 1;
    }

    private static int queueJoin(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        QueueManager.join(context.getSource().getPlayerOrException(), StringArgumentType.getString(context, "preset"));
        return 1;
    }

    private static int queueLeave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        QueueManager.leave(context.getSource().getPlayerOrException());
        return 1;
    }

    private static int queueStatus(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        QueueManager.status(context.getSource().getPlayerOrException());
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ChallengeManager.cancel(context.getSource().getPlayerOrException());
        return 1;
    }

    private static int resume(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!BattleLauncher.resume(player)) {
            player.sendSystemMessage(Component.literal("You do not have an active Battle Overhaul battle to resume.")
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        return 1;
    }

    private static int settings(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ChallengeContext challengeContext = ChallengeContext.build(player, PresetManager.defaultFor(player.getUUID()));
        Services.NETWORK_SERVER.send(player, new OpenChallengePayload(1, player.getUUID(),
                player.getName().getString(), "default", challengeContext.toJson()));
        return 1;
    }

    private static int eloSelf(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        sendEloRatings(player, player);
        return 1;
    }

    private static int eloOther(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer viewer = context.getSource().getPlayerOrException();
        sendEloRatings(viewer, EntityArgument.getPlayer(context, "player"));
        return 1;
    }

    private static void sendEloRatings(ServerPlayer viewer, ServerPlayer target) {
        viewer.sendSystemMessage(Component.literal("Elo ratings for " + target.getName().getString())
                .withStyle(ChatFormatting.GOLD));
        viewer.sendSystemMessage(Component.literal("Global Elo: " + EloManager.globalRating(target.getUUID()))
                .withStyle(ChatFormatting.GOLD));
        for (String pool : EloManager.availablePools(target.getUUID())) {
            int rating = EloManager.rating(target.getUUID(), pool);
            viewer.sendSystemMessage(Component.literal(EloManager.poolLabel(pool) + ": " + rating)
                    .withStyle(ChatFormatting.GRAY));
        }
        viewer.sendSystemMessage(Component.literal("Ratings start at 1000 and cannot fall below 1000.")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static int presets(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerReceivers.sendList(context.getSource().getPlayerOrException(), true);
        return 1;
    }

    private static int testMenu(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ChallengeContext challengeContext = ChallengeContext.build(player, PresetManager.defaultFor(player.getUUID()));
        if (challengeContext.formats.isEmpty()) {
            ChallengeManager.error(player, "No battle formats are available.");
            return 0;
        }
        Services.NETWORK_SERVER.send(player, new OpenChallengePayload(0, player.getUUID(), "Test Dummy", "",
                challengeContext.toJson()));
        return 1;
    }

    private static int testInvite(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        BattleSettings settings = PresetManager.defaultFor(player.getUUID());
        ChallengeContext challengeContext = ChallengeContext.build(player, settings);
        Services.NETWORK_SERVER.send(player, new InvitationPayload(player.getUUID(), "Test Dummy",
                SettingsJson.toJson(settings), ConfigManager.get().invitationExpirySeconds, challengeContext.toJson(), true));
        return 1;
    }

    private static int testPreview(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        PreviewData data = new PreviewData();
        data.opponentName = "Test Dummy";
        data.pick = 3;
        data.timeoutSeconds = ConfigManager.get().previewTimeoutSeconds;
        String[] species = {"charizard", "blastoise", "venusaur", "pikachu", "gengar", "dragonite"};
        int[] dexNumbers = {6, 9, 3, 25, 94, 149};
        String[] types = {"fire", "water", "grass", "electric", "ghost", "dragon"};
        for (int i = 0; i < species.length; i++) {
            PreviewEntry own = new PreviewEntry();
            own.id = UUID.randomUUID().toString();
            own.species = species[i];
            own.dex = dexNumbers[i];
            own.level = 50 + i;
            own.types = List.of(types[i]);
            own.item = i % 2 == 0 ? "leftovers" : "";
            own.ability = "pressure";
            data.own.add(own);
            PreviewEntry other = new PreviewEntry();
            other.species = species[species.length - 1 - i];
            other.dex = dexNumbers[species.length - 1 - i];
            other.level = 50 + i;
            other.types = List.of(types[species.length - 1 - i]);
            data.opponent.add(other);
        }
        Services.NETWORK_SERVER.send(player, new TeamPreviewPayload(data.toJson()));
        return 1;
    }

    private static int tournamentCreate(CommandContext<CommandSourceStack> context) {
        String error = TournamentManager.create(StringArgumentType.getString(context, "id"),
                StringArgumentType.getString(context, "name"), StringArgumentType.getString(context, "format"));
        return tournamentResult(context, error, "Tournament created.");
    }

    private static int tournamentConfigure(CommandContext<CommandSourceStack> context) {
        String error = TournamentManager.configure(StringArgumentType.getString(context, "id"),
                StringArgumentType.getString(context, "bracket"), StringArgumentType.getString(context, "seeding"),
                IntegerArgumentType.getInteger(context, "bestOf"), BoolArgumentType.getBool(context, "thirdPlace"),
                BoolArgumentType.getBool(context, "grandFinalReset"), IntegerArgumentType.getInteger(context, "swissRounds"),
                IntegerArgumentType.getInteger(context, "roundRobinLegs"));
        return tournamentResult(context, error, "Tournament bracket settings updated.");
    }

    private static int tournamentRules(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.applyRulesPreset(StringArgumentType.getString(context, "id"),
                StringArgumentType.getString(context, "preset")), "Tournament rules updated.");
    }

    private static int tournamentStart(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.start(StringArgumentType.getString(context, "id")), "Tournament started.");
    }

    private static int tournamentFinish(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.finish(StringArgumentType.getString(context, "id")), "Tournament finished.");
    }

    private static int tournamentCancel(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.cancel(StringArgumentType.getString(context, "id"),
                context.getSource().getServer()), "Tournament cancelled. Entrant team locks were released.");
    }

    private static int tournamentDelete(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.delete(StringArgumentType.getString(context, "id")), "Tournament deleted.");
    }

    private static int tournamentSignup(CommandContext<CommandSourceStack> context, boolean open) {
        return tournamentResult(context, TournamentManager.setSignup(StringArgumentType.getString(context, "id"), open),
                open ? "Tournament signups opened." : "Tournament signups closed.");
    }

    private static int tournamentSeed(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.setSeed(StringArgumentType.getString(context, "id"),
                StringArgumentType.getString(context, "player"), IntegerArgumentType.getInteger(context, "seed")),
                "Tournament seed updated.");
    }

    private static int tournamentMatch(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.setMatch(StringArgumentType.getString(context, "id"),
                IntegerArgumentType.getInteger(context, "match"), StringArgumentType.getString(context, "playerA"),
                StringArgumentType.getString(context, "playerB")), "Tournament match updated.");
    }

    private static int tournamentWinner(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.setWinner(StringArgumentType.getString(context, "id"),
                IntegerArgumentType.getInteger(context, "match"), StringArgumentType.getString(context, "player"),
                context.getSource().getServer()),
                "Tournament match result recorded.");
    }

    private static int tournamentDraw(CommandContext<CommandSourceStack> context) {
        return tournamentResult(context, TournamentManager.setDraw(StringArgumentType.getString(context, "id"),
                IntegerArgumentType.getInteger(context, "match"), context.getSource().getServer()),
                "Tournament draw recorded.");
    }

    private static int tournamentGive(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (!target.getInventory().add(new ItemStack(TournamentItems.TOURNAMENT_DISPLAY.get()))) {
            target.drop(new ItemStack(TournamentItems.TOURNAMENT_DISPLAY.get()), false);
        }
        context.getSource().sendSuccess(() -> Component.literal("Tournament Display given to " + target.getName().getString() + "."), true);
        return 1;
    }

    private static int tournamentGiveCreator(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (!target.getInventory().add(new ItemStack(TournamentItems.TOURNAMENT_CREATOR.get()))) {
            target.drop(new ItemStack(TournamentItems.TOURNAMENT_CREATOR.get()), false);
        }
        context.getSource().sendSuccess(() -> Component.literal("Tournament Creator given to " + target.getName().getString() + "."), true);
        return 1;
    }

    private static int giveInformationViewer(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (!target.getInventory().add(new ItemStack(TournamentItems.BATTLE_INFORMATION_VIEWER.get()))) {
            target.drop(new ItemStack(TournamentItems.BATTLE_INFORMATION_VIEWER.get()), false);
        }
        context.getSource().sendSuccess(() -> Component.literal("Battle Information Viewer given to "
                + target.getName().getString() + "."), true);
        return 1;
    }

    private static int tournamentResult(CommandContext<CommandSourceStack> context, String error, String success) {
        if (error != null) {
            context.getSource().sendFailure(Component.literal(error));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(success).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int rules(CommandContext<CommandSourceStack> context) {
        BattleSettings defaults = ConfigManager.get().defaultSettings;
        context.getSource().sendSuccess(() -> Component.literal("Server default battle rules:").withStyle(ChatFormatting.GOLD), false);
        for (String line : RuleSummary.lines(defaults)) {
            context.getSource().sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        boolean ok = ConfigManager.load();
        if (ok) {
            context.getSource().sendSuccess(() -> Component.literal("Battle configuration reloaded.").withStyle(ChatFormatting.GREEN), true);
            return 1;
        }
        context.getSource().sendFailure(Component.literal("Configuration is invalid; defaults are in use and the file was left untouched."));
        return 0;
    }
}
