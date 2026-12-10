package ro.blazemc.duels.preference;

import ro.blazemc.duels.DuelsPlugin;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PreferenceStore {
    private final DuelsPlugin plugin;
    private final Map<UUID, PlayerPreferences> cache = new ConcurrentHashMap<>();

    public PreferenceStore(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load(UUID uuid) {
        plugin.database().queryAsync(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM duels_prefs WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                try (ResultSet set = statement.executeQuery()) {
                    boolean keep = plugin.settings().keepInventoryDefault();
                    boolean announce = true;
                    boolean own = true;
                    if (set.next()) {
                        keep = set.getInt("keep_inventory") == 1;
                        announce = set.getInt("announce_queue") == 1;
                        try {
                            own = set.getInt("announce_own") == 1;
                        } catch (java.sql.SQLException ignored) {
                            own = announce;
                        }
                    }
                    return new PlayerPreferences(uuid, keep, announce, own);
                }
            }
        }).thenAccept(prefs -> {
            if (prefs != null) {
                cache.put(uuid, prefs);
            }
        });
    }

    public PlayerPreferences get(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> new PlayerPreferences(id, plugin.settings().keepInventoryDefault(), true));
    }

    public void save(PlayerPreferences prefs) {
        cache.put(prefs.uuid(), prefs);
        plugin.database().runAsync(connection -> {
            String sql;
            if (plugin.database().sqlite()) {
                sql = """
                        INSERT INTO duels_prefs (uuid, keep_inventory, announce_queue, announce_own)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET keep_inventory = excluded.keep_inventory, announce_queue = excluded.announce_queue, announce_own = excluded.announce_own
                        """;
            } else {
                sql = """
                        INSERT INTO duels_prefs (uuid, keep_inventory, announce_queue, announce_own)
                        VALUES (?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE keep_inventory = VALUES(keep_inventory), announce_queue = VALUES(announce_queue), announce_own = VALUES(announce_own)
                        """;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, prefs.uuid().toString());
                statement.setInt(2, prefs.keepInventory() ? 1 : 0);
                statement.setInt(3, prefs.announceQueue() ? 1 : 0);
                statement.setInt(4, prefs.announceOwn() ? 1 : 0);
                statement.executeUpdate();
            }
        });
    }

    public boolean keepInventory(UUID uuid) {
        return get(uuid).keepInventory();
    }

    public void toggleKeepInventory(UUID uuid) {
        PlayerPreferences prefs = get(uuid);
        prefs.keepInventory(!prefs.keepInventory());
        save(prefs);
    }

    public void unload(UUID uuid) {
        PlayerPreferences prefs = cache.remove(uuid);
        if (prefs != null) {
            save(prefs);
        }
    }
}
