package ro.blazemc.duels.preference;

import java.util.UUID;

public final class PlayerPreferences {
    private final UUID uuid;
    private boolean keepInventory;
    private boolean announceQueue;

    public PlayerPreferences(UUID uuid, boolean keepInventory, boolean announceQueue) {
        this.uuid = uuid;
        this.keepInventory = keepInventory;
        this.announceQueue = announceQueue;
    }

    public UUID uuid() {
        return uuid;
    }

    public boolean keepInventory() {
        return keepInventory;
    }

    public void keepInventory(boolean keepInventory) {
        this.keepInventory = keepInventory;
    }

    public boolean announceQueue() {
        return announceQueue;
    }

    public void announceQueue(boolean announceQueue) {
        this.announceQueue = announceQueue;
    }
}
