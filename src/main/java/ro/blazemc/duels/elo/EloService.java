package ro.blazemc.duels.elo;

import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.statistics.PlayerStats;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EloService {
    private final DuelsPlugin plugin;
    private final Map<UUID, Deque<PastOpponent>> history = new ConcurrentHashMap<>();

    public EloService(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public Result apply(PlayerStats winner, PlayerStats loser, boolean ranked) {
        int winnerBefore = winner.elo();
        int loserBefore = loser.elo();
        if (!ranked) {
            return new Result(winnerBefore, winnerBefore, loserBefore, loserBefore, false);
        }
        boolean placement = winner.placementsLeft() > 0 || loser.placementsLeft() > 0;
        if (placement && plugin.settings().placementMatches() > 0 && (winner.placementsLeft() > 0 && loser.placementsLeft() > 0)) {
            remember(winner.uuid(), loser.uuid());
            remember(loser.uuid(), winner.uuid());
            return new Result(winnerBefore, winnerBefore, loserBefore, loserBefore, false);
        }
        boolean reduced = plugin.settings().antiAbuseEnabled() && repeated(winner.uuid(), loser.uuid());
        double winnerExpected = expected(winnerBefore, loserBefore);
        double loserExpected = expected(loserBefore, winnerBefore);
        double kWinner = k(winnerBefore, reduced);
        double kLoser = k(loserBefore, reduced);
        int winnerAfter = clamp((int) Math.round(winnerBefore + kWinner * (1.0 - winnerExpected)));
        int loserAfter = clamp((int) Math.round(loserBefore + kLoser * (0.0 - loserExpected)));
        remember(winner.uuid(), loser.uuid());
        remember(loser.uuid(), winner.uuid());
        return new Result(winnerBefore, winnerAfter, loserBefore, loserAfter, reduced);
    }

    private double expected(int elo, int opponent) {
        return 1.0 / (1.0 + Math.pow(10.0, (opponent - elo) / 400.0));
    }

    private double k(int elo, boolean reduced) {
        double base = elo >= plugin.settings().highEloThreshold()
                ? plugin.settings().kFactorHigh()
                : plugin.settings().kFactor();
        if (reduced) {
            base *= plugin.settings().antiAbuseMultiplier();
        }
        return Math.max(1.0, base);
    }

    private int clamp(int elo) {
        return Math.max(plugin.settings().minElo(), Math.min(plugin.settings().maxElo(), elo));
    }

    private boolean repeated(UUID a, UUID b) {
        Deque<PastOpponent> deque = history.get(a);
        if (deque == null) {
            return false;
        }
        long cutoff = System.currentTimeMillis() - plugin.settings().antiAbuseMinutes() * 60_000L;
        for (PastOpponent opponent : deque) {
            if (opponent.uuid.equals(b) && opponent.at >= cutoff) {
                return true;
            }
        }
        return false;
    }

    private void remember(UUID player, UUID opponent) {
        Deque<PastOpponent> deque = history.computeIfAbsent(player, key -> new ArrayDeque<>());
        synchronized (deque) {
            deque.addFirst(new PastOpponent(opponent, System.currentTimeMillis()));
            while (deque.size() > 12) {
                deque.removeLast();
            }
        }
    }

    public record Result(int winnerBefore, int winnerAfter, int loserBefore, int loserAfter, boolean reduced) {
        public int winnerDelta() {
            return winnerAfter - winnerBefore;
        }

        public int loserDelta() {
            return loserAfter - loserBefore;
        }
    }

    private record PastOpponent(UUID uuid, long at) {
    }
}
