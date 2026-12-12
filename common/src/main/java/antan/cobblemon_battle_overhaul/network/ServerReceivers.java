package antan.cobblemon_battle_overhaul.network;

import antan.cobblemon_battle_overhaul.battle.BattleRuntime;
import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.information.BattleInformationManager;
import antan.cobblemon_battle_overhaul.challenge.ChallengeManager;
import antan.cobblemon_battle_overhaul.queue.QueueManager;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.preset.PresetManager;
import antan.cobblemon_battle_overhaul.preview.TeamPreviewManager;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.rules.SettingsValidator;
import antan.cobblemon_battle_overhaul.tournament.TournamentManager;
import java.util.List;
import antan.cobblemon_battle_overhaul.platform.Services;
import net.minecraft.server.level.ServerPlayer;

public final class ServerReceivers {
    private ServerReceivers() {
    }

    public static void register() {
        PayloadRouter.onServer(ChallengeSubmitPayload.class, ChallengeSubmitPayload.ID, (payload, player) -> {
            BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
            if (settings == null) {
                ChallengeManager.error(player, "Invalid battle settings.");
                return;
            }
            ChallengeManager.send(player, payload.target(), settings);
        });

        PayloadRouter.onServer(ChallengeResponsePayload.class, ChallengeResponsePayload.ID, (payload, player) -> {
            switch (payload.action()) {
                case ChallengeResponsePayload.ACCEPT -> ChallengeManager.accept(player, payload.challenger());
                case ChallengeResponsePayload.DECLINE -> ChallengeManager.decline(player, payload.challenger());
                case ChallengeResponsePayload.COUNTER -> {
                    BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
                    if (settings == null) {
                        ChallengeManager.error(player, "Invalid battle settings.");
                    } else {
                        ChallengeManager.counter(player, payload.challenger(), settings);
                    }
                }
                default -> ChallengeManager.error(player, "Unknown response.");
            }
        });

        PayloadRouter.onServer(OpenChallengeRequestPayload.class, OpenChallengeRequestPayload.ID, (payload, player) -> {
            ServerPlayer target = player.getServer().getPlayerList().getPlayer(payload.target());
            if (target == null) {
                ChallengeManager.error(player, "That player is not online.");
                return;
            }
            ChallengeManager.openConfig(player, target);
        });

        PayloadRouter.onServer(TeamSelectionPayload.class, TeamSelectionPayload.ID,
                (payload, player) -> TeamPreviewManager.submit(player, payload.order()));

        PayloadRouter.onServer(TournamentActionPayload.class, TournamentActionPayload.ID,
                (payload, player) -> TournamentManager.action(player, payload.action(),
                        payload.tournamentId(), payload.argument()));

        PayloadRouter.onServer(TournamentCreatePayload.class, TournamentCreatePayload.ID,
                (payload, player) -> TournamentManager.createFromDraft(player, payload.draftJson()));

        PayloadRouter.onServer(BattleInformationRequestPayload.class, BattleInformationRequestPayload.ID,
                (payload, player) -> BattleInformationManager.request(player, payload.tab(),
                        payload.leaderboard(), payload.page()));

        PayloadRouter.onServer(RandomQueueActionPayload.class, RandomQueueActionPayload.ID, (payload, player) -> {
            switch (payload.action()) {
                case RandomQueueActionPayload.JOIN -> QueueManager.join(player, payload.pool());
                case RandomQueueActionPayload.LEAVE -> QueueManager.leave(player);
                default -> QueueManager.status(player);
            }
        });

        PayloadRouter.onServer(PresetActionPayload.class, PresetActionPayload.ID, (payload, player) -> {
            switch (payload.action()) {
                case PresetActionPayload.SAVE -> save(player, payload);
                case PresetActionPayload.SAVE_SERVER -> saveServerPreset(player, payload);
                case PresetActionPayload.CREATE_SERVER -> createServerPreset(player, payload);
                case PresetActionPayload.DELETE -> {
                    if (!PresetManager.delete(player.getUUID(), payload.name())) {
                        ChallengeManager.error(player, "Preset not found.");
                    }
                    sendList(player, false);
                }
                case PresetActionPayload.DELETE_SERVER -> deleteServerPreset(player, payload);
                default -> sendList(player, true);
            }
        });
    }

