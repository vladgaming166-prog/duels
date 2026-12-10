package ro.blazemc.duels.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.blazemc.duels.DuelsPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public final class ConfigManager {
    private final DuelsPlugin plugin;
    private Settings settings;
    private Messages messages;
    private final Map<String, FileConfiguration> menus = new HashMap<>();

    public ConfigManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        mergeDefaults(plugin.getConfig(), "config.yml");
        plugin.saveConfig();
        copyIfMissing("messages.yml");
        copyIfMissing("menus/main.yml");
        copyIfMissing("menus/queue.yml");
        copyIfMissing("menus/kits.yml");
        copyIfMissing("menus/stats.yml");
        copyIfMissing("menus/leaderboard.yml");
        copyIfMissing("menus/matches.yml");
        copyIfMissing("menus/recent.yml");
        copyIfMissing("menus/admin.yml");
        copyIfMissing("menus/kiteditor.yml");
        copyIfMissing("menus/challenge.yml");
        copyIfMissing("menus/spectate.yml");
        copyIfMissing("menus/simple.yml");
        copyIfMissing("menus/ranked.yml");
        copyIfMissing("regions/arena1.yml");
        copyDirectoryIfMissing("kits");
        copyDirectoryIfMissing("arenas");
        new File(plugin.getDataFolder(), "data/backups").mkdirs();

        settings = new Settings(plugin.getConfig());
        List<String> errors = settings.validate();
        if (!errors.isEmpty()) {
            plugin.getLogger().warning("Config DUELS are probleme: " + errors);
        }

        FileConfiguration messagesFile = yaml("messages.yml");
        mergeDefaults(messagesFile, "messages.yml");
        messages = new Messages(messagesFile, settings);

        menus.clear();
        File menusFolder = new File(plugin.getDataFolder(), "menus");
        File[] files = menusFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File file : files) {
                String id = file.getName().substring(0, file.getName().length() - 4);
                menus.put(id, YamlConfiguration.loadConfiguration(file));
            }
        }
    }

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public FileConfiguration menu(String id) {
        return menus.get(id);
    }

    public File yamlFile(String path) {
        return new File(plugin.getDataFolder(), path);
    }

    public FileConfiguration yaml(String path) {
        File file = yamlFile(path);
        if (!file.exists()) {
            copyIfMissing(path);
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    public void saveYaml(FileConfiguration configuration, String path) {
        try {
            configuration.save(yamlFile(path));
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nu am putut salva " + path, ex);
        }
    }

    public void copyIfMissing(String path) {
        File out = new File(plugin.getDataFolder(), path);
        if (out.exists()) {
            return;
        }
        out.getParentFile().mkdirs();
        plugin.saveResource(path, false);
    }

    private void copyDirectoryIfMissing(String directory) {
        File folder = new File(plugin.getDataFolder(), directory);
        if (folder.exists()) {
            return;
        }
        folder.mkdirs();
        String[] defaults = switch (directory) {
            case "kits" -> new String[]{"classic.yml", "nodebuff.yml", "mace.yml", "sword.yml", "axe.yml", "custom.yml"};
            case "arenas" -> new String[]{"arena1.yml"};
            default -> new String[0];
        };
        for (String file : defaults) {
            copyIfMissing(directory + "/" + file);
        }
    }

    private void mergeDefaults(FileConfiguration file, String resource) {
        try (InputStream stream = plugin.getResource(resource)) {
            if (stream == null) {
                return;
            }
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            file.setDefaults(defaults);
            file.options().copyDefaults(true);
            for (String key : defaults.getKeys(true)) {
                if (!file.contains(key)) {
                    file.set(key, defaults.get(key));
                }
            }
            file.save(yamlFile(resource));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Nu am putut combina default-urile pentru " + resource, ex);
        }
    }
}
