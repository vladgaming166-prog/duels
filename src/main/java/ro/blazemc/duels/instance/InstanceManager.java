package ro.blazemc.duels.instance;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.util.Tasks;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public final class InstanceManager {
    private final DuelsPlugin plugin;
    private final AtomicLong nextId = new AtomicLong(1001);
    private final ConcurrentLinkedQueue<DuelInstance> idle = new ConcurrentLinkedQueue<>();
    private final Map<UUID, DuelInstance> allocated = new ConcurrentHashMap<>();
    private final File metadataFolder;

    public InstanceManager(DuelsPlugin plugin) {
        this.plugin = plugin;
        this.metadataFolder = new File(plugin.getDataFolder(), "instances");
        this.metadataFolder.mkdirs();
    }

    public boolean enabled() {
        return plugin.settings().instancesEnabled();
    }

    public boolean hasImmutableTemplate(Arena arena) {
        return snapshotPath(arena) != null;
    }

    public void start() {
        loadNextId();
        cleanupOrphans();
        if (!enabled()) {
            return;
        }
        int pool = plugin.settings().instancePoolSize();
        Tasks.async(() -> {
            for (int i = 0; i < pool; i++) {
                try {
                    DuelInstance prepared = prepareCopy(null);
                    if (prepared != null) {
                        idle.add(prepared);
                    }
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "Nu am putut pre-genera o instanta DUELS", ex);
                }
            }
            plugin.getLogger().info("Pool instante DUELS: " + idle.size());
        });
    }

    public CompletableFuture<DuelInstance> acquire(UUID matchId, Arena template) {
        if (!enabled()) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            DuelInstance instance = idle.poll();
            if (instance == null) {
                try {
                    instance = prepareCopy(template);
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "Copiere instanta esuata", ex);
                    return null;
                }
            }
            return instance;
        }).thenCompose(instance -> {
            if (instance == null) {
                return CompletableFuture.completedFuture(null);
            }
            CompletableFuture<DuelInstance> loaded = new CompletableFuture<>();
            Tasks.sync(() -> {
                try {
                    World world = Bukkit.createWorld(new WorldCreator(instance.worldName()));
                    if (world == null) {
                        loaded.complete(null);
                        return;
                    }
                    world.setAutoSave(false);
                    world.setKeepSpawnInMemory(false);
                    instance.world(world);
                    instance.matchId(matchId);
                    instance.boundArena(template.remapTo(world));
                    allocated.put(matchId, instance);
                    writeMetadata(instance);
                    Tasks.async(this::fillPool);
                    loaded.complete(instance);
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "Incarcare instanta esuata", ex);
                    loaded.complete(null);
                }
            });
            return loaded;
        });
    }

    public void release(DuelInstance instance) {
        if (instance == null) {
            return;
        }
        allocated.values().removeIf(existing -> existing.numericId() == instance.numericId());
        Tasks.sync(() -> {
            World world = instance.world() != null ? instance.world() : Bukkit.getWorld(instance.worldName());
            if (world != null) {
                for (Player player : new ArrayList<>(world.getPlayers())) {
                    Location lobby = plugin.settings().lobby();
                    if (lobby != null) {
                        player.teleport(lobby);
                    } else if (!Bukkit.getWorlds().isEmpty()) {
                        player.teleport(Bukkit.getWorlds().getFirst().getSpawnLocation());
                    }
                }
                world.getEntities().forEach(entity -> {
                    if (!(entity instanceof Player)) {
                        entity.remove();
                    }
                });
                Bukkit.unloadWorld(world, false);
            }
            Tasks.async(() -> {
                try {
                    WorldCopier.deleteRecursive(instance.folder().toPath());
                    Files.deleteIfExists(instance.metadataFile().toPath());
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.WARNING, "Curatare instanta " + instance.worldName() + " esuata", ex);
                }
            });
        });
    }

    public void release(UUID matchId) {
        DuelInstance instance = allocated.remove(matchId);
        if (instance != null) {
            release(instance);
        }
    }

    public DuelInstance byMatch(UUID matchId) {
        return allocated.get(matchId);
    }

    public void shutdown() {
        for (DuelInstance instance : new ArrayList<>(allocated.values())) {
            release(instance);
        }
        allocated.clear();
        DuelInstance idleInstance;
        while ((idleInstance = idle.poll()) != null) {
            try {
                WorldCopier.deleteRecursive(idleInstance.folder().toPath());
                Files.deleteIfExists(idleInstance.metadataFile().toPath());
            } catch (Exception ignored) {
            }
        }
    }

    private void fillPool() {
        while (idle.size() < plugin.settings().instancePoolSize()) {
            try {
                DuelInstance prepared = prepareCopy(null);
                if (prepared == null) {
                    break;
                }
                idle.add(prepared);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Reumplere pool instanta esuata", ex);
                break;
            }
        }
    }

    private DuelInstance prepareCopy(Arena arena) throws Exception {
        Path template = snapshotPath(arena);
        if (template == null || !Files.isDirectory(template)) {
            plugin.getLogger().warning("Template instanta DUELS lipsa. Foloseste arena live sau pune un snapshot in plugins/DUELS/templates/.");
            return null;
        }
        long id = nextId.getAndIncrement();
        persistNextId();
        String worldName = "duel_" + id;
        File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
        File meta = new File(metadataFolder, worldName + ".yml");
        WorldCopier.copyWorld(template, worldFolder.toPath());
        DuelInstance instance = new DuelInstance(id, worldName, worldFolder, meta);
        writeMetadata(instance);
        return instance;
    }

    private Path snapshotPath(Arena arena) {
        for (String name : templateNames(arena)) {
            File snapshot = new File(plugin.getDataFolder(), "templates/" + name);
            if (snapshot.isDirectory()) {
                return snapshot.toPath();
            }
        }
        return null;
    }

    private List<String> templateNames(Arena arena) {
        List<String> names = new ArrayList<>();
        if (arena != null && arena.worldName() != null && !arena.worldName().isBlank()) {
            names.add(arena.worldName());
        }
        String configured = plugin.settings().arenaWorld();
        if (configured != null && !configured.isBlank() && !names.contains(configured)) {
            names.add(configured);
        }
        return names;
    }

    private void writeMetadata(DuelInstance instance) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", instance.numericId());
        yaml.set("world", instance.worldName());
        yaml.set("match-id", instance.matchId() == null ? null : instance.matchId().toString());
        yaml.set("folder", instance.folder().getAbsolutePath());
        try {
            yaml.save(instance.metadataFile());
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Nu am putut scrie metadata instanta", ex);
        }
    }

    private void loadNextId() {
        File file = new File(metadataFolder, "next-id.yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        nextId.set(Math.max(1001, yaml.getLong("next-id", 1001)));
    }

    private void persistNextId() {
        File file = new File(metadataFolder, "next-id.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("next-id", nextId.get());
        try {
            yaml.save(file);
        } catch (Exception ignored) {
        }
    }

    private void cleanupOrphans() {
        File[] metas = metadataFolder.listFiles((dir, name) -> name.startsWith("duel_") && name.endsWith(".yml"));
        if (metas != null) {
            for (File meta : metas) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(meta);
                String worldName = yaml.getString("world", meta.getName().replace(".yml", ""));
                World world = Bukkit.getWorld(worldName);
                if (world != null && world.getPlayers().isEmpty()) {
                    Bukkit.unloadWorld(world, false);
                }
                File folder = new File(yaml.getString("folder", new File(Bukkit.getWorldContainer(), worldName).getAbsolutePath()));
                Tasks.async(() -> {
                    try {
                        WorldCopier.deleteRecursive(folder.toPath());
                        Files.deleteIfExists(meta.toPath());
                    } catch (Exception ex) {
                        plugin.getLogger().log(Level.WARNING, "Curatare orfana " + worldName + " esuata", ex);
                    }
                });
            }
        }
        File container = Bukkit.getWorldContainer();
        File[] leftover = container.listFiles((dir, name) -> name.startsWith("duel_"));
        if (leftover == null) {
            return;
        }
        for (File folder : leftover) {
            if (Bukkit.getWorld(folder.getName()) != null) {
                continue;
            }
            Tasks.async(() -> {
                try {
                    WorldCopier.deleteRecursive(folder.toPath());
                } catch (Exception ignored) {
                }
            });
        }
    }
}
