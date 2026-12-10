package ro.blazemc.duels.statistics;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerStatsRankedTest {
    @Test
    void rankedWinUpdatesRankedCountersAndConsumesPlacement() {
        PlayerStats stats = new PlayerStats(UUID.randomUUID(), "Blaze", 1000);
        stats.placementsLeft(5);
        stats.recordWin("classic", 1032, true);
        assertEquals(1, stats.rankedWins());
        assertEquals(0, stats.unrankedWins());
        assertEquals(1032, stats.elo());
        assertEquals(4, stats.placementsLeft());
        assertEquals(1, stats.streak());
        assertEquals(0, stats.lossStreak());
    }

    @Test
    void unrankedLossDoesNotChangeEloPathWhenCallerKeepsElo() {
        PlayerStats stats = new PlayerStats(UUID.randomUUID(), "Blaze", 1000);
        stats.recordLoss("mace", 1000, false);
        assertEquals(1, stats.unrankedLosses());
        assertEquals(0, stats.rankedLosses());
        assertEquals(1000, stats.elo());
        assertEquals(1, stats.lossStreak());
        assertEquals(0, stats.streak());
    }
}
