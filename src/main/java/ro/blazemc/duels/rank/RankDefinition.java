package ro.blazemc.duels.rank;

import org.bukkit.Material;

public final class RankDefinition {
    private final RankTier tier;
    private final String displayName;
    private final String prefix;
    private final String color;
    private final int minimumElo;
    private final int maximumElo;
    private final int demotionElo;
    private final Material icon;
    private final String rewardCommand;
    private final int customModelData;

    public RankDefinition(RankTier tier, String displayName, String prefix, String color, int minimumElo, int maximumElo,
                          int demotionElo, Material icon, String rewardCommand, int customModelData) {
        this.tier = tier;
        this.displayName = displayName;
        this.prefix = prefix;
        this.color = color;
        this.minimumElo = minimumElo;
        this.maximumElo = maximumElo;
        this.demotionElo = demotionElo;
        this.icon = icon == null ? Material.IRON_INGOT : icon;
        this.rewardCommand = rewardCommand;
        this.customModelData = customModelData;
    }

    public RankTier tier() {
        return tier;
    }

    public String displayName() {
        return displayName;
    }

    public String prefix() {
        return prefix;
    }

    public String color() {
        return color;
    }

    public int minimumElo() {
        return minimumElo;
    }

    public int maximumElo() {
        return maximumElo;
    }

    public int demotionElo() {
        return demotionElo;
    }

    public Material icon() {
        return icon;
    }

    public String rewardCommand() {
        return rewardCommand;
    }

    public int customModelData() {
        return customModelData;
    }

    public boolean contains(int elo) {
        return elo >= minimumElo && elo <= maximumElo;
    }
}
