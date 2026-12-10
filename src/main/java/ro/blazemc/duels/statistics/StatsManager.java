package ro.blazemc.duels.statistics;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.util.Tasks;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StatsManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, PlayerStats> cache = new ConcurrentHashMap<>();
    private volatile List<PlayerStats> topElo = List.of();
    private volatile List<PlayerStats> topWins = List.of();
    private volatile List<PlayerStats> topStreak = List.of();
    private volatile List<PlayerStats> topWinrate = List.of();

    public StatsManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Tasks.timerAsync(this::refreshLeaderboards, 20L, plugin.settings().leaderboardRefreshSeconds() * 20L);
        Tasks.timerAsync(this::flushDirty, 20L * 15, plugin.settings().flushIntervalSeconds() * 20L);
    }

    public PlayerStats cached(UUID uuid) {
        return cache.get(uuid);
    }

    public PlayerStats cachedOrDefault(UUID uuid, String name) {
        return cache.computeIfAbsent(uuid, id -> new PlayerStats(id, name == null ? "?" : name, plugin.settings().startingElo()));
    }

    public void load(Player player) {
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        plugin.database().queryAsync(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM duels_stats WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                try (ResultSet set = statement.executeQuery()) {
                    PlayerStats stats = new PlayerStats(uuid, name, plugin.settings().startingElo());
                    if (set.next()) {
                        stats.name(set.getString("name"));
                        stats.wins(set.getInt("wins"));
                        stats.losses(set.getInt("losses"));
                        stats.matches(set.getInt("matches"));
                        stats.kills(set.getInt("kills"));
                        stats.deaths(set.getInt("deaths"));
                        stats.streak(set.getInt("streak"));
                        stats.bestStreak(set.getInt("best_streak"));
                        stats.elo(set.getInt("elo"));
                        stats.favoriteKit(set.getString("favorite_kit"));
                        stats.loadKitStats(set.getString("kit_stats"));
                    } else {
                        insert(stats);
                    }
                    stats.name(name);
                    loadRanked(connection, stats);
                    return stats;
                }
            }
        }).thenAccept(stats -> {
            if (stats != null) {
                cache.put(uuid, stats);
            }
        });
    }

    public void save(PlayerStats stats) {
        saveMysqlCompatible(stats);
    }

    public void saveMysqlCompatible(PlayerStats stats) {
        plugin.database().runAsync(connection -> {
            String sql;
            if (plugin.database().sqlite()) {
                sql = """
                        INSERT INTO duels_stats
                        (uuid, name, wins, losses, matches, kills, deaths, streak, best_streak, elo, favorite_kit, kit_stats, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET
                            name = excluded.name, wins = excluded.wins, losses = excluded.losses, matches = excluded.matches,
                            kills = excluded.kills, deaths = excluded.deaths, streak = excluded.streak, best_streak = excluded.best_streak,
                            elo = excluded.elo, favorite_kit = excluded.favorite_kit, kit_stats = excluded.kit_stats, updated_at = excluded.updated_at
                        """;
            } else {
                sql = """
                        INSERT INTO duels_stats
                        (uuid, name, wins, losses, matches, kills, deaths, streak, best_streak, elo, favorite_kit, kit_stats, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE
                            name = VALUES(name), wins = VALUES(wins), losses = VALUES(losses), matches = VALUES(matches),
                            kills = VALUES(kills), deaths = VALUES(deaths), streak = VALUES(streak), best_streak = VALUES(best_streak),
                            elo = VALUES(elo), favorite_kit = VALUES(favorite_kit), kit_stats = VALUES(kit_stats), updated_at = VALUES(updated_at)
                        """;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, stats);
                statement.executeUpdate();
            }
        });
        stats.clearDirty();
        saveRanked(stats);
    }

    private void loadRanked(java.sql.Connection connection, PlayerStats stats) throws java.sql.SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM duels_ranked WHERE uuid = ?")) {
            statement.setString(1, stats.uuid().toString());
            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) {
                    stats.placementsLeft(plugin.settings().placementMatches());
                    return;
                }
                stats.rankedWins(set.getInt("ranked_wins"));
                stats.rankedLosses(set.getInt("ranked_losses"));
                stats.unrankedWins(set.getInt("unranked_wins"));
                stats.unrankedLosses(set.getInt("unranked_losses"));
                stats.lossStreak(set.getInt("loss_streak"));
                stats.placementsLeft(set.getInt("placements_left"));
                stats.previousRank(set.getString("previous_rank"));
                try {
                    String current = set.getString("current_rank");
                    stats.currentRank(current == null || current.isBlank() ? stats.previousRank() : current);
                } catch (java.sql.SQLException ignored) {
                    stats.currentRank(stats.previousRank());
                }
            }
        }
    }

    private void saveRanked(PlayerStats stats) {
        plugin.database().runAsync(connection -> {
            String sql;
            if (plugin.database().sqlite()) {
                sql = """
                        INSERT INTO duels_ranked (uuid, ranked_wins, ranked_losses, unranked_wins, unranked_losses, loss_streak, placements_left, previous_rank, current_rank, season_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET ranked_wins = excluded.ranked_wins, ranked_losses = excluded.ranked_losses,
                            unranked_wins = excluded.unranked_wins, unranked_losses = excluded.unranked_losses,
                            loss_streak = excluded.loss_streak, placements_left = excluded.placements_left,
                            previous_rank = excluded.previous_rank, current_rank = excluded.current_rank, season_id = excluded.season_id
                        """;
            } else {
                sql = """
                        INSERT INTO duels_ranked (uuid, ranked_wins, ranked_losses, unranked_wins, unranked_losses, loss_streak, placements_left, previous_rank, current_rank, season_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE ranked_wins = VALUES(ranked_wins), ranked_losses = VALUES(ranked_losses),
                            unranked_wins = VALUES(unranked_wins), unranked_losses = VALUES(unranked_losses),
                            loss_streak = VALUES(loss_streak), placements_left = VALUES(placements_left),
                            previous_rank = VALUES(previous_rank), current_rank = VALUES(current_rank), season_id = VALUES(season_id)
                        """;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, stats.uuid().toString());
                statement.setInt(2, stats.rankedWins());
                statement.setInt(3, stats.rankedLosses());
                statement.setInt(4, stats.unrankedWins());
                statement.setInt(5, stats.unrankedLosses());
                statement.setInt(6, stats.lossStreak());
                statement.setInt(7, stats.placementsLeft());
                statement.setString(8, stats.previousRank());
                statement.setString(9, stats.currentRank());
                statement.setInt(10, plugin.ranks() == null ? 1 : plugin.ranks().seasonId());
                statement.executeUpdate();
            }
        });
    }

    private void insert(PlayerStats stats) {
        saveMysqlCompatible(stats);
    }

    private void bind(PreparedStatement statement, PlayerStats stats) throws java.sql.SQLException {
        statement.setString(1, stats.uuid().toString());
        statement.setString(2, stats.name());
        statement.setInt(3, stats.wins());
        statement.setInt(4, stats.losses());
        statement.setInt(5, stats.matches());
        statement.setInt(6, stats.kills());
        statement.setInt(7, stats.deaths());
        statement.setInt(8, stats.streak());
        statement.setInt(9, stats.bestStreak());
        statement.setInt(10, stats.elo());
        statement.setString(11, stats.favoriteKit());
        statement.setString(12, stats.kitStatsJson());
        statement.setLong(13, System.currentTimeMillis());
    }

    public void saveHistory(MatchRecord record) {
        plugin.database().runAsync(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO duels_history
                    (match_id, winner, loser, winner_name, loser_name, kit, arena, ranked,
                     winner_elo_before, winner_elo_after, loser_elo_before, loser_elo_after, duration_ms, ended_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, record.matchId().toString());
                statement.setString(2, record.winner() == null ? null : record.winner().toString());
                statement.setString(3, record.loser() == null ? null : record.loser().toString());
                statement.setString(4, record.winnerName());
                statement.setString(5, record.loserName());
                statement.setString(6, record.kit());
                statement.setString(7, record.arena());
                statement.setInt(8, record.ranked() ? 1 : 0);
                statement.setInt(9, record.winnerEloBefore());
                statement.setInt(10, record.winnerEloAfter());
                statement.setInt(11, record.loserEloBefore());
                statement.setInt(12, record.loserEloAfter());
                statement.setLong(13, record.durationMs());
                statement.setLong(14, record.endedAt());
                statement.executeUpdate();
            }
        });
    }

    public List<MatchRecord> recent(UUID uuid, int limit) {
        try {
            return plugin.database().queryAsync(connection -> {
                List<MatchRecord> records = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement("""
                        SELECT * FROM duels_history
                        WHERE winner = ? OR loser = ?
                        ORDER BY ended_at DESC
                        LIMIT ?
                        """)) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, uuid.toString());
                    statement.setInt(3, limit);
                    try (ResultSet set = statement.executeQuery()) {
                        while (set.next()) {
                            records.add(new MatchRecord(
                                    UUID.fromString(set.getString("match_id")),
                                    parseUuid(set.getString("winner")),
                                    parseUuid(set.getString("loser")),
                                    set.getString("winner_name"),
                                    set.getString("loser_name"),
                                    set.getString("kit"),
                                    set.getString("arena"),
                                    set.getInt("ranked") == 1,
                                    set.getInt("winner_elo_before"),
                                    set.getInt("winner_elo_after"),
                                    set.getInt("loser_elo_before"),
                                    set.getInt("loser_elo_after"),
                                    set.getLong("duration_ms"),
                                    set.getLong("ended_at")
                            ));
                        }
                    }
                }
                return records;
            }).join();
        } catch (Exception ex) {
            return List.of();
        }
    }

    public void flushDirty() {
        for (PlayerStats stats : cache.values()) {
            if (stats.dirty()) {
                saveMysqlCompatible(stats);
            }
        }
    }

    public void flushPlayer(UUID uuid) {
        PlayerStats stats = cache.get(uuid);
        if (stats != null) {
            saveMysqlCompatible(stats);
        }
    }

    public void refreshLeaderboards() {
        int size = plugin.settings().leaderboardSize();
        topElo = queryTop("elo DESC", size, 0);
        topWins = queryTop("wins DESC", size, 0);
        topStreak = queryTop("best_streak DESC", size, 0);
        topWinrate = queryTop("CASE WHEN matches <= 0 THEN 0 ELSE (wins * 100.0 / matches) END DESC", size, 10);
    }

    private List<PlayerStats> queryTop(String order, int size, int minMatches) {
        try {
            return plugin.database().queryAsync(connection -> {
                List<PlayerStats> list = new ArrayList<>();
                String sql = "SELECT * FROM duels_stats WHERE matches >= " + minMatches + " ORDER BY " + order + " LIMIT " + size;
                try (PreparedStatement statement = connection.prepareStatement(sql);
                     ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        PlayerStats stats = new PlayerStats(UUID.fromString(set.getString("uuid")), set.getString("name"), plugin.settings().startingElo());
                        stats.wins(set.getInt("wins"));
                        stats.losses(set.getInt("losses"));
                        stats.matches(set.getInt("matches"));
                        stats.kills(set.getInt("kills"));
                        stats.deaths(set.getInt("deaths"));
                        stats.streak(set.getInt("streak"));
                        stats.bestStreak(set.getInt("best_streak"));
                        stats.elo(set.getInt("elo"));
                        stats.favoriteKit(set.getString("favorite_kit"));
                        list.add(stats);
                    }
                }
                return list;
            }).join();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return UUID.fromString(value);
    }

    public List<PlayerStats> topElo() {
        return topElo;
    }

    public List<PlayerStats> topWins() {
        return topWins;
    }

    public List<PlayerStats> topStreak() {
        return topStreak;
    }

    public List<PlayerStats> topWinrate() {
        return topWinrate;
    }

    public void unload(UUID uuid) {
        PlayerStats stats = cache.remove(uuid);
        if (stats != null) {
            saveMysqlCompatible(stats);
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            flushPlayer(player.getUniqueId());
        }
        flushDirty();
    }
}
