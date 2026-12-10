package ro.blazemc.duels.arena;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class ArenaManager {
    private final DuelsPlugin plugin;
    private final Map<String, Arena> arenas = new ConcurrentHashMap<>();

    public ArenaManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        arenas.clear();
        File folder = new File(plugin.getDataFolder(), "arenas");
        folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                String fallback = file.getName().substring(0, file.getName().length() - 4);
                Arena arena = Arena.fromYaml(fallback, yaml);
                if (arena.world() == null) {
                    plugin.getLogger().warning("Arena " + arena.id() + " are lumea lipsa: " + arena.worldName());
                }
                arenas.put(arena.id(), arena);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Nu am putut incarca arena " + file.getName(), ex);
            }
        }
        plugin.getLogger().info("Arene incarcate: " + arenas.size());
    }

    public void save(Arena arena) {
        File file = new File(plugin.getDataFolder(), "arenas/" + arena.id() + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        arena.save(yaml);
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nu am putut salva arena " + arena.id(), ex);
        }
        arenas.put(arena.id(), arena);
    }

    public Arena create(String name, Player creator) {
        Arena arena = new Arena();
        arena.id(name.toLowerCase(Locale.ROOT));
        arena.name(name);
        arena.worldName(creator.getWorld().getName());
        arena.spawn1(creator.getLocation().clone());
        arenas.put(arena.id(), arena);
        save(arena);
        return arena;
    }

    public boolean delete(String id) {
        Arena arena = arenas.remove(id.toLowerCase(Locale.ROOT));
        File file = new File(plugin.getDataFolder(), "arenas/" + id.toLowerCase(Locale.ROOT) + ".yml");
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Nu am putut sterge fisierul arenei " + id);
        }
        return arena != null;
    }

    public Arena get(String id) {
        return id == null ? null : arenas.get(id.toLowerCase(Locale.ROOT));
    }

    public Arena claim(Kit kit, UUID matchId) {
        return claim(kit, matchId, true);
    }

    public Arena select(Kit kit) {
        List<Arena> ranked = ranked(kit, true);
        return ranked.isEmpty() ? null : ranked.getFirst();
    }

    public Arena template(Kit kit) {
        List<Arena> ranked = ranked(kit, false);
        return ranked.isEmpty() ? null : ranked.getFirst();
    }

    public Arena claim(Kit kit, UUID matchId, boolean occupy) {
        for (Arena arena : ranked(kit, true)) {
            if (occupy && arena.occupied()) {
                continue;
            }
            if (!occupy) {
                return arena;
            }
            if (arena.claim(matchId)) {
                return arena;
            }
        }
        return null;
    }

    private List<Arena> ranked(Kit kit, boolean requireReady) {
        List<Arena> list = new ArrayList<>();
        for (Arena arena : arenas.values()) {
            arena.bindWorlds();
            if (requireReady) {
                if (!arena.ready() || !arena.supports(kit)) {
                    continue;
                }
            } else if (!arena.enabled() || arena.spawn1() == null || arena.spawn2() == null || !arena.supports(kit)) {
                continue;
            }
            if (plugin.hooks() != null && !plugin.hooks().worldGuardAllows(arena)) {
                continue;
            }
            list.add(arena);
        }
        list.sort((a, b) -> {
            int score = Integer.compare(score(b), score(a));
            if (score != 0) {
                return score;
            }
            return a.id().compareTo(b.id());
        });
        return list;
    }

    private int score(Arena arena) {
        int score = 0;
        String world = arena.worldName();
        String preferred = plugin.settings().arenaWorld();
        if (world != null && !world.equalsIgnoreCase("world") && !world.equalsIgnoreCase("duel_template")) {
            score += 10;
        }
        if (preferred != null && !preferred.isBlank() && !preferred.equalsIgnoreCase("duel_template")
                && preferred.equalsIgnoreCase(world)) {
            score += 20;
        }
        if ("arena1".equals(arena.id())) {
            score -= 5;
        }
        if (arena.world() != null) {
            score += 2;
        }
        if (!arena.occupied()) {
            score += 3;
        }
        return score;
    }

    public void release(Arena arena, UUID matchId) {
        if (arena != null) {
            arena.release(matchId);
        }
    }

    public Collection<Arena> all() {
        return arenas.values();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>(arenas.keySet());
        ids.sort(String::compareTo);
        return ids;
    }

    public void setSpawn(Arena arena, int slot, Location location) {
        if (slot == 1) {
            arena.spawn1(location);
        } else {
            arena.spawn2(location);
        }
        save(arena);
    }
}
