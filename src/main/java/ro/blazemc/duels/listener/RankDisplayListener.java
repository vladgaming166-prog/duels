package ro.blazemc.duels.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.util.Tasks;

public final class RankDisplayListener implements Listener {
    private final DuelsPlugin plugin;

    public RankDisplayListener(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Tasks.later(() -> plugin.ranksDisplay().refresh(event.getPlayer()), 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.ranksDisplay().remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        Tasks.later(() -> plugin.ranksDisplay().refresh(event.getPlayer()), 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Tasks.later(() -> plugin.ranksDisplay().refresh(event.getPlayer()), 5L);
    }
}
