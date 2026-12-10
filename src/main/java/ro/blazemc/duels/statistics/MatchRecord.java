package ro.blazemc.duels.statistics;

import java.util.UUID;

public record MatchRecord(
        UUID matchId,
        UUID winner,
        UUID loser,
        String winnerName,
        String loserName,
        String kit,
        String arena,
        boolean ranked,
        int winnerEloBefore,
        int winnerEloAfter,
        int loserEloBefore,
        int loserEloAfter,
        long durationMs,
        long endedAt
) {
}
