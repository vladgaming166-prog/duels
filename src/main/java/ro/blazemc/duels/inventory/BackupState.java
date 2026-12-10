package ro.blazemc.duels.inventory;

public enum BackupState {
    CREATED,
    INVENTORY_CLEARED,
    IN_MATCH,
    RESTORING,
    RESTORED,
    CONSUMED;

    public boolean canRestore() {
        return this != RESTORED && this != CONSUMED;
    }

    public boolean active() {
        return this == CREATED || this == INVENTORY_CLEARED || this == IN_MATCH || this == RESTORING;
    }
}
