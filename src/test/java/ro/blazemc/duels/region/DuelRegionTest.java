package ro.blazemc.duels.region;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuelRegionTest {
    @Test
    void aabbContainsInclusiveBounds() {
        DuelRegion region = new DuelRegion();
        region.id("arena1");
        region.worldName("world");
        region.pos1(new Vector(-10, 60, -10));
        region.pos2(new Vector(10, 80, 10));
        assertTrue(region.contains("world", 0, 70, 0));
        assertTrue(region.contains("world", -10, 60, -10));
        assertTrue(region.contains("world", 10, 80, 10));
        assertFalse(region.contains("world", 11, 70, 0));
        assertFalse(region.contains("world", 0, 59, 0));
        assertFalse(region.contains("other", 0, 70, 0));
    }

    @Test
    void emptyKitListAllowsAnyKit() {
        DuelRegion region = new DuelRegion();
        assertTrue(region.allowsKit("classic"));
        region.allowedKits().add("nodebuff");
        assertTrue(region.allowsKit("nodebuff"));
        assertFalse(region.allowsKit("classic"));
    }
}
