package antan.cobblemon_battle_overhaul.abuse;

import antan.cobblemon_battle_overhaul.config.AbuseSettings;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class AntiAbuse {
    private static final Map<UUID, Long> LAST_CHALLENGE = new HashMap<>();
    private static final Map<String, Long> LAST_TARGET = new HashMap<>();
    private static final Map<String, Deque<Long>> RATED = new HashMap<>();

    private AntiAbuse() {
    }

    private static String pair(UUID first, UUID second) {
        return first.compareTo(second) <= 0 ? first + ":" + second : second + ":" + first;
    }

    public static synchronized int challengeWaitSeconds(UUID from, UUID to) {
        AbuseSettings settings = ConfigManager.get().antiAbuse;
        long now = System.currentTimeMillis();
        long wait = 0;
        Long last = LAST_CHALLENGE.get(from);
        if (last != null && settings.challengeCooldownSeconds > 0) {
            wait = Math.max(wait, last + settings.challengeCooldownSeconds * 1000L - now);
        }
        Long lastTarget = LAST_TARGET.get(from + ">" + to);
        if (lastTarget != null && settings.sameTargetCooldownSeconds > 0) {
            wait = Math.max(wait, lastTarget + settings.sameTargetCooldownSeconds * 1000L - now);
        }
        return wait <= 0 ? 0 : (int) ((wait + 999L) / 1000L);
    }

    public static synchronized void recordChallenge(UUID from, UUID to) {
        long now = System.currentTimeMillis();
        LAST_CHALLENGE.put(from, now);
        LAST_TARGET.put(from + ">" + to, now);
    }

    public static synchronized double eloScale(UUID first, UUID second) {
        AbuseSettings settings = ConfigManager.get().antiAbuse;
        Deque<Long> history = RATED.get(pair(first, second));
        if (history == null) {
            return 1.0;
        }
        prune(history, settings);
        int extra = history.size() - settings.repeatFreeMatches;
        if (extra <= 0) {
            return 1.0;
        }
        double scale = Math.pow(settings.repeatEloScale, extra);
        return Math.max(settings.minEloScale, scale);
    }

    public static synchronized void recordRated(UUID first, UUID second) {
        AbuseSettings settings = ConfigManager.get().antiAbuse;
        Deque<Long> history = RATED.computeIfAbsent(pair(first, second), key -> new ArrayDeque<>());
        history.addLast(System.currentTimeMillis());
        prune(history, settings);
    }

    public static boolean isTooShortToRate(long startedAt) {
        int minimum = ConfigManager.get().antiAbuse.minRatedBattleSeconds;
        return minimum > 0 && startedAt > 0 && System.currentTimeMillis() - startedAt < minimum * 1000L;
    }

    private static void prune(Deque<Long> history, AbuseSettings settings) {
        long cutoff = System.currentTimeMillis() - settings.repeatWindowMinutes * 60_000L;
        while (!history.isEmpty() && history.peekFirst() < cutoff) {
            history.removeFirst();
        }
    }
}
