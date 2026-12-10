package ro.blazemc.duels.listener;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.region.DuelRegion;

public final class RegionPvpListener implements Listener {
    private final DuelsPlugin plugin;

    public RegionPvpListener(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player damager = damager(event);
        if (damager == null) {
            return;
        }
        if (plugin.matches().byPlayer(victim.getUniqueId()) != null || plugin.matches().byPlayer(damager.getUniqueId()) != null) {
            return;
        }
        DuelRegion region = plugin.regions().at(victim.getLocation());
        if (region == null) {
            return;
        }
        if (!region.pvpEnabled()) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamager() instanceof Projectile && !region.allowProjectiles()) {
            event.setCancelled(true);
        }
    }

    private Player damager(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }
}
