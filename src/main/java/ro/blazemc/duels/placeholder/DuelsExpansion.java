package ro.blazemc.duels.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.queue.QueueEntry;
import ro.blazemc.duels.rank.RankDefinition;
import ro.blazemc.duels.statistics.PlayerStats;

import java.util.Locale;

public final class DuelsExpansion extends PlaceholderExpansion {
    private final DuelsPlugin plugin;

    public DuelsExpansion(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "duels";
    }

    @Override
    public @NotNull String getAuthor() {
        return "BlazeMC";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        PlayerStats stats = plugin.stats().cached(player.getUniqueId());
        if (stats == null) {
            stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        QueueEntry queue = plugin.queues().entry(player.getUniqueId());
        RankDefinition rank = plugin.ranks() == null ? null : plugin.ranks().assigned(stats);
        RankDefinition next = rank == null || plugin.ranks() == null ? null : plugin.ranks().next(rank);
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "wins" -> String.valueOf(stats.wins());
            case "losses" -> String.valueOf(stats.losses());
            case "matches" -> String.valueOf(stats.matches());
            case "winrate" -> String.format(Locale.US, "%.1f", stats.winRate());
            case "elo" -> String.valueOf(stats.elo());
            case "streak" -> String.valueOf(stats.streak());
            case "best_streak" -> String.valueOf(stats.bestStreak());
            case "rank" -> rank == null ? "BRONZE" : rank.tier().name();
            case "rank_display" -> rank == null ? "BRONZE" : rank.displayName();
            case "rank_color" -> rank == null ? "#CD7F32" : rank.color();
            case "rank_progress" -> plugin.ranks() == null ? "0" : String.valueOf(plugin.ranks().progressPercent(stats.elo()));
            case "next_rank" -> next == null || next.tier() == rank.tier() ? "-" : next.tier().name();
            case "queue" -> {
                if (queue == null) {
                    yield "none";
                }
                Kit kit = plugin.kits().get(queue.kitId());
                yield kit == null ? queue.kitId() : kit.displayNamePlain();
            }
            case "kit" -> {
                if (match != null && match.kit() != null) {
                    yield match.kit().displayNamePlain();
                }
                yield queue == null ? "none" : queue.kitId();
            }
            case "opponent" -> {
                if (match == null) {
                    yield "none";
                }
                Player opponent = match.opponent(player.getUniqueId());
                yield opponent == null ? "none" : opponent.getName();
            }
            case "in_match" -> match == null ? "false" : "true";
            case "mode" -> match == null ? (queue == null ? "none" : (queue.ranked() ? "RANKED" : "UNRANKED"))
                    : (match.ranked() ? "RANKED" : "UNRANKED");
            default -> "";
        };
    }
}
