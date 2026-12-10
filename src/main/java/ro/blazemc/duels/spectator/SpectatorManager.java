package ro.blazemc.duels.spectator;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.session.PlayerState;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpectatorManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, SpectatorSession> sessions = new ConcurrentHashMap<>();

    public SpectatorManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean spectate(Player spectator, Player target) {
        if (spectator.getUniqueId().equals(target.getUniqueId())) {
            plugin.messages().send(spectator, "spectate-self");
            return false;
        }
        if (sessions.containsKey(spectator.getUniqueId())) {
            plugin.messages().send(spectator, "spectate-already");
            return false;
        }
        Match match = plugin.matches().byPlayer(target.getUniqueId());
        if (match == null || !match.active()) {
            plugin.messages().send(spectator, "spectate-not-in-match");
            return false;
        }
        if (plugin.sessions().isBusy(spectator.getUniqueId())) {
            plugin.messages().send(spectator, "queue-in-match");
            return false;
        }
        if (!plugin.backups().backupOnly(spectator, match.id())) {
            plugin.messages().send(spectator, "backup-failed");
            return false;
        }
        plugin.sessions().set(spectator.getUniqueId(), PlayerState.SPECTATING);
        sessions.put(spectator.getUniqueId(), new SpectatorSession(spectator.getUniqueId(), match.id(), target.getUniqueId()));
        spectator.getInventory().clear();
        spectator.setGameMode(plugin.settings().spectatorGameMode());
        spectator.setAllowFlight(true);
        spectator.setFlying(true);
        org.bukkit.Location spec = match.spectatorSpawn();
        if (spec != null) {
            spectator.teleportAsync(spec);
        }
        plugin.messages().send(spectator, "spectate-start", Messages.p("player", target.getName()));
        return true;
    }

    public boolean leave(Player spectator) {
        SpectatorSession session = sessions.remove(spectator.getUniqueId());
        if (session == null) {
            return false;
        }
        plugin.backups().restore(spectator, false);
        spectator.setGameMode(GameMode.SURVIVAL);
        spectator.setFlying(false);
        spectator.setAllowFlight(false);
        if (plugin.settings().lobby() != null) {
            spectator.teleportAsync(plugin.settings().lobby());
        }
        plugin.sessions().clear(spectator.getUniqueId());
        plugin.messages().send(spectator, "spectate-stop");
        return true;
    }

    public void stopAll(Match match) {
        for (SpectatorSession session : new ArrayList<>(sessions.values())) {
            if (!session.matchId().equals(match.id())) {
                continue;
            }
            Player player = plugin.getServer().getPlayer(session.playerId());
            if (player != null) {
                leave(player);
            } else {
                sessions.remove(session.playerId());
            }
        }
    }

    public boolean isSpectator(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public SpectatorSession session(UUID uuid) {
        return sessions.get(uuid);
    }

    public void shutdown() {
        for (UUID uuid : new ArrayList<>(sessions.keySet())) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null) {
                leave(player);
            }
        }
        sessions.clear();
    }
}
