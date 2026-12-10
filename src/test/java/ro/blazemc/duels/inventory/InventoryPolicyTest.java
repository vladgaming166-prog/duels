package ro.blazemc.duels.inventory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryPolicyTest {
    @Test
    void kitModeAlwaysRestoresUnlessConsumed() {
        assertTrue(InventoryPolicy.shouldRestore(false, false, false));
        assertTrue(InventoryPolicy.shouldRestore(false, true, false));
        assertFalse(InventoryPolicy.shouldRestore(false, true, true));
    }

    @Test
    void ownInventoryKeepOnRestoresOnce() {
        assertTrue(InventoryPolicy.shouldRestore(true, true, false));
        assertFalse(InventoryPolicy.shouldRestore(true, true, true));
    }

    @Test
    void ownInventoryKeepOffNeverRestores() {
        assertFalse(InventoryPolicy.shouldRestore(true, false, false));
        assertFalse(InventoryPolicy.shouldRestore(true, false, true));
    }

    @Test
    void deathDropsOnlyWhenOwnInventoryAndKeepOff() {
        assertFalse(InventoryPolicy.allowDeathDrops(false, false));
        assertFalse(InventoryPolicy.allowDeathDrops(false, true));
        assertFalse(InventoryPolicy.allowDeathDrops(true, true));
        assertTrue(InventoryPolicy.allowDeathDrops(true, false));
    }
}
