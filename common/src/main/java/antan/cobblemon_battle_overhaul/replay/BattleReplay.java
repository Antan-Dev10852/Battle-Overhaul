package antan.cobblemon_battle_overhaul.replay;

import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BattleReplay {
    public String id = "";
    public String firstPlayerId = "";
    public String secondPlayerId = "";
    public String winnerId = "";
    public String firstPlayer = "Player 1";
    public String secondPlayer = "Player 2";
    public String format = "Normal";
    public String winner = "";
    public Map<String, String> pokemonNames = new LinkedHashMap<>();
    public Map<String, String> pokemonOwners = new LinkedHashMap<>();
    public long playedAt;
    public int durationSeconds;
    public int turns;
    public List<PreviewEntry> firstTeam = new ArrayList<>();
    public List<PreviewEntry> secondTeam = new ArrayList<>();

    public List<String> log = new ArrayList<>();
}
