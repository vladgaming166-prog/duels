package ro.blazemc.duels.rank;

import java.util.Locale;

public enum RankTier {
    BRONZE,
    SILVER,
    GOLD,
    PLATINUM,
    DIAMOND,
    ONYX,
    NEMESIS;

    public static RankTier fromId(String id) {
        if (id == null || id.isBlank()) {
            return BRONZE;
        }
        try {
            return RankTier.valueOf(id.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return BRONZE;
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public RankTier next() {
        int index = ordinal() + 1;
        return index >= values().length ? this : values()[index];
    }

    public RankTier previous() {
        int index = ordinal() - 1;
        return index < 0 ? this : values()[index];
    }

    public boolean isTop() {
        return this == NEMESIS;
    }
}
