package ro.blazemc.duels.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

public final class LocationUtil {
    private LocationUtil() {
    }

    public static void save(ConfigurationSection section, Location location) {
        save(section, location, null);
    }

    public static void save(ConfigurationSection section, Location location, String fallbackWorld) {
        if (section == null || location == null) {
            return;
        }
        String worldName = location.getWorld() != null ? location.getWorld().getName() : fallbackWorld;
        if (worldName != null && !worldName.isBlank()) {
            section.set("world", worldName);
        }
        section.set("x", location.getX());
        section.set("y", location.getY());
        section.set("z", location.getZ());
        section.set("yaw", location.getYaw());
        section.set("pitch", location.getPitch());
    }

    public static @Nullable Location read(ConfigurationSection section) {
        return read(section, null, null);
    }

    public static @Nullable Location read(ConfigurationSection section, World fallbackWorld) {
        return read(section, fallbackWorld, fallbackWorld == null ? null : fallbackWorld.getName());
    }

    public static @Nullable Location read(ConfigurationSection section, World fallbackWorld, String fallbackWorldName) {
        if (section == null) {
            return null;
        }
        String worldName = section.getString("world", fallbackWorldName);
        World world = fallbackWorld;
        if (worldName != null && !worldName.isBlank()) {
            World loaded = Bukkit.getWorld(worldName);
            if (loaded != null) {
                world = loaded;
            }
        }
        if (!section.contains("x") && !section.contains("y") && !section.contains("z")) {
            return null;
        }
        return new Location(
                world,
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw"),
                (float) section.getDouble("pitch")
        );
    }

    public static boolean sameBlock(Location from, Location to) {
        if (from == null || to == null) {
            return true;
        }
        return from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ();
    }
}
