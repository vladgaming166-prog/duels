package ro.blazemc.duels.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.queue.QueueEntry;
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
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        QueueEntry queue = plugin.queues().entry(player.getUniqueId());
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "wins" -> String.valueOf(stats == null ? 0 : stats.wins());
            case "losses" -> String.valueOf(stats == null ? 0 : stats.losses());
            case "matches" -> String.valueOf(stats == null ? 0 : stats.matches());
            case "winrate" -> stats == null ? "0.0" : String.format(Locale.US, "%.1f", stats.winRate());
            case "elo" -> String.valueOf(stats == null ? plugin.settings().startingElo() : stats.elo());
            case "streak" -> String.valueOf(stats == null ? 0 : stats.streak());
            case "best_streak" -> String.valueOf(stats == null ? 0 : stats.bestStreak());
            case "queue" -> {
                if (queue == null) {
                    yield "none";
                }
                Kit kit = plugin.kits().get(queue.kitId());
                yield kit == null ? queue.kitId() : kit.displayNamePlain();
            }
            case "kit" -> match == null ? (queue == null ? "none" : queue.kitId()) : match.kit().displayNamePlain();
            case "opponent" -> {
                if (match == null) {
                    yield "none";
                }
                Player opponent = match.opponent(player.getUniqueId());
                yield opponent == null ? "none" : opponent.getName();
            }
            case "in_match" -> match == null ? "false" : "true";
            default -> "";
        };
    }
}
