package ro.blazemc.duels.spectator;

import java.util.UUID;

public record SpectatorSession(UUID playerId, UUID matchId, UUID targetId) {
}
