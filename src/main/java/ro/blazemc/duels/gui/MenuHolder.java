package ro.blazemc.duels.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MenuHolder implements InventoryHolder {
    private final String menuId;
    private final UUID viewer;
    private final Map<Integer, String> actions = new HashMap<>();
    private String context = "";
    private String extra = "";
    private Inventory inventory;

    public MenuHolder(String menuId, UUID viewer) {
        this.menuId = menuId;
        this.viewer = viewer;
    }

    public String menuId() {
        return menuId;
    }

    public UUID viewer() {
        return viewer;
    }

    public void action(int slot, String action) {
        if (action != null && !action.isBlank()) {
            actions.put(slot, action);
        }
    }

    public String action(int slot) {
        return actions.get(slot);
    }

    public String context() {
        return context;
    }

    public void context(String context) {
        this.context = context == null ? "" : context;
    }

    public String extra() {
        return extra;
    }

    public void extra(String extra) {
        this.extra = extra == null ? "" : extra;
    }

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
