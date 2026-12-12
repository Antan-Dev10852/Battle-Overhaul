package antan.cobblemon_battle_overhaul.client;

import antan.cobblemon_battle_overhaul.challenge.ChallengeContext;
import antan.cobblemon_battle_overhaul.information.BattleInformationView;
import antan.cobblemon_battle_overhaul.network.BattleInformationPayload;
import antan.cobblemon_battle_overhaul.network.InvitationPayload;
import antan.cobblemon_battle_overhaul.network.OpenChallengePayload;
import antan.cobblemon_battle_overhaul.network.PayloadRouter;
import antan.cobblemon_battle_overhaul.network.PresetListPayload;
import antan.cobblemon_battle_overhaul.network.TeamPreviewPayload;
import antan.cobblemon_battle_overhaul.network.TournamentAdminOpenPayload;
import antan.cobblemon_battle_overhaul.network.TournamentViewPayload;
import antan.cobblemon_battle_overhaul.preview.PreviewData;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.SettingsJson;
import antan.cobblemon_battle_overhaul.screen.BattleInformationScreen;
import antan.cobblemon_battle_overhaul.screen.ChallengeConfigScreen;
import antan.cobblemon_battle_overhaul.screen.InvitationScreen;
import antan.cobblemon_battle_overhaul.screen.PresetsScreen;
import antan.cobblemon_battle_overhaul.screen.TeamPreviewScreen;
import antan.cobblemon_battle_overhaul.screen.TournamentBuilderScreen;
import antan.cobblemon_battle_overhaul.screen.TournamentScreen;
import antan.cobblemon_battle_overhaul.tournament.TournamentAdminView;
import antan.cobblemon_battle_overhaul.tournament.TournamentView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CobblemonBattleOverhaulClient {
    private static boolean initialized;

    private CobblemonBattleOverhaulClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        PayloadRouter.onClient(OpenChallengePayload.class, OpenChallengePayload.ID, payload -> {
            ChallengeContext challengeContext = ChallengeContext.fromJson(payload.contextJson());
            if (challengeContext == null) {
                return;
            }
            ChallengeConfigScreen.Mode mode = payload.mode() == 1
                    ? ChallengeConfigScreen.Mode.PRESET
                    : ChallengeConfigScreen.Mode.CHALLENGE;
            Minecraft.getInstance().setScreen(new ChallengeConfigScreen(mode, payload.target(), payload.targetName(),
                    payload.presetName(), challengeContext));
        });

        PayloadRouter.onClient(InvitationPayload.class, InvitationPayload.ID, payload -> {
            ChallengeContext challengeContext = ChallengeContext.fromJson(payload.contextJson());
            BattleSettings settings = SettingsJson.fromJson(payload.settingsJson());
            if (challengeContext == null || settings == null) {
                return;
            }
            Minecraft client = Minecraft.getInstance();
            if (payload.openScreen()) {
                long expires = System.currentTimeMillis() + payload.secondsLeft() * 1000L;
                client.execute(() -> client.setScreen(new InvitationScreen(payload.challenger(),
                        payload.challengerName(), settings, expires, challengeContext)));
            } else {
                client.execute(() -> {
                    if (client.player != null) {
                        client.player.displayClientMessage(Component.literal(payload.challengerName()
                                + " challenged you. Use the Battle option in the Cobblemon wheel on them to accept, decline, or counteroffer.")
                                .withStyle(ChatFormatting.GOLD), false);
                    }
                });
            }
        });

        PayloadRouter.onClient(TeamPreviewPayload.class, TeamPreviewPayload.ID, payload -> {
            PreviewData data = PreviewData.fromJson(payload.json());
            if (data != null) {
                Minecraft.getInstance().setScreen(new TeamPreviewScreen(data));
            }
        });

        PayloadRouter.onClient(TournamentAdminOpenPayload.class, TournamentAdminOpenPayload.ID, payload -> {
            ChallengeContext challengeContext = ChallengeContext.fromJson(payload.contextJson());
            TournamentAdminView adminView = TournamentAdminView.fromJson(payload.adminJson());
            if (challengeContext != null && adminView != null) {
                Minecraft.getInstance().setScreen(new TournamentBuilderScreen(challengeContext, adminView));
            }
        });

        PayloadRouter.onClient(BattleInformationPayload.class, BattleInformationPayload.ID, payload -> {
            BattleInformationView view = BattleInformationView.fromJson(payload.json());
            if (view != null) {
                Minecraft client = Minecraft.getInstance();
                if (client.screen instanceof BattleInformationScreen screen) {
                    screen.updateView(view);
                } else {
                    client.setScreen(new BattleInformationScreen(view));
                }
            }
        });

        PayloadRouter.onClient(TournamentViewPayload.class, TournamentViewPayload.ID, payload -> {
            TournamentView view = TournamentView.fromJson(payload.json());
            if (view != null) {
                Minecraft client = Minecraft.getInstance();
                if (client.screen instanceof TournamentScreen screen) {
                    screen.updateView(view);
                } else {
                    client.setScreen(new TournamentScreen(view));
                }
            }
        });

        PayloadRouter.onClient(PresetListPayload.class, PresetListPayload.ID, payload -> {
            ChallengeContext challengeContext = ChallengeContext.fromJson(payload.contextJson());
            if (challengeContext == null) {
                return;
            }
            Minecraft client = Minecraft.getInstance();
            Screen current = client.screen;
            if (payload.open()) {
                client.setScreen(new PresetsScreen(challengeContext));
            } else if (current instanceof ChallengeConfigScreen config) {
                config.updateContext(challengeContext);
            } else if (current instanceof PresetsScreen presets) {
                presets.updateContext(challengeContext);
            }
        });
    }
}
