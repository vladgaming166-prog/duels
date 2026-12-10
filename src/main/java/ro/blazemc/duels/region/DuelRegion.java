package ro.blazemc.duels.region;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DuelRegion {
    private String id;
    private String name;
    private String worldName;
    private Vector pos1;
    private Vector pos2;
    private boolean enabled = true;
    private boolean pvpEnabled = true;
    private boolean allowProjectiles = true;
    private boolean allowOwnInventory = true;
    private final List<String> allowedKits = new ArrayList<>();
    private String linkedArena;

    public static DuelRegion fromYaml(String fallbackId, YamlConfiguration yaml) {
        DuelRegion region = new DuelRegion();
        region.id = yaml.getString("id", fallbackId).toLowerCase(Locale.ROOT);
        region.name = yaml.getString("name", region.id);
        region.worldName = yaml.getString("world", "world");
        region.enabled = yaml.getBoolean("enabled", true);
        region.pvpEnabled = yaml.getBoolean("pvp.enabled", true);
        region.allowProjectiles = yaml.getBoolean("pvp.allow-projectiles", true);
        region.allowOwnInventory = yaml.getBoolean("allow-own-inventory", true);
        region.allowedKits.addAll(yaml.getStringList("allowed-kits"));
        region.linkedArena = yaml.getString("linked-arena");
        if (yaml.isConfigurationSection("pos1")) {
            region.pos1 = new Vector(yaml.getDouble("pos1.x"), yaml.getDouble("pos1.y"), yaml.getDouble("pos1.z"));
        }
        if (yaml.isConfigurationSection("pos2")) {
            region.pos2 = new Vector(yaml.getDouble("pos2.x"), yaml.getDouble("pos2.y"), yaml.getDouble("pos2.z"));
        }
        return region;
    }

    public void save(YamlConfiguration yaml) {
        yaml.set("id", id);
        yaml.set("name", name);
        yaml.set("world", worldName);
        yaml.set("enabled", enabled);
        yaml.set("pvp.enabled", pvpEnabled);
        yaml.set("pvp.allow-projectiles", allowProjectiles);
        yaml.set("allow-own-inventory", allowOwnInventory);
        yaml.set("allowed-kits", allowedKits);
        yaml.set("linked-arena", linkedArena);
        if (pos1 != null) {
            yaml.set("pos1.x", pos1.getX());
            yaml.set("pos1.y", pos1.getY());
            yaml.set("pos1.z", pos1.getZ());
        }
        if (pos2 != null) {
            yaml.set("pos2.x", pos2.getX());
            yaml.set("pos2.y", pos2.getY());
            yaml.set("pos2.z", pos2.getZ());
        }
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null || pos1 == null || pos2 == null) {
            return false;
        }
        if (worldName != null && !worldName.equalsIgnoreCase(location.getWorld().getName())) {
            return false;
        }
        return contains(location.getWorld().getName(), location.getX(), location.getY(), location.getZ());
    }

    public boolean contains(String world, double x, double y, double z) {
        if (!enabled || pos1 == null || pos2 == null) {
            return false;
        }
        if (worldName != null && world != null && !worldName.equalsIgnoreCase(world)) {
            return false;
        }
        double minX = Math.min(pos1.getX(), pos2.getX());
        double maxX = Math.max(pos1.getX(), pos2.getX());
        double minY = Math.min(pos1.getY(), pos2.getY());
        double maxY = Math.max(pos1.getY(), pos2.getY());
        double minZ = Math.min(pos1.getZ(), pos2.getZ());
        double maxZ = Math.max(pos1.getZ(), pos2.getZ());
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public boolean allowsKit(String kitId) {
        return allowedKits.isEmpty() || (kitId != null && allowedKits.contains(kitId));
    }

    public World world() {
        return worldName == null ? null : Bukkit.getWorld(worldName);
    }

    public String id() {
        return id;
    }

    public void id(String id) {
        this.id = id;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
    }

    public String worldName() {
        return worldName;
    }

    public void worldName(String worldName) {
        this.worldName = worldName;
    }

    public Vector pos1() {
        return pos1;
    }

    public void pos1(Vector pos1) {
        this.pos1 = pos1;
    }

    public Vector pos2() {
        return pos2;
    }

    public void pos2(Vector pos2) {
        this.pos2 = pos2;
    }

    public boolean enabled() {
        return enabled;
    }

    public void enabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean pvpEnabled() {
        return pvpEnabled;
    }

    public boolean allowProjectiles() {
        return allowProjectiles;
    }

    public boolean allowOwnInventory() {
        return allowOwnInventory;
    }

    public List<String> allowedKits() {
        return allowedKits;
    }

    public String linkedArena() {
        return linkedArena;
    }

    public void linkedArena(String linkedArena) {
        this.linkedArena = linkedArena;
    }
}
