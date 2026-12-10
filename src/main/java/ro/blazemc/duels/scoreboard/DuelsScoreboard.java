package ro.blazemc.duels.scoreboard;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.queue.QueueEntry;
import ro.blazemc.duels.rank.RankDefinition;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.Tasks;
import ro.blazemc.duels.util.Text;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelsScoreboard {
    private final DuelsPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new ConcurrentHashMap<>();
    private final boolean tabPresent;

    public DuelsScoreboard(DuelsPlugin plugin) {
        this.plugin = plugin;
        this.tabPresent = Bukkit.getPluginManager().getPlugin("TAB") != null
                || Bukkit.getPluginManager().getPlugin("tab") != null;
    }

    public void start() {
        Tasks.timer(this::tick, 20L, 20L);
        if (tabPresent && plugin.settings().scoreboardEnabled()) {
            plugin.getLogger().info("TAB detectat: scoreboard-ul DUELS este dezactivat pentru a nu suprascrie TAB. Foloseste placeholder-ele %duels_*% in TAB.");
        }
    }

    public void clear(UUID uuid) {
        Scoreboard board = boards.remove(uuid);
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && board != null && player.getScoreboard() == board) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    public void shutdown() {
        for (UUID uuid : List.copyOf(boards.keySet())) {
            clear(uuid);
        }
    }

    private void tick() {
        if (!plugin.settings().scoreboardEnabled() || tabPresent) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    private void apply(Player player) {
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        QueueEntry queue = plugin.queues().entry(player.getUniqueId());
        PlayerStats stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        RankDefinition rank = plugin.ranks().assigned(stats);
        List<String> lines;
        String title;
        if (match != null && match.active()) {
            title = plugin.getConfig().getString("scoreboard.match.title", "<gradient:#00FF88:#00AA55><bold>DUELS</bold></gradient>");
            Player opponent = match.opponent(player.getUniqueId());
            PlayerStats oppStats = opponent == null ? null : plugin.stats().cachedOrDefault(opponent.getUniqueId(), opponent.getName());
            RankDefinition oppRank = oppStats == null ? null : plugin.ranks().byElo(oppStats.elo());
            Kit kit = match.kit();
            lines = List.of(
                    "<dark_gray>----------------",
                    "<gray>Mod: <white>" + (kit == null ? "Inventar propriu" : kit.displayNamePlain()),
                    "<gray>Coada: " + (match.ranked() ? "<gold>RANKED" : "<aqua>UNRANKED"),
                    "<gray>Rank: " + rank.displayName(),
                    "<gray>Elo: <white>" + stats.elo(),
                    "<gray>Viata: <white>" + String.format("%.1f", player.getHealth()),
                    "<gray>Adversar: <white>" + (opponent == null ? "?" : opponent.getName()),
                    "<gray>Rank adv.: " + (oppRank == null ? "-" : oppRank.displayName()),
                    "<gray>Timp: <white>" + format(match.remainingSeconds()),
                    "<dark_gray>----------------",
                    "<gray>blazemc.ro"
            );
        } else if (queue != null) {
            title = plugin.getConfig().getString("scoreboard.queue.title", "<gradient:#00FF88:#00AA55><bold>COADA</bold></gradient>");
            lines = List.of(
                    "<dark_gray>----------------",
                    "<gray>Mod: <white>" + queue.type().display(),
                    "<gray>Kit: <white>" + queue.kitId(),
                    "<gray>Rank: " + rank.displayName(),
                    "<gray>Elo: <white>" + stats.elo(),
                    "<gray>Pozitie: <white>" + plugin.queues().position(player.getUniqueId()),
                    "<dark_gray>----------------",
                    "<gray>blazemc.ro"
            );
        } else {
            title = plugin.getConfig().getString("scoreboard.lobby.title", "<gradient:#00FF88:#00AA55><bold>DUELS</bold></gradient>");
            lines = List.of(
                    "<dark_gray>----------------",
                    "<gray>Rank: " + rank.displayName(),
                    "<gray>Elo: <white>" + stats.elo(),
                    "<gray>W/L: <white>" + stats.wins() + "<dark_gray>/<white>" + stats.losses(),
                    "<gray>Streak: <white>" + stats.streak(),
                    "<dark_gray>----------------",
                    "<gray>blazemc.ro"
            );
        }
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> Bukkit.getScoreboardManager().getNewScoreboard());
        for (var team : List.copyOf(board.getTeams())) {
            team.unregister();
        }
        Objective objective = board.getObjective("duels");
        if (objective != null) {
            objective.unregister();
        }
        objective = board.registerNewObjective("duels", Criteria.DUMMY, Text.parse(title));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        int score = lines.size();
        for (String line : lines) {
            Component component = Text.parse(line);
            String entry = unique(score);
            var team = board.registerNewTeam("t" + score);
            team.prefix(component);
            team.addEntry(entry);
            objective.getScore(entry).setScore(score);
            score--;
        }
        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
    }

    private String unique(int score) {
        return "§" + Integer.toHexString(score) + " ";
    }

    private String format(int seconds) {
        int min = Math.max(0, seconds) / 60;
        int sec = Math.max(0, seconds) % 60;
        return String.format("%02d:%02d", min, sec);
    }
}
