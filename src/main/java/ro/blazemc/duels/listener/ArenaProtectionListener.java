package ro.blazemc.duels.listener;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.region.DuelRegion;

public final class ArenaProtectionListener implements Listener {
    private final DuelsPlugin plugin;

    public ArenaProtectionListener(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (protectBlocks(event.getPlayer(), event.getBlock()) && !kitAllowsBlocks(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (protectBlocks(event.getPlayer(), event.getBlock()) && !kitAllowsBlocks(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (protectBlocks(event.getPlayer(), event.getBlock()) && plugin.settings().preventBuckets()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (protectBlocks(event.getPlayer(), event.getBlock()) && plugin.settings().preventBuckets()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (plugin.spectators().isSpectator(event.getPlayer().getUniqueId()) && event.getClickedBlock() != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        if (!plugin.settings().preventIceMelting()) {
            return;
        }
        Material type = event.getBlock().getType();
        if (isIce(type) && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (!plugin.settings().preventIceMelting()) {
            return;
        }
        if (isIce(event.getBlock().getType()) && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFromTo(BlockFromToEvent event) {
        if (plugin.settings().preventFluidSpread() && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (plugin.settings().preventFireSpread() && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        if (plugin.settings().preventFireSpread() && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (plugin.settings().preventFireSpread() && protectedLocation(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        if (!plugin.settings().preventExplosions()) {
            return;
        }
        event.blockList().removeIf(this::protectedLocation);
        if (event.getEntity().getWorld().getName().startsWith("duel_")) {
            event.blockList().clear();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (plugin.settings().preventExplosions() && protectedLocation(event.getBlock())) {
            event.blockList().clear();
        }
    }

    private boolean protectBlocks(Player player, Block block) {
        if (!plugin.settings().protectBlocks()) {
            return false;
        }
        if (plugin.spectators().isSpectator(player.getUniqueId())) {
            return true;
        }
        return plugin.matches().byPlayer(player.getUniqueId()) != null || protectedLocation(block);
    }

    private boolean kitAllowsBlocks(Player player) {
        Match match = plugin.matches().byPlayer(player.getUniqueId());
        if (match == null || match.kit() == null) {
            return false;
        }
        return match.kit().allowBlockBreak();
    }

    private boolean protectedLocation(Block block) {
        if (block == null) {
            return false;
        }
        if (block.getWorld().getName().startsWith("duel_")) {
            return true;
        }
        DuelRegion region = plugin.regions().at(block.getLocation());
        if (region != null) {
            return true;
        }
        return plugin.matches().all().stream().anyMatch(match -> {
            var arena = match.playArena();
            return arena != null && arena.inside(block.getLocation());
        });
    }

    private boolean isIce(Material material) {
        return material == Material.ICE
                || material == Material.PACKED_ICE
                || material == Material.BLUE_ICE
                || material == Material.FROSTED_ICE
                || material == Material.SNOW
                || material == Material.SNOW_BLOCK;
    }
}
