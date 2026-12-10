package ro.blazemc.duels.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.util.LocationUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Arena {
    private String id;
    private String name;
    private boolean enabled = true;
    private String worldName;
    private Location spawn1;
    private Location spawn2;
    private Location spectatorSpawn;
    private boolean boundsEnabled;
    private int minX, minY, minZ, maxX, maxY, maxZ;
    private final List<String> allowedKits = new ArrayList<>();
    private final List<String> worldGuardRegions = new ArrayList<>();
    private boolean allowOwnInventory = true;
    private final AtomicBoolean occupied = new AtomicBoolean(false);
    private UUID matchId;

    public static Arena fromYaml(String fallbackId, YamlConfiguration yaml) {
        Arena arena = new Arena();
        arena.id = yaml.getString("id", fallbackId).toLowerCase(Locale.ROOT);
        arena.name = yaml.getString("name", arena.id);
        arena.enabled = yaml.getBoolean("enabled", true);
        arena.worldName = yaml.getString("world", "world");
        World world = Bukkit.getWorld(arena.worldName);
        arena.spawn1 = LocationUtil.read(yaml.getConfigurationSection("spawn1"), world, arena.worldName);
        arena.spawn2 = LocationUtil.read(yaml.getConfigurationSection("spawn2"), world, arena.worldName);
        arena.spectatorSpawn = LocationUtil.read(yaml.getConfigurationSection("spectator-spawn"), world, arena.worldName);
        arena.bindWorlds();
        arena.boundsEnabled = yaml.getBoolean("bounds.enabled", false);
        arena.minX = yaml.getInt("bounds.min-x");
        arena.minY = yaml.getInt("bounds.min-y");
        arena.minZ = yaml.getInt("bounds.min-z");
        arena.maxX = yaml.getInt("bounds.max-x");
        arena.maxY = yaml.getInt("bounds.max-y");
        arena.maxZ = yaml.getInt("bounds.max-z");
        arena.allowedKits.addAll(yaml.getStringList("allowed-kits"));
        arena.worldGuardRegions.addAll(yaml.getStringList("worldguard-regions"));
        arena.allowOwnInventory = yaml.getBoolean("allow-own-inventory", true);
        return arena;
    }

    public void save(YamlConfiguration yaml) {
        yaml.set("id", id);
        yaml.set("name", name);
        yaml.set("enabled", enabled);
        yaml.set("world", worldName);
        bindWorlds();
        if (spawn1 != null) {
            LocationUtil.save(yaml.createSection("spawn1"), spawn1, worldName);
        }
        if (spawn2 != null) {
            LocationUtil.save(yaml.createSection("spawn2"), spawn2, worldName);
        }
        if (spectatorSpawn != null) {
            LocationUtil.save(yaml.createSection("spectator-spawn"), spectatorSpawn, worldName);
        }
        yaml.set("bounds.enabled", boundsEnabled);
        yaml.set("bounds.min-x", minX);
        yaml.set("bounds.min-y", minY);
        yaml.set("bounds.min-z", minZ);
        yaml.set("bounds.max-x", maxX);
        yaml.set("bounds.max-y", maxY);
        yaml.set("bounds.max-z", maxZ);
        yaml.set("allowed-kits", allowedKits);
        yaml.set("worldguard-regions", worldGuardRegions);
        yaml.set("allow-own-inventory", allowOwnInventory);
    }

    public Arena remapTo(World world) {
        Arena copy = new Arena();
        copy.id = id;
        copy.name = name;
        copy.enabled = enabled;
        copy.worldName = world.getName();
        copy.spawn1 = remap(spawn1, world);
        copy.spawn2 = remap(spawn2, world);
        copy.spectatorSpawn = remap(spectatorSpawn, world);
        copy.boundsEnabled = boundsEnabled;
        copy.minX = minX;
        copy.minY = minY;
        copy.minZ = minZ;
        copy.maxX = maxX;
        copy.maxY = maxY;
        copy.maxZ = maxZ;
        copy.allowedKits.addAll(allowedKits);
        copy.allowOwnInventory = allowOwnInventory;
        return copy;
    }

    private static Location remap(Location location, World world) {
        if (location == null) {
            return null;
        }
        Location clone = location.clone();
        clone.setWorld(world);
        return clone;
    }

    public boolean ready() {
        bindWorlds();
        return enabled && world() != null && spawn1 != null && spawn2 != null;
    }

    public void bindWorlds() {
        World world = world();
        if (world == null) {
            return;
        }
        bind(spawn1, world);
        bind(spawn2, world);
        bind(spectatorSpawn, world);
    }

    private void bind(Location location, World world) {
        if (location != null && location.getWorld() == null) {
            location.setWorld(world);
        }
    }

    public boolean supports(Kit kit) {
        if (kit == null) {
            return allowOwnInventory;
        }
        if (!kit.allowsArena(id)) {
            return false;
        }
        return allowedKits.isEmpty() || allowedKits.contains(kit.id());
    }

    public boolean claim(UUID matchId) {
        if (occupied.compareAndSet(false, true)) {
            this.matchId = matchId;
            return true;
        }
        return false;
    }

    public void release(UUID matchId) {
        if (this.matchId == null || this.matchId.equals(matchId)) {
            this.matchId = null;
            occupied.set(false);
        }
    }

    public boolean inside(Location location) {
        if (!boundsEnabled || location == null || location.getWorld() == null) {
            return true;
        }
        if (worldName != null && !location.getWorld().getName().equals(worldName)) {
            return false;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= Math.min(minX, maxX) && x <= Math.max(minX, maxX)
                && y >= Math.min(minY, maxY) && y <= Math.max(minY, maxY)
                && z >= Math.min(minZ, maxZ) && z <= Math.max(minZ, maxZ);
    }

    public void pushBack(Player player, Location spawn) {
        if (spawn != null) {
            player.teleportAsync(spawn);
            player.setVelocity(new Vector(0, 0, 0));
        }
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

    public boolean enabled() {
        return enabled;
    }

    public void enabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String worldName() {
        return worldName;
    }

    public void worldName(String worldName) {
        this.worldName = worldName;
    }

    public Location spawn1() {
        bindWorlds();
        return spawn1;
    }

    public void spawn1(Location spawn1) {
        this.spawn1 = spawn1;
        if (spawn1 != null && spawn1.getWorld() != null) {
            this.worldName = spawn1.getWorld().getName();
        }
    }

    public Location spawn2() {
        bindWorlds();
        return spawn2;
    }

    public void spawn2(Location spawn2) {
        this.spawn2 = spawn2;
        if (spawn2 != null && spawn2.getWorld() != null) {
            this.worldName = spawn2.getWorld().getName();
        }
    }

    public Location spectatorSpawn() {
        bindWorlds();
        return spectatorSpawn == null ? (spawn1() == null ? null : spawn1().clone().add(0, 8, 0)) : spectatorSpawn;
    }

    public void spectatorSpawn(Location spectatorSpawn) {
        this.spectatorSpawn = spectatorSpawn;
    }

    public boolean occupied() {
        return occupied.get();
    }

    public List<String> worldGuardRegions() {
        return worldGuardRegions;
    }

    public boolean allowOwnInventory() {
        return allowOwnInventory;
    }

    public void bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.boundsEnabled = true;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }
}
