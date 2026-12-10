package ro.blazemc.duels.session;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionManager {
    private final Map<UUID, PlayerState> states = new ConcurrentHashMap<>();

    public PlayerState state(UUID uuid) {
        return states.getOrDefault(uuid, PlayerState.IDLE);
    }

    public boolean isBusy(UUID uuid) {
        PlayerState state = state(uuid);
        return state != PlayerState.IDLE && state != PlayerState.CHALLENGING;
    }

    public boolean inMatch(UUID uuid) {
        return state(uuid) == PlayerState.IN_MATCH;
    }

    public boolean queued(UUID uuid) {
        return state(uuid) == PlayerState.QUEUED;
    }

    public boolean spectating(UUID uuid) {
        return state(uuid) == PlayerState.SPECTATING;
    }

    public boolean tryEnter(UUID uuid, PlayerState target) {
        PlayerState current = state(uuid);
        if (target == PlayerState.IDLE) {
            states.put(uuid, PlayerState.IDLE);
            return true;
        }
        if (current == PlayerState.IDLE || current == PlayerState.CHALLENGING) {
            states.put(uuid, target);
            return true;
        }
        if (current == target) {
            return true;
        }
        return false;
    }

    public void set(UUID uuid, PlayerState state) {
        if (state == PlayerState.IDLE) {
            states.remove(uuid);
        } else {
            states.put(uuid, state);
        }
    }

    public void clear(UUID uuid) {
        states.remove(uuid);
    }
}
