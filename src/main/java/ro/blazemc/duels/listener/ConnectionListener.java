package ro.blazemc.duels.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.util.Tasks;

public final class ConnectionListener implements Listener {
    private final DuelsPlugin plugin;

    public ConnectionListener(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.stats().load(event.getPlayer());
        plugin.preferences().load(event.getPlayer().getUniqueId());
        Tasks.later(() -> {
            if (event.getPlayer().isOnline()) {
                plugin.backups().restoreIfNeeded(event.getPlayer());
            }
        }, 10L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        handleLeave(event.getPlayer().getUniqueId(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onKick(PlayerKickEvent event) {
        handleLeave(event.getPlayer().getUniqueId(), event.getPlayer());
    }

    private void handleLeave(java.util.UUID uuid, org.bukkit.entity.Player player) {
        plugin.queues().leaveSilent(uuid);
        plugin.challenges().clear(uuid);
        if (plugin.spectators().isSpectator(uuid)) {
            plugin.spectators().leave(player);
        }
        if (plugin.matches().byPlayer(uuid) != null) {
            plugin.matches().handleDisconnect(player);
        }
        plugin.stats().unload(uuid);
        plugin.preferences().unload(uuid);
        plugin.sessions().clear(uuid);
    }
}
