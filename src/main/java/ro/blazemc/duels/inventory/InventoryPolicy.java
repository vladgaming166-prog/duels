package ro.blazemc.duels.inventory;

/**
 * Pure restore/consume rules for own-inventory vs kit duels.
 * Keep Inventory ON always restores the persisted snapshot exactly once.
 * Keep Inventory OFF never restores the snapshot (vanilla death/drops apply).
 */
public final class InventoryPolicy {
    private InventoryPolicy() {
    }

    public static boolean shouldRestore(boolean ownInventoryMode, boolean keepInventory, boolean consumed) {
        if (consumed) {
            return false;
        }
        if (!ownInventoryMode) {
            return true;
        }
        return keepInventory;
    }

    public static boolean allowDeathDrops(boolean ownInventoryMode, boolean keepInventory) {
        return ownInventoryMode && !keepInventory;
    }
}
