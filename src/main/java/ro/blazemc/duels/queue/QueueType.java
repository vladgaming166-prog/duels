package ro.blazemc.duels.queue;

public enum QueueType {
    KIT_RANKED,
    KIT_UNRANKED,
    RANDOM_KIT,
    OWN_INVENTORY;

    public boolean ranked() {
        return this == KIT_RANKED;
    }

    public boolean ownInventory() {
        return this == OWN_INVENTORY;
    }

    public boolean randomAnnouncement() {
        return this == RANDOM_KIT || this == OWN_INVENTORY;
    }

    public String bucketKey(String kitId) {
        return switch (this) {
            case RANDOM_KIT -> "__random__";
            case OWN_INVENTORY -> "__own__";
            case KIT_RANKED, KIT_UNRANKED -> kitId == null ? "__unknown__" : kitId;
        };
    }

    public String display() {
        return switch (this) {
            case KIT_RANKED -> "Ranked";
            case KIT_UNRANKED -> "Unranked";
            case RANDOM_KIT -> "Random Kit";
            case OWN_INVENTORY -> "Inventar propriu";
        };
    }
}
