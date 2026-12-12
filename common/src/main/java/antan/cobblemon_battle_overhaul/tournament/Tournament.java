package antan.cobblemon_battle_overhaul.tournament;

import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Tournament {
    public String id = UUID.randomUUID().toString().substring(0, 8);
    public String name = "Tournament";
    public String status = "REGISTRATION";
    public String format = "NORMAL";
    public BattleSettings rules = new BattleSettings();
    public String rulesPreset = "default";
    public String bracketType = "SINGLE_ELIMINATION";
    public String seeding = "SIGNUP_ORDER";

    public boolean eloWeighted;
    public boolean signupOpen = true;
    public boolean thirdPlaceMatch;
    public boolean grandFinalReset = true;
    public int bestOf = 1;
    public int maxEntrants = 32;
    public int playersPerMatch = 2;
    public int swissRounds;
    public int roundRobinLegs = 1;
    public int pointsWin = 3;
    public int pointsDraw = 1;
    public int pointsLoss;
    public long createdAt = System.currentTimeMillis();
    public long startedAt;
    public long finishedAt;
    public long cancelledAt;
    public List<Entrant> entrants = new ArrayList<>();
    public List<TournamentMatch> matches = new ArrayList<>();
    public List<String> results = new ArrayList<>();

    public static final class Entrant {
        public UUID playerId;
        public String playerName;
        public int seed;
        public int wins;
        public int losses;
        public int draws;
        public int points;
        public int placement;
        public boolean eliminated;
        public List<PreviewEntry> signedUpTeam = new ArrayList<>();
        public List<String> signedUpPokemonNbt = new ArrayList<>();
        public String result = "Registered";
    }

    public static final class TournamentMatch {
        public int number;
        public int round;
        public String stage = "WINNERS";
        public UUID playerA;
        public UUID playerB;
        public UUID winner;
        public String score = "";
        public int seriesWinsA;
        public int seriesWinsB;
        public int gamesPlayed;
        public int poolNumber;
        public boolean drawn;
        public boolean complete;
        public boolean bye;
        public boolean started;
        public boolean advanced;
        public boolean loserAdvanced;
        public boolean playerAResolved;
        public boolean playerBResolved;
        public int nextMatchNumber;
        public int nextSlot = -1;
        public int loserNextMatchNumber;
        public int loserNextSlot = -1;
    }
}
