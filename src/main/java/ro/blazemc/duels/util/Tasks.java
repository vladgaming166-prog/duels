package ro.blazemc.duels.util;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import ro.blazemc.duels.DuelsPlugin;

public final class Tasks {
    private Tasks() {
    }

    public static void sync(Runnable runnable) {
        DuelsPlugin plugin = DuelsPlugin.get();
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
            return;
        }
        Bukkit.getScheduler().runTask(plugin, runnable);
    }

    public static void async(Runnable runnable) {
        Bukkit.getScheduler().runTaskAsynchronously(DuelsPlugin.get(), runnable);
    }

    public static BukkitTask later(Runnable runnable, long ticks) {
        return Bukkit.getScheduler().runTaskLater(DuelsPlugin.get(), runnable, ticks);
    }

    public static BukkitTask laterAsync(Runnable runnable, long ticks) {
        return Bukkit.getScheduler().runTaskLaterAsynchronously(DuelsPlugin.get(), runnable, ticks);
    }

    public static BukkitTask timer(Runnable runnable, long delay, long period) {
        return Bukkit.getScheduler().runTaskTimer(DuelsPlugin.get(), runnable, delay, period);
    }

    public static BukkitTask timerAsync(Runnable runnable, long delay, long period) {
        return Bukkit.getScheduler().runTaskTimerAsynchronously(DuelsPlugin.get(), runnable, delay, period);
    }
}
