package ro.blazemc.duels.region;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.util.Text;

public final class WandListener implements Listener {
    public static final String KEY = "region-wand";
    private final DuelsPlugin plugin;
    private final NamespacedKey wandKey;

    public WandListener(DuelsPlugin plugin) {
        this.plugin = plugin;
        this.wandKey = new NamespacedKey(plugin, KEY);
    }

    public ItemStack createWand() {
        Material material = Material.matchMaterial(plugin.settings().wandMaterial());
        if (material == null) {
            material = Material.GOLDEN_AXE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.parse("<gradient:#00FF88:#00AA55><bold>DUELS Wand</bold></gradient>"));
        meta.lore(java.util.List.of(
                Text.parse("<gray>Click stanga: <white>Pozitia 1"),
                Text.parse("<gray>Click dreapta: <white>Pozitia 2")
        ));
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("duels.admin.arena") || !isWand(event.getItem())) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        event.setCancelled(true);
        Selection selection = plugin.regions().selection(player);
        if (action == Action.LEFT_CLICK_BLOCK) {
            selection.pos1(block.getLocation());
            plugin.messages().send(player, "region-pos1", Messages.p("coords", RegionManager.format(block.getLocation())));
        } else {
            selection.pos2(block.getLocation());
            plugin.messages().send(player, "region-pos2", Messages.p("coords", RegionManager.format(block.getLocation())));
        }
        player.sendActionBar(Component.text().append(plugin.messages().component("region-selection",
                Messages.p("pos1", RegionManager.format(selection.pos1())),
                Messages.p("pos2", RegionManager.format(selection.pos2())))).build());
    }
}
