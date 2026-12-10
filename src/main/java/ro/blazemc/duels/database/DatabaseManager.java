package ro.blazemc.duels.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Settings;
import ro.blazemc.duels.util.Tasks;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class DatabaseManager {
    private final DuelsPlugin plugin;
    private final ExecutorService executor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "duels-db");
        thread.setDaemon(true);
        return thread;
    });
    private HikariDataSource dataSource;
    private boolean sqlite;

    public DatabaseManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Settings settings = plugin.settings();
        HikariConfig hikari = new HikariConfig();
        String type = settings.databaseType().toLowerCase(Locale.ROOT);
        sqlite = type.equals("sqlite") || type.isBlank();
        if (sqlite) {
            File file = new File(plugin.getDataFolder(), settings.sqliteFile());
            file.getParentFile().mkdirs();
            hikari.setJdbcUrl("jdbc:sqlite:" + file.getAbsolutePath());
            hikari.setMaximumPoolSize(1);
            hikari.setPoolName("DUELS-SQLite");
            hikari.setConnectionTestQuery("SELECT 1");
        } else {
            String ssl = settings.mysqlSsl() ? "true" : "false";
            hikari.setJdbcUrl("jdbc:mysql://" + settings.mysqlHost() + ":" + settings.mysqlPort() + "/"
                    + settings.mysqlDatabase() + "?useSSL=" + ssl + "&characterEncoding=utf8&allowPublicKeyRetrieval=true");
            hikari.setUsername(settings.mysqlUsername());
            hikari.setPassword(settings.mysqlPassword());
            hikari.setMaximumPoolSize(settings.mysqlPoolSize());
            hikari.setPoolName("DUELS-MySQL");
        }
        hikari.setAutoCommit(true);
        dataSource = new HikariDataSource(hikari);
        createTables();
    }

    private void createTables() {
        String auto = sqlite ? "INTEGER PRIMARY KEY AUTOINCREMENT" : "BIGINT PRIMARY KEY AUTO_INCREMENT";
        executeUpdate("""
                CREATE TABLE IF NOT EXISTS duels_stats (
                    uuid VARCHAR(36) PRIMARY KEY,
                    name VARCHAR(16) NOT NULL,
                    wins INT NOT NULL DEFAULT 0,
                    losses INT NOT NULL DEFAULT 0,
                    matches INT NOT NULL DEFAULT 0,
                    kills INT NOT NULL DEFAULT 0,
                    deaths INT NOT NULL DEFAULT 0,
                    streak INT NOT NULL DEFAULT 0,
                    best_streak INT NOT NULL DEFAULT 0,
                    elo INT NOT NULL DEFAULT 1000,
                    favorite_kit VARCHAR(64),
                    kit_stats TEXT,
                    updated_at BIGINT NOT NULL
                )
                """);
        executeUpdate("CREATE TABLE IF NOT EXISTS duels_history ("
                + "id " + auto + ","
                + "match_id VARCHAR(36) NOT NULL,"
                + "winner VARCHAR(36),"
                + "loser VARCHAR(36),"
                + "winner_name VARCHAR(16),"
                + "loser_name VARCHAR(16),"
                + "kit VARCHAR(64),"
                + "arena VARCHAR(64),"
                + "ranked TINYINT NOT NULL DEFAULT 0,"
                + "winner_elo_before INT,"
                + "winner_elo_after INT,"
                + "loser_elo_before INT,"
                + "loser_elo_after INT,"
                + "duration_ms BIGINT,"
                + "ended_at BIGINT NOT NULL"
                + ")");
        executeUpdate("""
                CREATE TABLE IF NOT EXISTS duels_backups (
                    session_id VARCHAR(36) PRIMARY KEY,
                    player_uuid VARCHAR(36) NOT NULL,
                    state VARCHAR(32) NOT NULL,
                    payload TEXT NOT NULL,
                    created_at BIGINT NOT NULL
                )
                """);
        executeUpdate("""
                CREATE TABLE IF NOT EXISTS duels_prefs (
                    uuid VARCHAR(36) PRIMARY KEY,
                    keep_inventory TINYINT NOT NULL DEFAULT 1,
                    announce_queue TINYINT NOT NULL DEFAULT 1
                )
                """);
        executeUpdate("""
                CREATE TABLE IF NOT EXISTS duels_ranked (
                    uuid VARCHAR(36) PRIMARY KEY,
                    ranked_wins INT NOT NULL DEFAULT 0,
                    ranked_losses INT NOT NULL DEFAULT 0,
                    unranked_wins INT NOT NULL DEFAULT 0,
                    unranked_losses INT NOT NULL DEFAULT 0,
                    loss_streak INT NOT NULL DEFAULT 0,
                    placements_left INT NOT NULL DEFAULT 5,
                    previous_rank VARCHAR(32) NOT NULL DEFAULT 'bronze',
                    current_rank VARCHAR(32) NOT NULL DEFAULT 'bronze',
                    season_id INT NOT NULL DEFAULT 1
                )
                """);
        executeUpdate("""
                CREATE TABLE IF NOT EXISTS duels_season_ranks (
                    uuid VARCHAR(36) NOT NULL,
                    season_id INT NOT NULL,
                    rank VARCHAR(32) NOT NULL,
                    elo INT NOT NULL,
                    PRIMARY KEY (uuid, season_id)
                )
                """);
        addColumnQuietly("duels_ranked", "current_rank", "VARCHAR(32) NOT NULL DEFAULT 'bronze'");
        addColumnQuietly("duels_prefs", "announce_own", "TINYINT NOT NULL DEFAULT 1");
        executeUpdate("CREATE INDEX IF NOT EXISTS idx_duels_history_winner ON duels_history (winner, ended_at)");
        executeUpdate("CREATE INDEX IF NOT EXISTS idx_duels_history_loser ON duels_history (loser, ended_at)");
        executeUpdate("CREATE INDEX IF NOT EXISTS idx_duels_backups_player ON duels_backups (player_uuid)");
    }

    public Connection connection() throws SQLException {
        return dataSource.getConnection();
    }

    private void addColumnQuietly(String table, String column, String definition) {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        } catch (SQLException ignored) {
            // column already exists on upgraded databases
        }
    }

    public void executeUpdate(String sql, Object... params) {
        try (Connection connection = connection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            statement.executeUpdate();
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Eroare SQL: " + sql, ex);
        }
    }

    public CompletableFuture<Void> runAsync(SqlConsumer consumer) {
        return CompletableFuture.runAsync(() -> {
            try (Connection connection = connection()) {
                consumer.accept(connection);
            } catch (SQLException ex) {
                plugin.getLogger().log(Level.SEVERE, "Eroare SQL async", ex);
            }
        }, executor);
    }

    public <T> CompletableFuture<T> queryAsync(SqlFunction<T> function) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = connection()) {
                return function.apply(connection);
            } catch (SQLException ex) {
                plugin.getLogger().log(Level.SEVERE, "Eroare SQL query", ex);
                return null;
            }
        }, executor);
    }

    public void queryThenSync(SqlConsumer consumer, Runnable then) {
        runAsync(consumer).thenRun(() -> Tasks.sync(then));
    }

    public static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }

    public void shutdown() {
        executor.shutdownNow();
        if (dataSource != null) {
            dataSource.close();
        }
    }

    public boolean sqlite() {
        return sqlite;
    }

    @FunctionalInterface
    public interface SqlConsumer {
        void accept(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection connection) throws SQLException;
    }

    public static boolean next(ResultSet set) throws SQLException {
        return set.next();
    }

    public void withStatement(Connection connection, String sql, SqlConsumer ignored, Consumer<PreparedStatement> consumer) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            consumer.accept(statement);
        }
    }

    public Statement statement(Connection connection) throws SQLException {
        return connection.createStatement();
    }
}
