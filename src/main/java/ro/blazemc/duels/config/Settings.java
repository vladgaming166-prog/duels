package ro.blazemc.duels.config;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.util.LocationUtil;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class Settings {
    private final FileConfiguration config;

    public Settings(FileConfiguration config) {
        this.config = config;
    }

    public String prefix() {
        return config.getString("prefix", "<gradient:#00FF88:#00AA55><bold>DUELS</bold></gradient> <dark_gray>»");
    }

    public int countdownSeconds() {
        return Math.max(1, config.getInt("countdown.seconds", 5));
    }

    public boolean freezeMovement() {
        return config.getBoolean("countdown.freeze-movement", true);
    }

    public boolean freezeAttacks() {
        return config.getBoolean("countdown.freeze-attacks", true);
    }

    public int matchDurationSeconds() {
        return Math.max(10, config.getInt("match.duration-seconds", 300));
    }

    public boolean drawOnTimeout() {
        return config.getBoolean("match.draw-on-timeout", true);
    }

    public boolean preventItemDrop() {
        return config.getBoolean("match.prevent-item-drop", true);
    }

    public boolean preventItemPickup() {
        return config.getBoolean("match.prevent-item-pickup", true);
    }

    public boolean preventBlockBreak() {
        return config.getBoolean("match.prevent-block-break", true);
    }

    public boolean preventBlockPlace() {
        return config.getBoolean("match.prevent-block-place", true);
    }

    public boolean preventHunger() {
        return config.getBoolean("match.prevent-hunger", true);
    }

    public boolean autoRespawn() {
        return config.getBoolean("match.auto-respawn", true);
    }

    public long endDelayTicks() {
        return Math.max(1L, config.getLong("match.end-delay-ticks", 60L));
    }

    public boolean showBossBar() {
        return config.getBoolean("match.show-bossbar", true);
    }

    public Set<String> allowedCommands() {
        return config.getStringList("match.allowed-commands").stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    public boolean forfeitOnDisconnect() {
        return config.getBoolean("match.forfeit-on-disconnect", true);
    }

    public int queueTimeoutSeconds() {
        return Math.max(15, config.getInt("queue.timeout-seconds", 180));
    }

    public long queuePositionTicks() {
        return Math.max(20L, config.getLong("queue.position-update-ticks", 40L));
    }

    public boolean rankedEnabled() {
        return config.getBoolean("queue.ranked-enabled", true);
    }

    public boolean unrankedEnabled() {
        return config.getBoolean("queue.unranked-enabled", true);
    }

    public int eloRangeStart() {
        return Math.max(10, config.getInt("queue.elo-range-start", 75));
    }

    public int eloRangeExpandPerSecond() {
        return Math.max(1, config.getInt("queue.elo-range-expand-per-second", 8));
    }

    public int eloRangeMax() {
        return Math.max(eloRangeStart(), config.getInt("queue.elo-range-max", 500));
    }

    public int estimatedWaitBaseline() {
        return Math.max(5, config.getInt("queue.estimated-wait-baseline-seconds", 20));
    }

    public int challengeExpirationSeconds() {
        return Math.max(5, config.getInt("challenge.expiration-seconds", 45));
    }

    public int challengeCooldownSeconds() {
        return Math.max(0, config.getInt("challenge.cooldown-seconds", 8));
    }

    public boolean challengeAllowRanked() {
        return config.getBoolean("challenge.allow-ranked", true);
    }

    public int startingElo() {
        return Math.max(1, config.getInt("ranked.starting-elo", 1000));
    }

    public int kFactor() {
        return Math.max(1, config.getInt("ranked.k-factor", 32));
    }

    public int kFactorHigh() {
        return Math.max(1, config.getInt("ranked.k-factor-high", 16));
    }

    public int highEloThreshold() {
        return config.getInt("ranked.high-elo-threshold", 1600);
    }

    public int minElo() {
        return config.getInt("ranked.min-elo", 100);
    }

    public int maxElo() {
        return config.getInt("ranked.max-elo", 4000);
    }

    public boolean antiAbuseEnabled() {
        return config.getBoolean("ranked.anti-abuse-enabled", true);
    }

    public int antiAbuseMinutes() {
        return Math.max(1, config.getInt("ranked.anti-abuse-repeat-minutes", 12));
    }

    public double antiAbuseMultiplier() {
        return config.getDouble("ranked.anti-abuse-k-multiplier", 0.15);
    }

    public boolean persistBeforeClear() {
        return config.getBoolean("inventory.persist-before-clear", true);
    }

    public boolean fsync() {
        return config.getBoolean("inventory.fsync", true);
    }

    public boolean restoreOnJoin() {
        return config.getBoolean("inventory.restore-on-join", true);
    }

    public boolean restoreOnShutdown() {
        return config.getBoolean("inventory.restore-on-shutdown", true);
    }

    public String recoveryFolder() {
        return config.getString("inventory.recovery-folder", "data/backups");
    }

    public String journalFile() {
        return config.getString("inventory.journal-file", "data/recovery.yml");
    }

    public String databaseType() {
        return config.getString("database.type", "sqlite");
    }

    public String sqliteFile() {
        return config.getString("database.sqlite-file", "data/duels.db");
    }

    public String mysqlHost() {
        return config.getString("database.mysql.host", "127.0.0.1");
    }

    public int mysqlPort() {
        return config.getInt("database.mysql.port", 3306);
    }

    public String mysqlDatabase() {
        return config.getString("database.mysql.database", "duels");
    }

    public String mysqlUsername() {
        return config.getString("database.mysql.username", "duels");
    }

    public String mysqlPassword() {
        return config.getString("database.mysql.password", "changeme");
    }

    public int mysqlPoolSize() {
        return Math.max(2, config.getInt("database.mysql.pool-size", 8));
    }

    public boolean mysqlSsl() {
        return config.getBoolean("database.mysql.use-ssl", false);
    }

    public long flushIntervalSeconds() {
        return Math.max(15L, config.getLong("database.flush-interval-seconds", 60L));
    }

    public int historyLimit() {
        return Math.max(10, config.getInt("statistics.history-limit", 50));
    }

    public int leaderboardSize() {
        return Math.max(3, config.getInt("statistics.leaderboard-size", 10));
    }

    public long leaderboardRefreshSeconds() {
        return Math.max(15L, config.getLong("statistics.leaderboard-refresh-seconds", 60L));
    }

    public GameMode spectatorGameMode() {
        try {
            return GameMode.valueOf(config.getString("spectator.gamemode", "SPECTATOR"));
        } catch (IllegalArgumentException ex) {
            return GameMode.SPECTATOR;
        }
    }

    public boolean hooksPlaceholderApi() {
        return config.getBoolean("hooks.placeholderapi", true);
    }

    public boolean hooksLuckPerms() {
        return config.getBoolean("hooks.luckperms", true);
    }

    public boolean hooksVault() {
        return config.getBoolean("hooks.vault", true);
    }

    public double vaultWinReward() {
        return Math.max(0.0, config.getDouble("hooks.vault-win-reward", 0.0));
    }

    public boolean hooksWorldGuard() {
        return config.getBoolean("hooks.worldguard", true);
    }

    public boolean soundsEnabled() {
        return config.getBoolean("sounds.enabled", true);
    }

    public String sound(String key) {
        return config.getString("sounds." + key, "");
    }

    public String fillerMaterial() {
        return config.getString("visual.filler-material", "GRAY_STAINED_GLASS_PANE");
    }

    public String fillerAccentMaterial() {
        return config.getString("visual.filler-accent-material", "LIME_STAINED_GLASS_PANE");
    }

    public String borderMaterial() {
        return config.getString("visual.border-material", "BLACK_STAINED_GLASS_PANE");
    }

    public boolean debug() {
        return config.getBoolean("debug", false);
    }

    public String lobbyWorld() {
        return config.getString("worlds.lobby", config.getString("lobby.world", "world"));
    }

    public String pvpWorld() {
        return config.getString("worlds.pvp", "world");
    }

    public String arenaWorld() {
        return config.getString("worlds.arena", config.getString("instances.template-world", "duel_template"));
    }

    public void arenaWorld(String world) {
        config.set("worlds.arena", world);
    }

    public boolean instancesEnabled() {
        return config.getBoolean("instances.enabled", true);
    }

    public int instancePoolSize() {
        return Math.max(0, config.getInt("instances.pool-size", 2));
    }

    public boolean keepInventoryDefault() {
        return config.getBoolean("own-inventory.keep-inventory-default", true);
    }

    public boolean announcementsEnabled() {
        return config.getBoolean("announcements.enabled", true);
    }

    public int announcementIntervalSeconds() {
        return Math.max(5, config.getInt("announcements.interval-seconds", 30));
    }

    public boolean announceRanked() {
        return config.getBoolean("announcements.ranked", true);
    }

    public boolean announceUnranked() {
        return config.getBoolean("announcements.unranked", true);
    }

    public String wandMaterial() {
        return config.getString("regions.wand-material", "GOLDEN_AXE");
    }

    public boolean useOriginalLocation() {
        return config.getBoolean("lobby.use-original-location", false);
    }

    public Location lobby() {
        org.bukkit.configuration.ConfigurationSection section = config.getConfigurationSection("lobby");
        String worldName = config.getString("lobby.world");
        if (worldName == null || worldName.isBlank()) {
            worldName = config.getString("worlds.lobby");
        }
        if (worldName != null && !worldName.isBlank()) {
            org.bukkit.World world = org.bukkit.Bukkit.getWorld(worldName);
            if (world == null) {
                if (DuelsPlugin.get() != null) {
                    DuelsPlugin.get().getLogger().severe("[TELEPORT] Lumea lobby configurata '" + worldName + "' nu este incarcata. Nu se foloseste world ca fallback silentios.");
                }
                return LocationUtil.read(section, null, worldName);
            }
            return LocationUtil.read(section, world, worldName);
        }
        if (config.getBoolean("lobby.fallback-enabled", false)) {
            if (DuelsPlugin.get() != null) {
                DuelsPlugin.get().getLogger().warning("[TELEPORT] lobby.world lipseste; se foloseste fallback-ul explicit.");
            }
            return LocationUtil.read(section);
        }
        if (DuelsPlugin.get() != null) {
            DuelsPlugin.get().getLogger().severe("[TELEPORT] Niciun lobby configurat (lobby.world).");
        }
        return null;
    }

    public String configuredLobbyWorld() {
        String worldName = config.getString("lobby.world");
        if (worldName == null || worldName.isBlank()) {
            worldName = config.getString("worlds.lobby", "");
        }
        return worldName;
    }

    public boolean rankNametagEnabled() {
        return config.getBoolean("ranked.nametag-enabled", true);
    }

    public boolean promotionBroadcast() {
        return config.getBoolean("ranked.promotion-broadcast", true);
    }

    public int placementMatches() {
        return Math.max(0, config.getInt("ranked.placement-matches", 5));
    }

    public boolean scoreboardEnabled() {
        return config.getBoolean("scoreboard.enabled", true);
    }

    public boolean protectBlocks() {
        return config.getBoolean("arena-protection.protect-blocks", true);
    }

    public boolean preventExplosions() {
        return config.getBoolean("arena-protection.prevent-explosions", true);
    }

    public boolean preventFireSpread() {
        return config.getBoolean("arena-protection.prevent-fire-spread", true);
    }

    public boolean preventIceMelting() {
        return config.getBoolean("arena-protection.prevent-ice-melting", true);
    }

    public boolean preventFluidSpread() {
        return config.getBoolean("arena-protection.prevent-fluid-spread", true);
    }

    public boolean preventBuckets() {
        return config.getBoolean("arena-protection.prevent-buckets", true);
    }

    public int rankedQuitPenalty() {
        return Math.max(0, config.getInt("ranked.quit-penalty", 15));
    }

    public int queueCancelCooldownSeconds() {
        return Math.max(0, config.getInt("queue.cancel-cooldown-seconds", 3));
    }

    public int rematchSeconds() {
        return Math.max(5, config.getInt("match.rematch-seconds", 20));
    }

    public boolean rankProtection() {
        return config.getBoolean("ranked.rank-protection", true);
    }

    public boolean seasonResetOnChange() {
        return config.getBoolean("ranked.season.reset-on-change", false);
    }

    public String streakReward(int streak) {
        org.bukkit.configuration.ConfigurationSection section = config.getConfigurationSection("ranked.streak-rewards");
        if (section == null) {
            return "";
        }
        return section.getString(String.valueOf(streak), "");
    }

    public boolean hooksTab() {
        return config.getBoolean("hooks.tab", true);
    }

    public List<String> validate() {
        List<String> errors = new java.util.ArrayList<>();
        if (config.getString("prefix") == null) {
            errors.add("prefix lipsa");
        }
        if (matchDurationSeconds() < countdownSeconds()) {
            errors.add("match.duration-seconds trebuie sa fie mai mare decat countdown.seconds");
        }
        String db = databaseType().toLowerCase(Locale.ROOT);
        if (!db.equals("sqlite") && !db.equals("mysql") && !db.equals("mariadb")) {
            errors.add("database.type invalid: " + databaseType());
        }
        return errors;
    }

    public FileConfiguration raw() {
        return config;
    }
}
