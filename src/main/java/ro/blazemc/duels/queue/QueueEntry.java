package ro.blazemc.duels.queue;

import java.util.UUID;

public final class QueueEntry {
    private final UUID playerId;
    private final String playerName;
    private final String kitId;
    private final boolean ranked;
    private final int elo;
    private final long joinedAt = System.currentTimeMillis();

    public QueueEntry(UUID playerId, String playerName, String kitId, boolean ranked, int elo) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.kitId = kitId;
        this.ranked = ranked;
        this.elo = elo;
    }

    public UUID playerId() {
        return playerId;
    }

    public String playerName() {
        return playerName;
    }

    public String kitId() {
        return kitId;
    }

    public boolean ranked() {
        return ranked;
    }

    public int elo() {
        return elo;
    }

    public long joinedAt() {
        return joinedAt;
    }

    public int waitSeconds() {
        return (int) ((System.currentTimeMillis() - joinedAt) / 1000L);
    }

    public int currentRange(int start, int expandPerSecond, int max) {
        return Math.min(max, start + waitSeconds() * expandPerSecond);
    }
}
