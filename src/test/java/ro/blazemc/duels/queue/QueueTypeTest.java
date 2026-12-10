package ro.blazemc.duels.queue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueueTypeTest {
    @Test
    void ownInventoryNeverSharesBucketWithKits() {
        assertEquals("__own__", QueueType.OWN_INVENTORY.bucketKey("classic"));
        assertEquals("classic", QueueType.KIT_UNRANKED.bucketKey("classic"));
        assertNotEquals(QueueType.OWN_INVENTORY.bucketKey("classic"), QueueType.KIT_UNRANKED.bucketKey("classic"));
        assertNotEquals(QueueType.OWN_INVENTORY.bucketKey("classic"), QueueType.RANDOM_KIT.bucketKey("classic"));
    }

    @Test
    void randomAndRankedAreSeparate() {
        assertEquals("__random__", QueueType.RANDOM_KIT.bucketKey("classic"));
        assertTrue(QueueType.KIT_RANKED.ranked());
        assertFalse(QueueType.KIT_UNRANKED.ranked());
        assertFalse(QueueType.RANDOM_KIT.ranked());
        assertTrue(QueueType.OWN_INVENTORY.ownInventory());
    }

    @Test
    void announcementsOnlyForPublicQueues() {
        assertTrue(QueueType.RANDOM_KIT.randomAnnouncement());
        assertTrue(QueueType.OWN_INVENTORY.randomAnnouncement());
        assertFalse(QueueType.KIT_RANKED.randomAnnouncement());
        assertFalse(QueueType.KIT_UNRANKED.randomAnnouncement());
    }
}