    private static void createServerPreset(ServerPlayer player, PresetActionPayload payload) {
        if (!player.hasPermissions(2)) {
            ChallengeManager.error(player, "Only server administrators can create server presets.");
            return;
        }
        BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
        if (settings == null) {
            ChallengeManager.error(player, "Invalid battle settings.");
            return;
        }
        List<String> errors = SettingsValidator.validate(settings, ConfigManager.get(),
                BattleRuntime.backend().capabilities());
        if (!errors.isEmpty()) {
            for (String message : errors) ChallengeManager.error(player, "- " + message);
            return;
        }
        String problem = PresetManager.createServer(payload.name(), settings);
        if (problem != null) {
            ChallengeManager.error(player, problem);
            return;
        }
        ChallengeManager.info(player, "Server preset published for everyone.");
        for (ServerPlayer online : player.getServer().getPlayerList().getPlayers()) {
            sendList(online, false);
        }
    }

    private static void saveServerPreset(ServerPlayer player, PresetActionPayload payload) {
        if (!player.hasPermissions(2)) {
            ChallengeManager.error(player, "Only server administrators can modify server presets.");
            return;
        }
        BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
        if (settings == null || !ConfigManager.get().serverPresets.containsKey(payload.name())) {
            ChallengeManager.error(player, "Preset not found or invalid battle settings.");
            return;
        }
        List<String> errors = SettingsValidator.validate(settings, ConfigManager.get(),
                BattleRuntime.backend().capabilities());
        if (!errors.isEmpty()) {
            for (String message : errors) ChallengeManager.error(player, "- " + message);
            return;
        }
        if (!PresetManager.updateServer(payload.name(), settings)) {
            ChallengeManager.error(player, "Could not save the server preset.");
            return;
        }
        ChallengeManager.info(player, "Server preset rules updated.");
        for (ServerPlayer online : player.getServer().getPlayerList().getPlayers()) {
            sendList(online, false);
        }
    }

    private static void deleteServerPreset(ServerPlayer player, PresetActionPayload payload) {
        if (!player.hasPermissions(2)) {
            ChallengeManager.error(player, "Only server administrators can delete server presets.");
            sendList(player, false);
            return;
        }
        if (!PresetManager.deleteServer(payload.name())) {
            ChallengeManager.error(player, "Server preset not found or could not be deleted.");
            sendList(player, false);
            return;
        }
        ChallengeManager.info(player, "Server preset deleted for everyone.");
        for (ServerPlayer online : player.getServer().getPlayerList().getPlayers()) {
            sendList(online, false);
        }
    }

    private static void save(ServerPlayer player, PresetActionPayload payload) {
        BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
        if (settings == null) {
            ChallengeManager.error(player, "Invalid battle settings.");
            return;
        }
        List<String> errors = SettingsValidator.validate(settings, ConfigManager.get(),
                BattleRuntime.backend().capabilities());
        if (!errors.isEmpty()) {
            for (String message : errors) {
                ChallengeManager.error(player, "- " + message);
            }
            return;
        }
        String problem = PresetManager.save(player.getUUID(), payload.name(), settings);
        if (problem != null) {
            ChallengeManager.error(player, problem);
            return;
        }
        ChallengeManager.info(player, "Preset saved.");
        sendList(player, false);
    }

    public static void sendList(ServerPlayer player, boolean open) {
        ChallengeContext context = ChallengeContext.build(player, PresetManager.defaultFor(player.getUUID()));
        Services.NETWORK_SERVER.send(player, new PresetListPayload(open, context.toJson()));
    }
}
