package ro.blazemc.duels.kit;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class KitManager {
    private final DuelsPlugin plugin;
    private final Map<String, Kit> kits = new ConcurrentHashMap<>();

    public KitManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        kits.clear();
        File folder = new File(plugin.getDataFolder(), "kits");
        folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                String fallback = file.getName().substring(0, file.getName().length() - 4);
                Kit kit = Kit.fromYaml(fallback, yaml);
                if (kit.id() == null || kit.id().isBlank()) {
                    plugin.getLogger().warning("Kit invalid (id lipsa): " + file.getName());
                    continue;
                }
                kits.put(kit.id(), kit);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Nu am putut incarca kitul " + file.getName(), ex);
            }
        }
        plugin.getLogger().info("Kituri incarcate: " + kits.size());
    }

    public void save(Kit kit) {
        File file = new File(plugin.getDataFolder(), "kits/" + kit.id() + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        kit.save(yaml);
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nu am putut salva kitul " + kit.id(), ex);
        }
        kits.put(kit.id(), kit);
    }

    public boolean delete(String id) {
        Kit removed = kits.remove(id.toLowerCase(Locale.ROOT));
        File file = new File(plugin.getDataFolder(), "kits/" + id.toLowerCase(Locale.ROOT) + ".yml");
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Nu am putut sterge fisierul kitului " + id);
        }
        return removed != null || !file.exists();
    }

    public Kit createFromPlayer(Player player, String name) {
        Kit kit = new Kit();
        kit.id(name.toLowerCase(Locale.ROOT));
        kit.name("<gradient:#00FF88:#00AA55><bold>" + name + "</bold></gradient>");
        kit.captureFrom(player);
        kit.enabled(true);
        kit.queueEnabled(true);
        kit.ranked(true);
        kit.unranked(true);
        save(kit);
        return kit;
    }

    public Kit get(String id) {
        return id == null ? null : kits.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<Kit> all() {
        return kits.values();
    }

    public List<Kit> enabled() {
        List<Kit> list = new ArrayList<>();
        for (Kit kit : kits.values()) {
            if (kit.enabled()) {
                list.add(kit);
            }
        }
        list.sort(Comparator.comparingInt(Kit::guiSlot).thenComparing(kit -> kit.id()));
        return list;
    }

    public List<Kit> queueable(boolean ranked) {
        List<Kit> list = new ArrayList<>();
        for (Kit kit : enabled()) {
            if (!kit.queueEnabled()) {
                continue;
            }
            if (ranked && !kit.ranked()) {
                continue;
            }
            if (!ranked && !kit.unranked()) {
                continue;
            }
            list.add(kit);
        }
        return list;
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>(kits.keySet());
        ids.sort(String::compareTo);
        return ids;
    }
}
