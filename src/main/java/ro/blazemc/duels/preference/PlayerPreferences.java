package ro.blazemc.duels.preference;

import java.util.UUID;

public final class PlayerPreferences {
    private final UUID uuid;
    private boolean keepInventory;
    private boolean announceQueue;
    private boolean announceOwn;

    public PlayerPreferences(UUID uuid, boolean keepInventory, boolean announceQueue) {
        this(uuid, keepInventory, announceQueue, true);
    }

    public PlayerPreferences(UUID uuid, boolean keepInventory, boolean announceQueue, boolean announceOwn) {
        this.uuid = uuid;
        this.keepInventory = keepInventory;
        this.announceQueue = announceQueue;
        this.announceOwn = announceOwn;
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

    public boolean announceOwn() {
        return announceOwn;
    }

    public void announceOwn(boolean announceOwn) {
        this.announceOwn = announceOwn;
    }
}
