package ro.blazemc.duels.inventory;

public enum BackupState {
    CREATED,
    INVENTORY_CLEARED,
    IN_MATCH,
    RESTORING,
    RESTORED;

    public boolean canRestore() {
        return this != RESTORED;
    }

    public boolean active() {
        return this == CREATED || this == INVENTORY_CLEARED || this == IN_MATCH || this == RESTORING;
    }
}
