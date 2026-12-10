package ro.blazemc.duels.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.inventory.InventoryPolicy;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.util.LocationUtil;
import ro.blazemc.duels.util.Tasks;

public final class MatchListener implements Listener {
    private final DuelsPlugin plugin;
    private final NamespacedKey dropKey;

    public MatchListener(DuelsPlugin plugin) {
        this.plugin = plugin;
        this.dropKey = new NamespacedKey(plugin, "match-drop");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match == null) {
            return;
        }
        boolean allowDrops = InventoryPolicy.allowDeathDrops(match.ownInventory(), match.keepInventory(player.getUniqueId()));
        if (allowDrops) {
            event.setKeepInventory(false);
            event.setKeepLevel(false);
            for (ItemStack drop : event.getDrops()) {
                if (drop == null || drop.isEmpty()) {
                    continue;
                }
                drop.editMeta(meta -> meta.getPersistentDataContainer().set(dropKey, PersistentDataType.STRING, match.id().toString()));
            }
        } else {
            event.setKeepInventory(true);
            event.setKeepLevel(true);
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
        event.deathMessage(null);
        plugin.matches().handleDeath(player);
        if (plugin.settings().autoRespawn()) {
            Tasks.later(() -> {
                if (player.isDead() && player.isOnline()) {
                    player.spigot().respawn();
                }
            }, 1L);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Match match = plugin.matches().byPlayer(event.getPlayer().getUniqueId());
        if (match == null) {
            if (plugin.settings().lobby() != null) {
                // recovery path may teleport later
            }
            return;
        }
        if (match.spawnFor(event.getPlayer().getUniqueId()) != null) {
            event.setRespawnLocation(match.spawnFor(event.getPlayer().getUniqueId()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Match match = plugin.matches().byPlayer(event.getPlayer().getUniqueId());
        if (match == null) {
            return;
        }
        if (match.countdown() && plugin.settings().freezeMovement()) {
            if (!LocationUtil.sameBlock(event.getFrom(), event.getTo())) {
                event.setTo(event.getFrom());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match == null) {
            if (plugin.spectators().isSpectator(player.getUniqueId())) {
                event.setCancelled(true);
            }
            return;
        }
        if (match.countdown() && plugin.settings().freezeAttacks()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Player damager = damager(event);
        if (damager == null) {
            return;
        }
        if (plugin.spectators().isSpectator(damager.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.matches().byPlayer(damager.getUniqueId());
        if (match == null) {
            return;
        }
        if (match.countdown() && plugin.settings().freezeAttacks()) {
            event.setCancelled(true);
            return;
        }
        if (event.getEntity() instanceof Player victim) {
            if (!match.isParticipant(victim.getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match != null && match.countdown() && plugin.settings().freezeAttacks()) {
            event.setCancelled(true);
        }
        if (plugin.spectators().isSpectator(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (plugin.spectators().isSpectator(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.matches().byPlayer(event.getPlayer().getUniqueId());
        if (match != null && plugin.settings().preventItemDrop()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (plugin.spectators().isSpectator(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match == null) {
            return;
        }
        if (match.ownInventory() && !match.keepInventory(player.getUniqueId())) {
            ItemStack stack = event.getItem().getItemStack();
            String tag = stack.getPersistentDataContainer().get(dropKey, PersistentDataType.STRING);
            if (tag != null && tag.equals(match.id().toString())) {
                return;
            }
        }
        if (plugin.settings().preventItemPickup()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match != null && plugin.settings().preventHunger()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (plugin.spectators().isSpectator(event.getPlayer().getUniqueId())
                && event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) {
            Match match = plugin.matches().byPlayer(plugin.spectators().session(event.getPlayer().getUniqueId()) == null
                    ? event.getPlayer().getUniqueId()
                    : plugin.spectators().session(event.getPlayer().getUniqueId()).targetId());
            if (match != null && event.getTo() != null && match.playArena() != null && !match.playArena().inside(event.getTo())) {
                event.setCancelled(true);
            }
        }
    }

    private Player damager(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }
}
