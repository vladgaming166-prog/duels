package ro.blazemc.duels.region;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ro.blazemc.duels.DuelsPlugin;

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

public final class RegionManager {
    private final DuelsPlugin plugin;
    private final Map<String, DuelRegion> regions = new ConcurrentHashMap<>();
    private final Map<UUID, Selection> selections = new ConcurrentHashMap<>();

    public RegionManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        regions.clear();
        File folder = new File(plugin.getDataFolder(), "regions");
        folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                String fallback = file.getName().substring(0, file.getName().length() - 4);
                DuelRegion region = DuelRegion.fromYaml(fallback, yaml);
                regions.put(region.id(), region);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Nu am putut incarca regiunea " + file.getName(), ex);
            }
        }
        plugin.getLogger().info("Regiuni DUELS incarcate: " + regions.size());
    }

    public void save(DuelRegion region) {
        File file = new File(plugin.getDataFolder(), "regions/" + region.id() + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        region.save(yaml);
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nu am putut salva regiunea " + region.id(), ex);
        }
        regions.put(region.id(), region);
    }

    public Selection selection(Player player) {
        return selections.computeIfAbsent(player.getUniqueId(), id -> new Selection());
    }

    public DuelRegion createFromSelection(Player player, String name) {
        Selection selection = selection(player);
        if (!selection.complete()) {
            return null;
        }
        DuelRegion region = regions.getOrDefault(name.toLowerCase(Locale.ROOT), new DuelRegion());
        region.id(name.toLowerCase(Locale.ROOT));
        region.name(name);
        region.worldName(selection.pos1().getWorld().getName());
        region.pos1(selection.pos1().toVector());
        region.pos2(selection.pos2().toVector());
        save(region);
        return region;
    }

    public DuelRegion at(Location location) {
        for (DuelRegion region : regions.values()) {
            if (region.contains(location)) {
                return region;
            }
        }
        return null;
    }

    public DuelRegion get(String id) {
        return id == null ? null : regions.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<DuelRegion> all() {
        return regions.values();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>(regions.keySet());
        ids.sort(String::compareTo);
        return ids;
    }

    public void clearSelection(UUID uuid) {
        selections.remove(uuid);
    }

    public static String format(Location location) {
        if (location == null || location.getWorld() == null) {
            return "-";
        }
        return location.getWorld().getName() + " " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    public static Vector blockVector(Location location) {
        return new Vector(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }
}
