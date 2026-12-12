package antan.cobblemon_battle_overhaul.network;

public final class Payloads {
    public static final int MAX_S2C = 1 << 20;

    private Payloads() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.toServer(ChallengeSubmitPayload.ID, ChallengeSubmitPayload.CODEC);
        registrar.toServer(ChallengeResponsePayload.ID, ChallengeResponsePayload.CODEC);
        registrar.toServer(PresetActionPayload.ID, PresetActionPayload.CODEC);
        registrar.toServer(TeamSelectionPayload.ID, TeamSelectionPayload.CODEC);
        registrar.toServer(OpenChallengeRequestPayload.ID, OpenChallengeRequestPayload.CODEC);
        registrar.toServer(TournamentActionPayload.ID, TournamentActionPayload.CODEC);
        registrar.toServer(TournamentCreatePayload.ID, TournamentCreatePayload.CODEC);
        registrar.toServer(BattleInformationRequestPayload.ID, BattleInformationRequestPayload.CODEC);
        registrar.toServer(RandomQueueActionPayload.ID, RandomQueueActionPayload.CODEC);
        registrar.toClient(TeamPreviewPayload.ID, TeamPreviewPayload.CODEC);
        registrar.toClient(OpenChallengePayload.ID, OpenChallengePayload.CODEC);
        registrar.toClient(InvitationPayload.ID, InvitationPayload.CODEC);
        registrar.toClient(PresetListPayload.ID, PresetListPayload.CODEC);
        registrar.toClient(TournamentViewPayload.ID, TournamentViewPayload.CODEC);
        registrar.toClient(TournamentAdminOpenPayload.ID, TournamentAdminOpenPayload.CODEC);
        registrar.toClient(BattleInformationPayload.ID, BattleInformationPayload.CODEC);
    }

    public static void forEachClientType(ClientReceiverRegistrar registrar) {
        registrar.receive(TeamPreviewPayload.ID);
        registrar.receive(OpenChallengePayload.ID);
        registrar.receive(InvitationPayload.ID);
        registrar.receive(PresetListPayload.ID);
        registrar.receive(TournamentViewPayload.ID);
        registrar.receive(TournamentAdminOpenPayload.ID);
        registrar.receive(BattleInformationPayload.ID);
    }
}
