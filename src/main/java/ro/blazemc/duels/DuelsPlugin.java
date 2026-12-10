package ro.blazemc.duels;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import ro.blazemc.duels.arena.ArenaManager;
import ro.blazemc.duels.challenge.ChallengeManager;
import ro.blazemc.duels.command.DuelsCommand;
import ro.blazemc.duels.command.SimpleDuelCommand;
import ro.blazemc.duels.config.ConfigManager;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.config.Settings;
import ro.blazemc.duels.database.DatabaseManager;
import ro.blazemc.duels.elo.EloService;
import ro.blazemc.duels.gui.GuiManager;
import ro.blazemc.duels.hook.HookManager;
import ro.blazemc.duels.instance.InstanceManager;
import ro.blazemc.duels.inventory.InventoryBackupManager;
import ro.blazemc.duels.kit.KitManager;
import ro.blazemc.duels.listener.ArenaProtectionListener;
import ro.blazemc.duels.listener.ConnectionListener;
import ro.blazemc.duels.listener.GuiListener;
import ro.blazemc.duels.listener.MatchListener;
import ro.blazemc.duels.listener.ProtectionListener;
import ro.blazemc.duels.listener.RankDisplayListener;
import ro.blazemc.duels.listener.RegionPvpListener;
import ro.blazemc.duels.rank.RankDisplayService;
import ro.blazemc.duels.rank.RankManager;
import ro.blazemc.duels.scoreboard.DuelsScoreboard;
import ro.blazemc.duels.match.MatchManager;
import ro.blazemc.duels.preference.PreferenceStore;
import ro.blazemc.duels.queue.AnnouncementManager;
import ro.blazemc.duels.queue.QueueManager;
import ro.blazemc.duels.region.RegionManager;
import ro.blazemc.duels.region.WandListener;
import ro.blazemc.duels.session.SessionManager;
import ro.blazemc.duels.spectator.SpectatorManager;
import ro.blazemc.duels.statistics.StatsManager;

public final class DuelsPlugin extends JavaPlugin {
    private static DuelsPlugin instance;

    private ConfigManager configs;
    private DatabaseManager database;
    private InventoryBackupManager backups;
    private KitManager kits;
    private ArenaManager arenas;
    private RegionManager regions;
    private InstanceManager instances;
    private PreferenceStore preferences;
    private SessionManager sessions;
    private StatsManager stats;
    private EloService elo;
    private MatchManager matches;
    private QueueManager queues;
    private AnnouncementManager announcements;
    private ChallengeManager challenges;
    private SpectatorManager spectators;
    private GuiManager guis;
    private HookManager hooks;
    private WandListener wand;
    private RankManager ranks;
    private RankDisplayService ranksDisplay;
    private DuelsScoreboard scoreboards;

    public static DuelsPlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        configs = new ConfigManager(this);
        configs.load();

        database = new DatabaseManager(this);
        database.start();

        backups = new InventoryBackupManager(this);
        backups.loadPending();

        kits = new KitManager(this);
        kits.load();
        arenas = new ArenaManager(this);
        arenas.load();
        regions = new RegionManager(this);
        regions.load();
        instances = new InstanceManager(this);
        preferences = new PreferenceStore(this);
        sessions = new SessionManager();
        stats = new StatsManager(this);
        stats.start();
        elo = new EloService(this);
        ranks = new RankManager(this);
        ranksDisplay = new RankDisplayService(this);
        scoreboards = new DuelsScoreboard(this);
        matches = new MatchManager(this);
        matches.startTicker();
        queues = new QueueManager(this);
        queues.start();
        announcements = new AnnouncementManager(this);
        announcements.start();
        challenges = new ChallengeManager(this);
        spectators = new SpectatorManager(this);
        guis = new GuiManager(this);
        hooks = new HookManager(this);
        hooks.setup();
        wand = new WandListener(this);
        instances.start();
        scoreboards.start();

        getServer().getPluginManager().registerEvents(new ConnectionListener(this), this);
        getServer().getPluginManager().registerEvents(new MatchListener(this), this);
        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new ArenaProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new RegionPvpListener(this), this);
        getServer().getPluginManager().registerEvents(new RankDisplayListener(this), this);
        getServer().getPluginManager().registerEvents(wand, this);

        DuelsCommand command = new DuelsCommand(this);
        PluginCommand pluginCommand = getCommand("duels");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        } else {
            getLogger().severe("Comanda /duels nu este declarata in plugin.yml");
        }
        SimpleDuelCommand simple = new SimpleDuelCommand(this);
        PluginCommand simpleCommand = getCommand("simpleduelmenu");
        if (simpleCommand != null) {
            simpleCommand.setExecutor(simple);
            simpleCommand.setTabCompleter(simple);
        } else {
            getLogger().severe("Comanda /simpleduelmenu nu este declarata in plugin.yml");
        }

        getLogger().info("DUELS a fost activat. Kituri: " + kits.all().size()
                + " | Arene: " + arenas.all().size()
                + " | Regiuni: " + regions.all().size());
    }

    @Override
    public void onDisable() {
        if (matches != null) {
            matches.shutdown();
        }
        if (queues != null) {
            queues.clear();
        }
        if (spectators != null) {
            spectators.shutdown();
        }
        if (scoreboards != null) {
            scoreboards.shutdown();
        }
        if (ranksDisplay != null) {
            ranksDisplay.shutdown();
        }
        if (instances != null) {
            instances.shutdown();
        }
        if (settings() != null && settings().restoreOnShutdown() && backups != null) {
            backups.restoreAllOnline();
        }
        if (stats != null) {
            stats.shutdown();
        }
        if (database != null) {
            database.shutdown();
        }
        instance = null;
        getLogger().info("DUELS a fost dezactivat. Toate backup-urile au fost persistate.");
    }

    public void reloadAll() {
        configs.load();
        kits.load();
        arenas.load();
        if (regions != null) {
            regions.load();
        }
        if (ranks != null) {
            ranks.reload();
        }
        if (ranksDisplay != null) {
            ranksDisplay.refreshAll();
        }
    }

    public RankManager ranks() {
        return ranks;
    }

    public RankDisplayService ranksDisplay() {
        return ranksDisplay;
    }

    public DuelsScoreboard scoreboards() {
        return scoreboards;
    }

    public ConfigManager configs() {
        return configs;
    }

    public Settings settings() {
        return configs.settings();
    }

    public Messages messages() {
        return configs.messages();
    }

    public DatabaseManager database() {
        return database;
    }

    public InventoryBackupManager backups() {
        return backups;
    }

    public KitManager kits() {
        return kits;
    }

    public ArenaManager arenas() {
        return arenas;
    }

    public RegionManager regions() {
        return regions;
    }

    public InstanceManager instances() {
        return instances;
    }

    public PreferenceStore preferences() {
        return preferences;
    }

    public SessionManager sessions() {
        return sessions;
    }

    public StatsManager stats() {
        return stats;
    }

    public EloService elo() {
        return elo;
    }

    public MatchManager matches() {
        return matches;
    }

    public QueueManager queues() {
        return queues;
    }

    public AnnouncementManager announcements() {
        return announcements;
    }

    public ChallengeManager challenges() {
        return challenges;
    }

    public SpectatorManager spectators() {
        return spectators;
    }

    public GuiManager guis() {
        return guis;
    }

    public HookManager hooks() {
        return hooks;
    }

    public WandListener wand() {
        return wand;
    }
}
