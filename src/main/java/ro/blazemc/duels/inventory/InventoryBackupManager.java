package ro.blazemc.duels.inventory;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.util.Tasks;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;

public final class InventoryBackupManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, InventorySnapshot> active = new ConcurrentHashMap<>();
    private final Map<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> restoring = new ConcurrentHashMap<>();

    public InventoryBackupManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadPending() {
        File root = backupsRoot();
        if (!root.exists()) {
            return;
        }
        File[] players = root.listFiles(File::isDirectory);
        if (players == null) {
            return;
        }
        for (File playerFolder : players) {
            File[] files = playerFolder.listFiles((dir, name) -> name.endsWith(".yml") && !name.endsWith(".restored.yml"));
            if (files == null) {
                continue;
            }
            for (File file : files) {
                try {
                    YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                    InventorySnapshot snapshot = InventorySnapshot.read(yaml);
                    if (snapshot.state().canRestore() && !snapshot.restored()) {
                        active.put(snapshot.playerId(), snapshot);
                    }
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "Backup corupt: " + file.getAbsolutePath(), ex);
                }
            }
        }
        plugin.getLogger().info("Sesiuni de recuperare inventar incarcate: " + active.size());
    }

    public boolean backupOnly(Player player, UUID matchId) {
        ReentrantLock lock = lockFor(player.getUniqueId());
        lock.lock();
        try {
            if (active.containsKey(player.getUniqueId()) && active.get(player.getUniqueId()).state().active()) {
                return false;
            }
            InventorySnapshot snapshot = InventorySnapshot.capture(player, matchId);
            snapshot.state(BackupState.CREATED);
            persistBlocking(snapshot);
            active.put(player.getUniqueId(), snapshot);
            persistDatabaseMysqlSafe(snapshot);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Backup spectator esuat pentru " + player.getName(), ex);
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean backupAndApplyKit(Player player, Kit kit, UUID matchId) {
        ReentrantLock lock = lockFor(player.getUniqueId());
        lock.lock();
        try {
            if (active.containsKey(player.getUniqueId()) && active.get(player.getUniqueId()).state().active()) {
                plugin.getLogger().warning("Backup deja activ pentru " + player.getName() + " - se evita duplicarea.");
                return false;
            }
            InventorySnapshot snapshot = InventorySnapshot.capture(player, matchId);
            snapshot.state(BackupState.CREATED);
            persistBlocking(snapshot);
            active.put(player.getUniqueId(), snapshot);
            persistDatabaseMysqlSafe(snapshot);

            player.getInventory().clear();
            player.setItemOnCursor(ItemStack.empty());
            player.getInventory().setArmorContents(new ItemStack[4]);
            player.getInventory().setExtraContents(new ItemStack[player.getInventory().getExtraContents().length]);
            snapshot.state(BackupState.INVENTORY_CLEARED);
            persistBlocking(snapshot);

            kit.apply(player);
            snapshot.state(BackupState.IN_MATCH);
            persistBlocking(snapshot);
            persistDatabaseMysqlSafe(snapshot);
            plugin.getLogger().info("[INV] Snapshot IN_MATCH kit " + kit.id() + " pentru " + player.getName()
                    + " session=" + snapshot.sessionId());
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Backup inventar esuat pentru " + player.getName(), ex);
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean backupOwnInventory(Player player, UUID matchId, boolean keepInventory) {
        ReentrantLock lock = lockFor(player.getUniqueId());
        lock.lock();
        try {
            if (active.containsKey(player.getUniqueId()) && active.get(player.getUniqueId()).state().active()) {
                plugin.getLogger().warning("[INV] Backup deja activ pentru " + player.getName() + " - se evita duplicarea.");
                return false;
            }
            InventorySnapshot snapshot = InventorySnapshot.capture(player, matchId);
            snapshot.ownInventory(true);
            snapshot.keepInventory(keepInventory);
            snapshot.state(BackupState.CREATED);
            persistBlocking(snapshot);
            if (!fileFor(snapshot).exists()) {
                plugin.getLogger().severe("[INV] Persistenta snapshot a esuat pentru " + player.getName());
                return false;
            }
            active.put(player.getUniqueId(), snapshot);
            persistDatabaseMysqlSafe(snapshot);
            snapshot.state(BackupState.IN_MATCH);
            persistBlocking(snapshot);
            persistDatabaseMysqlSafe(snapshot);
            plugin.getLogger().info("[INV] Snapshot OWN_INVENTORY keep=" + keepInventory + " pentru "
                    + player.getName() + " session=" + snapshot.sessionId() + " match=" + matchId);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Backup inventar propriu esuat pentru " + player.getName(), ex);
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean consumeWithoutRestore(UUID uuid) {
        ReentrantLock lock = lockFor(uuid);
        lock.lock();
        try {
            InventorySnapshot snapshot = active.get(uuid);
            if (snapshot == null) {
                snapshot = loadFromDisk(uuid);
            }
            if (snapshot == null || snapshot.consumed() || snapshot.restored()) {
                return true;
            }
            plugin.getLogger().info("[INV] CONSUMED snapshot " + snapshot.sessionId() + " player=" + uuid
                    + " (fara restaurare, anti-duplicare)");
            snapshot.markConsumed();
            persistBlocking(snapshot);
            persistDatabaseMysqlSafe(snapshot);
            archive(snapshot);
            active.remove(uuid);
            restoring.remove(uuid);
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Consum snapshot esuat pentru " + uuid, ex);
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean restore(Player player, boolean teleportToSnapshot) {
        UUID uuid = player.getUniqueId();
        if (restoring.putIfAbsent(uuid, Boolean.TRUE) != null) {
            InventorySnapshot current = active.get(uuid);
            return current != null && current.restored();
        }
        ReentrantLock lock = lockFor(uuid);
        lock.lock();
        try {
            InventorySnapshot snapshot = active.get(uuid);
            if (snapshot == null) {
                snapshot = loadFromDisk(uuid);
            }
            if (snapshot == null || snapshot.restored() || snapshot.consumed() || !snapshot.state().canRestore()) {
                restoring.remove(uuid);
                return snapshot != null && snapshot.restored();
            }
            if (!InventoryPolicy.shouldRestore(snapshot.ownInventory(), snapshot.keepInventory(), snapshot.consumed())) {
                restoring.remove(uuid);
                return consumeWithoutRestore(uuid);
            }
            snapshot.state(BackupState.RESTORING);
            persistBlocking(snapshot);

            player.closeInventory();
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
            player.getInventory().clear();
            player.setItemOnCursor(ItemStack.empty());
            snapshot.apply(player);
            snapshot.markRestored();
            persistBlocking(snapshot);
            persistDatabaseMysqlSafe(snapshot);
            archive(snapshot);
            active.remove(uuid);
            restoring.remove(uuid);
            plugin.getLogger().info("[INV] RESTORED snapshot " + snapshot.sessionId() + " pentru " + player.getName());
            plugin.messages().send(player, "backup-restored");
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Restaurare inventar esuata pentru " + player.getName(), ex);
            plugin.messages().send(player, "backup-failed");
            restoring.remove(uuid);
            return false;
        } finally {
            lock.unlock();
        }
    }

    public void restoreIfNeeded(Player player) {
        if (!plugin.settings().restoreOnJoin()) {
            return;
        }
        InventorySnapshot snapshot = active.get(player.getUniqueId());
        if (snapshot == null) {
            snapshot = loadFromDisk(player.getUniqueId());
            if (snapshot != null) {
                active.put(player.getUniqueId(), snapshot);
            }
        }
        if (snapshot == null || snapshot.restored() || snapshot.consumed() || !snapshot.state().canRestore()) {
            return;
        }
        if (!InventoryPolicy.shouldRestore(snapshot.ownInventory(), snapshot.keepInventory(), snapshot.consumed())) {
            consumeWithoutRestore(player.getUniqueId());
            return;
        }
        plugin.messages().send(player, "backup-pending");
        restore(player, false);
    }

    public void restoreAllOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            InventorySnapshot snapshot = active.get(player.getUniqueId());
            if (snapshot != null && snapshot.state().canRestore()) {
                restore(player, false);
            }
        }
        flushJournal();
    }

    public boolean hasActiveBackup(UUID uuid) {
        InventorySnapshot snapshot = active.get(uuid);
        return snapshot != null && snapshot.state().active();
    }

    public InventorySnapshot snapshot(UUID uuid) {
        return active.get(uuid);
    }

    private void persistBlocking(InventorySnapshot snapshot) {
        File file = fileFor(snapshot);
        file.getParentFile().mkdirs();
        File temp = new File(file.getParentFile(), snapshot.sessionId() + ".yml.tmp");
        YamlConfiguration yaml = new YamlConfiguration();
        snapshot.write(yaml);
        try {
            yaml.save(temp);
            if (plugin.settings().fsync()) {
                temp.setWritable(true);
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException moveEx) {
            try {
                Files.copy(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(temp.toPath());
            } catch (IOException ex) {
                try {
                    yaml.save(file);
                } catch (IOException saveEx) {
                    plugin.getLogger().log(Level.SEVERE, "Nu am putut persista backup-ul " + snapshot.sessionId(), saveEx);
                }
            }
        }
        writeJournal();
    }

    private void persistDatabase(InventorySnapshot snapshot) {
        YamlConfiguration yaml = new YamlConfiguration();
        snapshot.write(yaml);
        String payload = yaml.saveToString();
        Tasks.async(() -> plugin.database().executeUpdate(
                """
                        INSERT INTO duels_backups (session_id, player_uuid, state, payload, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT(session_id) DO UPDATE SET state = excluded.state, payload = excluded.payload
                        """,
                snapshot.sessionId().toString(),
                snapshot.playerId().toString(),
                snapshot.state().name(),
                payload,
                snapshot.createdAt()
        ));
    }

    private InventorySnapshot loadFromDisk(UUID playerId) {
        File folder = new File(backupsRoot(), playerId.toString());
        if (!folder.exists()) {
            return null;
        }
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml") && !name.endsWith(".restored.yml"));
        if (files == null || files.length == 0) {
            return null;
        }
        InventorySnapshot newest = null;
        for (File file : files) {
            try {
                InventorySnapshot snapshot = InventorySnapshot.read(YamlConfiguration.loadConfiguration(file));
                if (snapshot.restored()) {
                    continue;
                }
                if (newest == null || snapshot.createdAt() > newest.createdAt()) {
                    newest = snapshot;
                }
            } catch (Exception ignored) {
            }
        }
        return newest;
    }

    private void archive(InventorySnapshot snapshot) {
        File file = fileFor(snapshot);
        File archived = new File(file.getParentFile(), snapshot.sessionId() + ".restored.yml");
        if (file.exists()) {
            try {
                Files.move(file.toPath(), archived.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        Tasks.async(() -> plugin.database().executeUpdate(
                "DELETE FROM duels_backups WHERE session_id = ?",
                snapshot.sessionId().toString()
        ));
    }

    private File fileFor(InventorySnapshot snapshot) {
        return new File(new File(backupsRoot(), snapshot.playerId().toString()), snapshot.sessionId() + ".yml");
    }

    private File backupsRoot() {
        return new File(plugin.getDataFolder(), plugin.settings().recoveryFolder());
    }

    private void writeJournal() {
        YamlConfiguration journal = new YamlConfiguration();
        List<String> sessions = new ArrayList<>();
        for (InventorySnapshot snapshot : active.values()) {
            if (snapshot.state().canRestore()) {
                sessions.add(snapshot.playerId() + ":" + snapshot.sessionId() + ":" + snapshot.state().name());
            }
        }
        journal.set("sessions", sessions);
        try {
            File file = new File(plugin.getDataFolder(), plugin.settings().journalFile());
            file.getParentFile().mkdirs();
            journal.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Nu am putut scrie jurnalul de recuperare", ex);
        }
    }

    private void flushJournal() {
        writeJournal();
    }

    private ReentrantLock lockFor(UUID uuid) {
        return locks.computeIfAbsent(uuid, key -> new ReentrantLock());
    }

    public Collection<InventorySnapshot> activeSnapshots() {
        return active.values();
    }

    public void fixSqliteUpsert() {
        // mysql uses ON DUPLICATE; handled separately if needed
    }

    public void persistDatabaseMysqlSafe(InventorySnapshot snapshot) {
        plugin.database().runAsync(connection -> {
            String sql;
            if (plugin.database().sqlite()) {
                sql = """
                        INSERT INTO duels_backups (session_id, player_uuid, state, payload, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT(session_id) DO UPDATE SET state = excluded.state, payload = excluded.payload
                        """;
            } else {
                sql = """
                        INSERT INTO duels_backups (session_id, player_uuid, state, payload, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE state = VALUES(state), payload = VALUES(payload)
                        """;
            }
            YamlConfiguration yaml = new YamlConfiguration();
            snapshot.write(yaml);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, snapshot.sessionId().toString());
                statement.setString(2, snapshot.playerId().toString());
                statement.setString(3, snapshot.state().name());
                statement.setString(4, yaml.saveToString());
                statement.setLong(5, snapshot.createdAt());
                statement.executeUpdate();
            }
        });
    }
}
