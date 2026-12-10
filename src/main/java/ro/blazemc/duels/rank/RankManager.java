package ro.blazemc.duels.rank;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.Sounds;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class RankManager {
    private final DuelsPlugin plugin;
    private final Map<RankTier, RankDefinition> ranks = new EnumMap<>(RankTier.class);

    public RankManager(DuelsPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        ranks.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("ranks");
        for (RankTier tier : RankTier.values()) {
            ConfigurationSection node = section == null ? null : section.getConfigurationSection(tier.id());
            ranks.put(tier, fromConfig(tier, node));
        }
    }

    private RankDefinition fromConfig(RankTier tier, ConfigurationSection node) {
        return switch (tier) {
            case BRONZE -> def(tier, node, "<#CD7F32>BRONZE", "<#CD7F32>[BRONZE]", "#CD7F32", 0, 999, 0, Material.COPPER_INGOT);
            case SILVER -> def(tier, node, "<#C0C0C0>SILVER", "<#C0C0C0>[SILVER]", "#C0C0C0", 1000, 1199, 950, Material.IRON_INGOT);
            case GOLD -> def(tier, node, "<#FFD700>GOLD", "<#FFD700>[GOLD]", "#FFD700", 1200, 1399, 1150, Material.GOLD_INGOT);
            case PLATINUM -> def(tier, node, "<#40E0D0>PLATINUM", "<#40E0D0>[PLATINUM]", "#40E0D0", 1400, 1599, 1350, Material.DIAMOND);
            case DIAMOND -> def(tier, node, "<#55AAFF>DIAMOND", "<#55AAFF>[DIAMOND]", "#55AAFF", 1600, 1799, 1550, Material.DIAMOND);
            case ONYX -> def(tier, node, "<#55556A>ONYX", "<#55556A>[ONYX]", "#55556A", 1800, 2099, 1750, Material.NETHERITE_INGOT);
            case NEMESIS -> def(tier, node, "<#FF3030>NEMESIS", "<#FF3030>[NEMESIS]", "#FF3030", 2100, 99999, 2000, Material.NETHER_STAR);
        };
    }

    private RankDefinition def(RankTier tier, ConfigurationSection node, String display, String prefix, String color,
                               int min, int max, int demote, Material icon) {
        if (node == null) {
            return new RankDefinition(tier, display, prefix, color, min, max, demote, icon, "", 0);
        }
        Material material = Material.matchMaterial(node.getString("icon", icon.name()));
        int configuredMax = node.getInt("maximum-elo", max);
        int configuredMin = node.getInt("minimum-elo", min);
        return new RankDefinition(
                tier,
                node.getString("display-name", display),
                node.getString("prefix", prefix),
                node.getString("color", color),
                configuredMin,
                configuredMax,
                node.getInt("demotion-elo", demote),
                material == null ? icon : material,
                node.getString("reward-command", ""),
                node.getInt("custom-model-data", 0)
        );
    }

    public RankDefinition byElo(int elo) {
        RankDefinition current = ranks.get(RankTier.BRONZE);
        for (RankTier tier : RankTier.values()) {
            RankDefinition definition = ranks.get(tier);
            if (elo >= definition.minimumElo()) {
                current = definition;
            }
        }
        return current;
    }

    public RankDefinition assigned(PlayerStats stats) {
        RankDefinition eloRank = byElo(stats.elo());
        if (!plugin.settings().rankProtection()) {
            return eloRank;
        }
        RankTier held = RankTier.fromId(stats.currentRank());
        RankTier resolved = RankProgression.resolve(held, stats.elo(), minimums(), demotions());
        return byTier(resolved);
    }

    private int[] minimums() {
        int[] values = new int[RankTier.values().length];
        for (RankTier tier : RankTier.values()) {
            values[tier.ordinal()] = byTier(tier).minimumElo();
        }
        return values;
    }

    private int[] demotions() {
        int[] values = new int[RankTier.values().length];
        for (RankTier tier : RankTier.values()) {
            values[tier.ordinal()] = byTier(tier).demotionElo();
        }
        return values;
    }

    public RankDefinition byTier(RankTier tier) {
        return ranks.getOrDefault(tier, ranks.get(RankTier.BRONZE));
    }

    public RankDefinition next(RankDefinition current) {
        return byTier(current.tier().next());
    }

    public int progressPercent(int elo) {
        RankDefinition current = byElo(elo);
        RankDefinition next = next(current);
        if (current.tier() == next.tier()) {
            return 100;
        }
        int span = Math.max(1, next.minimumElo() - current.minimumElo());
        int done = Math.max(0, elo - current.minimumElo());
        return Math.max(0, Math.min(100, (int) Math.round((done * 100.0) / span)));
    }

    public String progressBar(int elo) {
        int percent = progressPercent(elo);
        int filled = percent / 10;
        StringBuilder builder = new StringBuilder("<dark_gray>[");
        for (int i = 0; i < 10; i++) {
            builder.append(i < filled ? "<green>■" : "<gray>■");
        }
        builder.append("<dark_gray>] <white>").append(percent).append("%");
        return builder.toString();
    }

    public boolean inPlacement(PlayerStats stats) {
        return stats.placementsLeft() > 0;
    }

    public void applyRankChange(Player player, int eloBefore, int eloAfter) {
        if (player == null) {
            return;
        }
        PlayerStats stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        RankDefinition before = byTier(RankTier.fromId(stats.currentRank() == null || stats.currentRank().isBlank()
                ? byElo(eloBefore).tier().id() : stats.currentRank()));
        RankDefinition after = assigned(stats);
        stats.currentRank(after.tier().id());
        if (before.tier() == after.tier()) {
            if (plugin.ranksDisplay() != null) {
                plugin.ranksDisplay().refresh(player);
            }
            return;
        }
        if (after.tier().ordinal() > before.tier().ordinal()) {
            plugin.messages().title(player, "rank-promote-title", "rank-promote-subtitle",
                    Messages.p("rank", after.displayName()), Messages.p("old_rank", before.displayName()));
            plugin.messages().send(player, "rank-promoted", Messages.p("rank", after.displayName()));
            Sounds.play(player, plugin.settings().sound("victory"));
            if (plugin.settings().promotionBroadcast()) {
                Bukkit.getServer().sendMessage(plugin.messages().prefixed("rank-promote-broadcast",
                        Messages.p("player", player.getName()),
                        Messages.p("rank", after.displayName())));
            }
            runReward(player, after);
        } else {
            plugin.messages().title(player, "rank-demote-title", "rank-demote-subtitle",
                    Messages.p("rank", after.displayName()), Messages.p("old_rank", before.displayName()));
            plugin.messages().send(player, "rank-demoted", Messages.p("rank", after.displayName()));
            Sounds.play(player, plugin.settings().sound("defeat"));
        }
        stats.previousRank(before.tier().id());
        stats.currentRank(after.tier().id());
        plugin.stats().saveMysqlCompatible(stats);
        if (plugin.ranksDisplay() != null) {
            plugin.ranksDisplay().refresh(player);
        }
    }

    public void maybeStreakReward(Player player, int streak) {
        String command = plugin.settings().streakReward(streak);
        if (command == null || command.isBlank() || player == null) {
            return;
        }
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("%player%", player.getName()));
        plugin.messages().send(player, "streak-reward", Messages.p("streak", String.valueOf(streak)));
    }

    private void runReward(Player player, RankDefinition rank) {
        if (rank.rewardCommand() == null || rank.rewardCommand().isBlank()) {
            return;
        }
        String command = rank.rewardCommand().replace("%player%", player.getName());
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }

    public List<RankDefinition> all() {
        List<RankDefinition> list = new ArrayList<>();
        for (RankTier tier : RankTier.values()) {
            list.add(byTier(tier));
        }
        return list;
    }

    public String seasonName() {
        return plugin.getConfig().getString("ranked.season.name", "Season 1");
    }

    public int seasonId() {
        return plugin.getConfig().getInt("ranked.season.id", 1);
    }
}
