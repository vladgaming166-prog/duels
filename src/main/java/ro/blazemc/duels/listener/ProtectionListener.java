package ro.blazemc.duels.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.match.Match;

import java.util.Locale;

public final class ProtectionListener implements Listener {
    private final DuelsPlugin plugin;

    public ProtectionListener(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (blocked(event.getPlayer()) && plugin.settings().preventBlockBreak()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (blocked(event.getPlayer()) && plugin.settings().preventBlockPlace()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (plugin.spectators().isSpectator(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match == null && !plugin.spectators().isSpectator(player.getUniqueId())) {
            return;
        }
        if (player.hasPermission("duels.bypass.command")) {
            return;
        }
        String raw = event.getMessage().substring(1);
        String root = raw.split(" ")[0].toLowerCase(Locale.ROOT);
        if (root.contains(":")) {
            root = root.substring(root.indexOf(':') + 1);
        }
        if (plugin.settings().allowedCommands().contains(root)) {
            return;
        }
        event.setCancelled(true);
        plugin.messages().send(player, "match-command-blocked");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match != null && match.countdown()) {
            event.setCancelled(true);
        }
        if (plugin.spectators().isSpectator(player.getUniqueId()) && event.getClickedInventory() != null
                && event.getClickedInventory().getHolder() == player.getInventory().getHolder()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match != null && match.countdown()) {
            event.setCancelled(true);
        }
    }

    private boolean blocked(Player player) {
        return plugin.matches().byPlayer(player.getUniqueId()) != null || plugin.spectators().isSpectator(player.getUniqueId());
    }
}
