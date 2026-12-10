package ro.blazemc.duels.rank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RankProgressionTest {
    private static final int[] MIN = {0, 1000, 1200, 1400, 1600, 1800, 2100};
    private static final int[] DEMOTE = {0, 950, 1150, 1350, 1550, 1750, 2000};

    @Test
    void rankOrderIsBronzeToNemesis() {
        RankTier[] expected = {
                RankTier.BRONZE, RankTier.SILVER, RankTier.GOLD, RankTier.PLATINUM,
                RankTier.DIAMOND, RankTier.ONYX, RankTier.NEMESIS
        };
        assertEquals(expected.length, RankTier.values().length);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], RankTier.values()[i]);
        }
    }

    @Test
    void promotesWhenMinimumEloIsReached() {
        assertEquals(RankTier.SILVER, RankProgression.resolve(RankTier.BRONZE, 1000, MIN, DEMOTE));
        assertEquals(RankTier.GOLD, RankProgression.resolve(RankTier.SILVER, 1200, MIN, DEMOTE));
        assertEquals(RankTier.NEMESIS, RankProgression.resolve(RankTier.ONYX, 2100, MIN, DEMOTE));
    }

    @Test
    void rankProtectionHoldsUntilDemotionThreshold() {
        assertEquals(RankTier.SILVER, RankProgression.resolve(RankTier.SILVER, 980, MIN, DEMOTE));
        assertEquals(RankTier.BRONZE, RankProgression.resolve(RankTier.SILVER, 949, MIN, DEMOTE));
        assertEquals(RankTier.DIAMOND, RankProgression.resolve(RankTier.DIAMOND, 1575, MIN, DEMOTE));
        assertEquals(RankTier.PLATINUM, RankProgression.resolve(RankTier.DIAMOND, 1549, MIN, DEMOTE));
    }

    @Test
    void progressBarReachesOneHundredAtTopRank() {
        assertEquals(0, RankProgression.progressPercent(0, 0, 1000));
        assertEquals(50, RankProgression.progressPercent(500, 0, 1000));
        assertEquals(100, RankProgression.progressPercent(2100, 2100, 2100));
    }

    @Test
    void fromIdFallsBackToBronze() {
        assertEquals(RankTier.ONYX, RankTier.fromId("onyx"));
        assertEquals(RankTier.BRONZE, RankTier.fromId("unknown"));
        assertEquals(RankTier.NEMESIS, RankTier.ONYX.next());
        assertEquals(RankTier.NEMESIS, RankTier.NEMESIS.next());
    }
}
