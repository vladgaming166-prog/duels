package ro.blazemc.duels.rank;

/**
 * Pure ranked promotion/demotion rules. Promotion uses minimum Elo.
 * Demotion uses the held rank's demotion threshold so players are not
 * immediately dropped after a single loss at the boundary.
 */
public final class RankProgression {
    private RankProgression() {
    }

    public static RankTier resolve(RankTier held, int elo, int[] minimumElo, int[] demotionElo) {
        RankTier heldTier = held == null ? RankTier.BRONZE : held;
        RankTier byElo = RankTier.BRONZE;
        for (RankTier tier : RankTier.values()) {
            int index = tier.ordinal();
            if (index < minimumElo.length && elo >= minimumElo[index]) {
                byElo = tier;
            }
        }
        if (byElo.ordinal() > heldTier.ordinal()) {
            return byElo;
        }
        int demoteAt = heldTier.ordinal() < demotionElo.length ? demotionElo[heldTier.ordinal()] : heldTier.ordinal() * 0;
        if (elo < demoteAt) {
            return byElo;
        }
        return heldTier;
    }

    public static int progressPercent(int elo, int currentMin, int nextMin) {
        if (nextMin <= currentMin) {
            return 100;
        }
        int span = Math.max(1, nextMin - currentMin);
        int done = Math.max(0, elo - currentMin);
        return Math.max(0, Math.min(100, (int) Math.round((done * 100.0) / span)));
    }
}
