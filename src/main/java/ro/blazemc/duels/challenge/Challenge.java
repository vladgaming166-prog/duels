package ro.blazemc.duels.challenge;

import java.util.UUID;

public final class Challenge {
    private final UUID id = UUID.randomUUID();
    private final UUID sender;
    private final UUID target;
    private final String senderName;
    private final String targetName;
    private final String kitId;
    private final boolean ranked;
    private final long expiresAt;

    public Challenge(UUID sender, String senderName, UUID target, String targetName, String kitId, boolean ranked, long expiresAt) {
        this.sender = sender;
        this.senderName = senderName;
        this.target = target;
        this.targetName = targetName;
        this.kitId = kitId;
        this.ranked = ranked;
        this.expiresAt = expiresAt;
    }

    public UUID id() {
        return id;
    }

    public UUID sender() {
        return sender;
    }

    public UUID target() {
        return target;
    }

    public String senderName() {
        return senderName;
    }

    public String targetName() {
        return targetName;
    }

    public String kitId() {
        return kitId;
    }

    public boolean ranked() {
        return ranked;
    }

    public boolean expired() {
        return System.currentTimeMillis() > expiresAt;
    }
}
