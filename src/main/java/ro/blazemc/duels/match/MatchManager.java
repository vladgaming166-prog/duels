package ro.blazemc.duels.match;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.elo.EloService;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.session.PlayerState;
import ro.blazemc.duels.statistics.MatchRecord;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.Sounds;
import ro.blazemc.duels.util.Tasks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MatchManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, Match> matches = new ConcurrentHashMap<>();
    private final Map<UUID, Match> byPlayer = new ConcurrentHashMap<>();

    public MatchManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void startTicker() {
        Tasks.timer(this::tick, 20L, 20L);
    }

    public boolean startMatch(Player one, Player two, Kit kit, boolean ranked) {
        if (one == null || two == null || kit == null || !one.isOnline() || !two.isOnline() || one.getUniqueId().equals(two.getUniqueId())) {
            return false;
        }
        if (plugin.sessions().isBusy(one.getUniqueId()) || plugin.sessions().isBusy(two.getUniqueId())) {
            return false;
        }
        UUID matchId = UUID.randomUUID();
        Arena arena = plugin.arenas().claim(kit, matchId);
        if (arena == null || arena.spawn1() == null || arena.spawn2() == null) {
            plugin.messages().send(one, "match-no-arena");
            plugin.messages().send(two, "match-no-arena");
            return false;
        }
        Match match = new Match(matchId, kit, arena, one, two, ranked);
        matches.put(matchId, match);
        byPlayer.put(one.getUniqueId(), match);
        byPlayer.put(two.getUniqueId(), match);
        plugin.sessions().set(one.getUniqueId(), PlayerState.IN_MATCH);
        plugin.sessions().set(two.getUniqueId(), PlayerState.IN_MATCH);
        match.state(MatchState.PREPARING);

        boolean backupOne = plugin.backups().backupAndApplyKit(one, kit, matchId);
        boolean backupTwo = plugin.backups().backupAndApplyKit(two, kit, matchId);
        if (!backupOne || !backupTwo) {
            abort(match, "backup-failed");
            return false;
        }

        one.teleportAsync(arena.spawn1()).thenAccept(ok -> Tasks.sync(() -> afterTeleport(match)));
        two.teleportAsync(arena.spawn2()).thenAccept(ok -> Tasks.sync(() -> afterTeleport(match)));
        Tasks.later(() -> {
            if (match.state() == MatchState.PREPARING || match.state() == MatchState.WAITING) {
                abort(match, "teleport-timeout");
            }
        }, 20L * 12);

        plugin.messages().send(one, "match-found", Messages.p("opponent", two.getName()));
        plugin.messages().send(two, "match-found", Messages.p("opponent", one.getName()));
        Sounds.play(one, plugin.settings().sound("match-found"));
        Sounds.play(two, plugin.settings().sound("match-found"));
        return true;
    }

    private void afterTeleport(Match match) {
        if (match.state() != MatchState.PREPARING && match.state() != MatchState.WAITING) {
            return;
        }
        if (!match.markTeleported()) {
            return;
        }
        Player one = match.playerOne();
        Player two = match.playerTwo();
        if (one == null || two == null) {
            return;
        }
        if (!one.isOnline() || !two.isOnline()) {
            return;
        }
        freeze(one, match.arena().spawn1());
        freeze(two, match.arena().spawn2());
        match.freezeLocations(match.arena().spawn1().clone(), match.arena().spawn2().clone());
        match.kit().apply(one);
        match.kit().apply(two);
        if (plugin.settings().showBossBar()) {
            BossBar bar = BossBar.bossBar(match.bossName(), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
            match.bossBar(bar);
            one.showBossBar(bar);
            two.showBossBar(bar);
        }
        match.state(MatchState.COUNTDOWN);
        match.countdownLeft(Math.max(1, match.kit().countdown() > 0 ? match.kit().countdown() : plugin.settings().countdownSeconds()));
    }

    private void tick() {
        for (Match match : new ArrayList<>(matches.values())) {
            try {
                tickMatch(match);
            } catch (Exception ex) {
                plugin.getLogger().severe("Eroare tick meci " + match.id() + ": " + ex.getMessage());
            }
        }
    }

    private void tickMatch(Match match) {
        if (match.state() == MatchState.CLOSED) {
            matches.remove(match.id());
            return;
        }
        Player one = match.playerOne();
        Player two = match.playerTwo();
        if (match.countdown()) {
            if (one == null || two == null) {
                return;
            }
            int left = match.countdownLeft();
            plugin.messages().title(one, "match-countdown-title", "match-countdown-subtitle", Messages.p("count", String.valueOf(left)), Messages.p("player", one.getName()));
            plugin.messages().title(two, "match-countdown-title", "match-countdown-subtitle", Messages.p("count", String.valueOf(left)), Messages.p("player", two.getName()));
            Sounds.play(one, plugin.settings().sound("countdown"));
            Sounds.play(two, plugin.settings().sound("countdown"));
            if (left <= 1) {
                beginFight(match);
            } else {
                match.countdownLeft(left - 1);
            }
            return;
        }
        if (!match.inProgress()) {
            return;
        }
        if (one == null || two == null) {
            return;
        }
        if (match.remainingSeconds() <= 0 && plugin.settings().drawOnTimeout()) {
            endDraw(match);
            return;
        }
        sendActionBar(match, one, two);
        sendActionBar(match, two, one);
        if (match.bossBar() != null) {
            match.bossBar().name(match.bossName());
            match.bossBar().progress(match.bossProgress(plugin.settings().matchDurationSeconds()));
        }
        enforceBounds(match, one);
        enforceBounds(match, two);
    }

    private void beginFight(Match match) {
        if (!match.tryState(MatchState.COUNTDOWN, MatchState.IN_PROGRESS)) {
            return;
        }
        match.markStarted(plugin.settings().matchDurationSeconds());
        Player one = match.playerOne();
        Player two = match.playerTwo();
        if (one != null) {
            unfreeze(one);
            plugin.messages().title(one, "match-start-title", "match-start-subtitle", Messages.p("player", one.getName()));
            Sounds.play(one, plugin.settings().sound("match-start"));
        }
        if (two != null) {
            unfreeze(two);
            plugin.messages().title(two, "match-start-title", "match-start-subtitle", Messages.p("player", two.getName()));
            Sounds.play(two, plugin.settings().sound("match-start"));
        }
    }

    public void handleDeath(Player dead) {
        Match match = byPlayer.get(dead.getUniqueId());
        if (match == null || !match.active()) {
            return;
        }
        Player winner = match.opponent(dead.getUniqueId());
        if (winner == null) {
            endDraw(match);
            return;
        }
        endMatch(match, winner, dead, false);
    }

    public void handleDisconnect(Player player) {
        Match match = byPlayer.get(player.getUniqueId());
        if (match == null || !match.active()) {
            return;
        }
        if (!plugin.settings().forfeitOnDisconnect()) {
            return;
        }
        Player winner = match.opponent(player.getUniqueId());
        if (winner == null) {
            abort(match, "disconnect");
            return;
        }
        plugin.messages().send(winner, "match-forfeit",
                Messages.p("player", player.getName()),
                Messages.p("winner", winner.getName()));
        endMatch(match, winner, player, false);
    }

    public void leave(Player player) {
        Match match = byPlayer.get(player.getUniqueId());
        if (match == null) {
            return;
        }
        Player opponent = match.opponent(player.getUniqueId());
        if (opponent != null && match.active()) {
            endMatch(match, opponent, player, false);
        } else {
            abort(match, "leave");
        }
        plugin.messages().send(player, "match-leave");
    }

    public void endByAdmin(Player target) {
        Match match = byPlayer.get(target.getUniqueId());
        if (match == null) {
            return;
        }
        abort(match, "admin");
    }

    public void endDraw(Match match) {
        if (!match.active()) {
            return;
        }
        Player one = match.playerOne();
        Player two = match.playerTwo();
        match.finish(null, null, true);
        if (one != null) {
            plugin.messages().title(one, "match-draw-title", "match-draw-subtitle");
            Sounds.play(one, plugin.settings().sound("draw"));
        }
        if (two != null) {
            plugin.messages().title(two, "match-draw-title", "match-draw-subtitle");
            Sounds.play(two, plugin.settings().sound("draw"));
        }
        close(match, true);
    }

    public void endMatch(Match match, Player winner, Player loser, boolean draw) {
        if (!match.active()) {
            return;
        }
        match.finish(winner == null ? null : winner.getUniqueId(), loser == null ? null : loser.getUniqueId(), draw);
        match.state(MatchState.FINISHED);
        if (winner != null && !draw) {
            plugin.messages().title(winner, "match-victory-title", "match-victory-subtitle", Messages.p("opponent", loser == null ? "?" : loser.getName()));
            Sounds.play(winner, plugin.settings().sound("victory"));
        }
        if (loser != null && loser.isOnline() && !draw) {
            plugin.messages().title(loser, "match-defeat-title", "match-defeat-subtitle", Messages.p("opponent", winner == null ? "?" : winner.getName()));
            Sounds.play(loser, plugin.settings().sound("defeat"));
        }
        applyStats(match, winner, loser, draw);
        Tasks.later(() -> close(match, false), plugin.settings().endDelayTicks());
    }

    private void applyStats(Match match, Player winner, Player loser, boolean draw) {
        if (winner == null || loser == null) {
            if (draw) {
                PlayerStats one = plugin.stats().cachedOrDefault(match.playerOneId(), match.playerOneName());
                PlayerStats two = plugin.stats().cachedOrDefault(match.playerTwoId(), match.playerTwoName());
                one.recordDraw(match.kit().id());
                two.recordDraw(match.kit().id());
            }
            return;
        }
        PlayerStats winStats = plugin.stats().cachedOrDefault(winner.getUniqueId(), winner.getName());
        PlayerStats loseStats = plugin.stats().cachedOrDefault(loser.getUniqueId(), loser.getName());
        EloService.Result elo = plugin.elo().apply(winStats, loseStats, match.ranked());
        if (draw) {
            winStats.recordDraw(match.kit().id());
            loseStats.recordDraw(match.kit().id());
        } else {
            winStats.recordWin(match.kit().id(), elo.winnerAfter());
            loseStats.recordLoss(match.kit().id(), elo.loserAfter());
            plugin.hooks().reward(winner);
        }
        plugin.stats().saveMysqlCompatible(winStats);
        plugin.stats().saveMysqlCompatible(loseStats);
        plugin.stats().saveHistory(new MatchRecord(
                match.id(),
                winner.getUniqueId(),
                loser.getUniqueId(),
                winner.getName(),
                loser.getName(),
                match.kit().id(),
                match.arena().id(),
                match.ranked(),
                elo.winnerBefore(),
                elo.winnerAfter(),
                elo.loserBefore(),
                elo.loserAfter(),
                System.currentTimeMillis() - match.createdAt(),
                System.currentTimeMillis()
        ));
    }

    private void close(Match match, boolean drawStatsApplied) {
        if (match.state() == MatchState.CLOSED) {
            return;
        }
        match.state(MatchState.RESTORING);
        plugin.spectators().stopAll(match);
        hideBoss(match);
        Player one = match.playerOne();
        Player two = match.playerTwo();
        restoreAndLobby(match, one);
        restoreAndLobby(match, two);
        plugin.arenas().release(match.arena(), match.id());
        byPlayer.remove(match.playerOneId());
        byPlayer.remove(match.playerTwoId());
        plugin.sessions().clear(match.playerOneId());
        plugin.sessions().clear(match.playerTwoId());
        match.state(MatchState.CLOSED);
        matches.remove(match.id());
        if (drawStatsApplied) {
            PlayerStats statsOne = plugin.stats().cachedOrDefault(match.playerOneId(), match.playerOneName());
            PlayerStats statsTwo = plugin.stats().cachedOrDefault(match.playerTwoId(), match.playerTwoName());
            statsOne.recordDraw(match.kit().id());
            statsTwo.recordDraw(match.kit().id());
            plugin.stats().saveMysqlCompatible(statsOne);
            plugin.stats().saveMysqlCompatible(statsTwo);
        }
    }

    private void restoreAndLobby(Match match, Player player) {
        if (player == null) {
            return;
        }
        if (player.isDead() && plugin.settings().autoRespawn()) {
            player.spigot().respawn();
        }
        unfreeze(player);
        Location original = null;
        var snapshot = plugin.backups().snapshot(player.getUniqueId());
        if (snapshot != null) {
            original = snapshot.location();
        }
        plugin.backups().restore(player, false);
        Location lobby = plugin.settings().useOriginalLocation() && original != null
                ? original
                : plugin.settings().lobby();
        if (lobby == null) {
            lobby = player.getWorld().getSpawnLocation();
        }
        Location destination = lobby;
        Tasks.later(() -> {
            if (player.isOnline()) {
                player.teleportAsync(destination);
                player.setGameMode(GameMode.SURVIVAL);
            }
        }, 2L);
    }

    public void abort(Match match, String reason) {
        if (match.state() == MatchState.CLOSED) {
            return;
        }
        match.state(MatchState.FINISHED);
        close(match, false);
    }

    public void shutdown() {
        for (Match match : new ArrayList<>(matches.values())) {
            abort(match, "shutdown");
        }
        matches.clear();
        byPlayer.clear();
    }

    public Match byPlayer(UUID uuid) {
        return byPlayer.get(uuid);
    }

    public Collection<Match> active() {
        List<Match> list = new ArrayList<>();
        for (Match match : matches.values()) {
            if (match.active() || match.inProgress() || match.countdown()) {
                list.add(match);
            }
        }
        return list;
    }

    private void freeze(Player player, Location location) {
        player.setWalkSpeed(0f);
        player.setFlySpeed(0f);
        player.setVelocity(new Vector(0, 0, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 30, 7, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20 * 30, 128, false, false, false));
        if (location != null) {
            player.teleport(location);
        }
    }

    private void unfreeze(Player player) {
        player.setWalkSpeed(0.2f);
        player.setFlySpeed(0.1f);
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        player.removePotionEffect(PotionEffectType.JUMP_BOOST);
    }

    private void hideBoss(Match match) {
        if (match.bossBar() == null) {
            return;
        }
        Player one = match.playerOne();
        Player two = match.playerTwo();
        if (one != null) {
            one.hideBossBar(match.bossBar());
        }
        if (two != null) {
            two.hideBossBar(match.bossBar());
        }
    }

    private void sendActionBar(Match match, Player player, Player opponent) {
        if (player == null) {
            return;
        }
        String healthSelf = String.format("%.1f", player.getHealth());
        String healthOpp = opponent == null ? "-" : String.format("%.1f", opponent.getHealth());
        plugin.messages().actionBar(player, "match-actionbar",
                Messages.p("player", player.getName()),
                Messages.p("opponent", opponent == null ? "?" : opponent.getName()),
                Messages.p("health_self", healthSelf),
                Messages.p("health_opp", healthOpp),
                Messages.p("time", match.remainingSeconds() + "s"));
    }

    private void enforceBounds(Match match, Player player) {
        if (player == null) {
            return;
        }
        if (!match.arena().inside(player.getLocation())) {
            Location spawn = match.spawnFor(player.getUniqueId());
            match.arena().pushBack(player, spawn);
        }
    }

    public Collection<Match> all() {
        return matches.values();
    }
}
