package ro.blazemc.duels.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;

import java.lang.reflect.Method;

public final class HookManager {
    private final DuelsPlugin plugin;
    private Object luckPerms;
    private Object economy;
    private boolean worldGuard;
    private boolean placeholderApi;

    public HookManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void setup() {
        if (plugin.settings().hooksPlaceholderApi() && Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                new ro.blazemc.duels.placeholder.DuelsExpansion(plugin).register();
                placeholderApi = true;
                plugin.getLogger().info("PlaceholderAPI conectat.");
            } catch (Throwable ex) {
                plugin.getLogger().warning("PlaceholderAPI prezent, dar expansion-ul nu a putut fi inregistrat: " + ex.getMessage());
            }
        }
        if (plugin.settings().hooksLuckPerms() && Bukkit.getPluginManager().getPlugin("LuckPerms") != null) {
            try {
                Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
                luckPerms = provider.getMethod("get").invoke(null);
                plugin.getLogger().info("LuckPerms conectat.");
            } catch (Throwable ex) {
                plugin.getLogger().warning("LuckPerms prezent, dar API-ul nu a putut fi incarcat.");
            }
        }
        if (plugin.settings().hooksVault() && Bukkit.getPluginManager().getPlugin("Vault") != null) {
            try {
                Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
                @SuppressWarnings({"unchecked", "rawtypes"})
                RegisteredServiceProvider<?> registration = Bukkit.getServicesManager().getRegistration((Class) economyClass);
                if (registration != null) {
                    economy = registration.getProvider();
                    plugin.getLogger().info("Vault Economy conectat.");
                }
            } catch (Throwable ex) {
                plugin.getLogger().warning("Vault prezent, dar Economy nu a putut fi incarcat.");
            }
        }
        worldGuard = plugin.settings().hooksWorldGuard() && Bukkit.getPluginManager().getPlugin("WorldGuard") != null;
        if (worldGuard) {
            plugin.getLogger().info("WorldGuard detectat.");
        }
        if (Bukkit.getPluginManager().getPlugin("ItemsAdder") != null) {
            plugin.getLogger().info("ItemsAdder detectat. Itemele custom se pastreaza prin serializarea completa ItemStack.");
        }
        if (plugin.settings().hooksTab() && (Bukkit.getPluginManager().getPlugin("TAB") != null || Bukkit.getPluginManager().getPlugin("tab") != null)) {
            plugin.getLogger().info("TAB detectat. Configureaza nametag-ul cu %duels_rank_display%. DUELS nu suprascrie scoreboard-ul TAB.");
        }
    }

    public String displayName(Player player) {
        if (luckPerms == null) {
            return player.getName();
        }
        try {
            Object userManager = luckPerms.getClass().getMethod("getUserManager").invoke(luckPerms);
            Object user = userManager.getClass().getMethod("getUser", java.util.UUID.class).invoke(userManager, player.getUniqueId());
            if (user == null) {
                return player.getName();
            }
            Object cachedData = user.getClass().getMethod("getCachedData").invoke(user);
            Object meta = cachedData.getClass().getMethod("getMetaData").invoke(cachedData);
            String prefix = (String) meta.getClass().getMethod("getPrefix").invoke(meta);
            if (prefix == null || prefix.isBlank()) {
                return player.getName();
            }
            return prefix.replace("&", "") + player.getName();
        } catch (Throwable ignored) {
            return player.getName();
        }
    }

    public void reward(Player player) {
        double amount = plugin.settings().vaultWinReward();
        if (amount <= 0 || economy == null || player == null) {
            return;
        }
        try {
            Method deposit = economy.getClass().getMethod("depositPlayer", Player.class, double.class);
            deposit.invoke(economy, player, amount);
        } catch (Throwable ignored) {
        }
    }

    public boolean worldGuardAllows(Arena arena) {
        if (!worldGuard || arena.worldGuardRegions().isEmpty()) {
            return true;
        }
        try {
            Class<?> wg = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object instance = wg.getMethod("getInstance").invoke(null);
            Object platform = instance.getClass().getMethod("getPlatform").invoke(instance);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            if (arena.world() == null) {
                return false;
            }
            Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = bukkitAdapter.getMethod("adapt", org.bukkit.World.class).invoke(null, arena.world());
            Object regions = container.getClass().getMethod("get", Class.forName("com.sk89q.worldedit.world.World")).invoke(container, weWorld);
            if (regions == null) {
                return false;
            }
            for (String region : arena.worldGuardRegions()) {
                Object found = regions.getClass().getMethod("getRegion", String.class).invoke(regions, region);
                if (found != null) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ex) {
            plugin.getLogger().warning("Verificare WorldGuard esuata, arena este permisa: " + ex.getMessage());
            return true;
        }
    }

    public boolean placeholderApi() {
        return placeholderApi;
    }
}
