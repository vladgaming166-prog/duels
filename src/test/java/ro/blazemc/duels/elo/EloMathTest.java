package ro.blazemc.duels.elo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EloMathTest {
    @Test
    void expectedScoreFavorsHigherRatedPlayer() {
        double favorite = 1.0 / (1.0 + Math.pow(10.0, (1000 - 1600) / 400.0));
        double underdog = 1.0 / (1.0 + Math.pow(10.0, (1600 - 1000) / 400.0));
        assertTrue(favorite > 0.8);
        assertTrue(underdog < 0.2);
        assertEquals(1.0, favorite + underdog, 0.0001);
    }

    @Test
    void equalRatingsSplitExpectation() {
        double expected = 1.0 / (1.0 + Math.pow(10.0, 0 / 400.0));
        assertEquals(0.5, expected, 0.0001);
    }

    @Test
    void unrankedLeavesRatingUnchanged() {
        EloService.Result result = new EloService.Result(1200, 1200, 1100, 1100, false);
        assertEquals(0, result.winnerDelta());
        assertEquals(0, result.loserDelta());
    }
}
