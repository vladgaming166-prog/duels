package ro.blazemc.duels.match;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.elo.EloService;
import ro.blazemc.duels.instance.DuelInstance;
import ro.blazemc.duels.inventory.InventoryPolicy;
import ro.blazemc.duels.inventory.InventorySnapshot;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.session.PlayerState;
import ro.blazemc.duels.statistics.MatchRecord;
import ro.blazemc.duels.statistics.PlayerStats;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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
        return begin(one, two, kit, ranked, DuelMode.KIT, true, true);
    }

    public boolean startOwnInventory(Player one, Player two) {
        if (one == null || two == null) {
            return false;
        }
        return begin(one, two, null, false, DuelMode.OWN_INVENTORY,
                plugin.preferences().keepInventory(one.getUniqueId()),
                plugin.preferences().keepInventory(two.getUniqueId()));
    }

    public boolean begin(Player one, Player two, Kit kit, boolean ranked, DuelMode mode,
                         boolean keepOne, boolean keepTwo) {
        if (one == null || two == null || !one.isOnline() || !two.isOnline() || one.getUniqueId().equals(two.getUniqueId())) {
            return false;
        }
        if (mode != DuelMode.OWN_INVENTORY && kit == null) {
            return false;
        }
        if (plugin.sessions().isBusy(one.getUniqueId()) || plugin.sessions().isBusy(two.getUniqueId())) {
            return false;
        }
        UUID matchId = UUID.randomUUID();
        Arena selected = plugin.arenas().select(kit);
        if (selected == null) {
            selected = plugin.arenas().template(kit);
        }
        if (selected == null || selected.spawn1() == null || selected.spawn2() == null) {
            plugin.messages().send(one, "match-no-arena");
            plugin.messages().send(two, "match-no-arena");
            return false;
        }
        final Arena arena = selected;
        arena.bindWorlds();
        Match match = new Match(matchId, kit, arena, one, two, ranked, mode, keepOne, keepTwo);
        matches.put(matchId, match);
        byPlayer.put(one.getUniqueId(), match);
        byPlayer.put(two.getUniqueId(), match);
        plugin.sessions().set(one.getUniqueId(), PlayerState.IN_MATCH);
        plugin.sessions().set(two.getUniqueId(), PlayerState.IN_MATCH);
        match.state(MatchState.PREPARING);

        plugin.messages().send(one, "match-found", Messages.p("opponent", two.getName()));
        plugin.messages().send(two, "match-found", Messages.p("opponent", one.getName()));
        Sounds.play(one, plugin.settings().sound("match-found"));
        Sounds.play(two, plugin.settings().sound("match-found"));

        boolean tryInstance = plugin.instances() != null
                && plugin.instances().enabled()
                && plugin.instances().hasImmutableTemplate(arena);
        if (tryInstance) {
            plugin.instances().acquire(matchId, arena).thenAccept(instance -> Tasks.sync(() -> {
                if (instance == null || instance.world() == null) {
                    plugin.getLogger().warning("Instanta indisponibila, se foloseste arena live " + arena.worldName());
                    startOnLiveArena(match, arena);
                    return;
                }
                match.instance(instance);
                prepareInventoriesAndTeleport(match);
            }));
        } else {
            startOnLiveArena(match, arena);
        }
        return true;
    }

    private void startOnLiveArena(Match match, Arena selected) {
        Arena live = selected;
        if (live != null && !live.occupied()) {
            live.claim(match.id());
        } else {
            Arena claimed = plugin.arenas().claim(match.kit(), match.id(), true);
            if (claimed != null) {
                live = claimed;
            }
        }
        if (live == null) {
            abort(match, "no-live-arena");
            return;
        }
        live.bindWorlds();
        match.occupiedArena(live);
        if (live.spawn1() == null || live.spawn1().getWorld() == null
                || live.spawn2() == null || live.spawn2().getWorld() == null) {
            abort(match, "spawn-world-unloaded");
            plugin.messages().send(match.playerOne(), "match-no-arena");
            plugin.messages().send(match.playerTwo(), "match-no-arena");
            return;
        }
        prepareInventoriesAndTeleport(match);
    }

    private void prepareInventoriesAndTeleport(Match match) {
        Player one = match.playerOne();
        Player two = match.playerTwo();
        if (one == null || two == null || !one.isOnline() || !two.isOnline()) {
            abort(match, "offline");
            return;
        }
        boolean backupOne;
        boolean backupTwo;
        if (match.ownInventory()) {
            backupOne = plugin.backups().backupOwnInventory(one, match.id(), match.keepInventory(one.getUniqueId()));
            backupTwo = plugin.backups().backupOwnInventory(two, match.id(), match.keepInventory(two.getUniqueId()));
        } else {
            backupOne = plugin.backups().backupAndApplyKit(one, match.kit(), match.id());
            backupTwo = plugin.backups().backupAndApplyKit(two, match.kit(), match.id());
        }
        if (!backupOne || !backupTwo) {
            abort(match, "backup-failed");
            return;
        }
        Location spawn1 = match.spawnFor(one.getUniqueId());
        Location spawn2 = match.spawnFor(two.getUniqueId());
        if (spawn1 == null || spawn2 == null) {
            abort(match, "spawn-missing");
            return;
        }
        one.teleportAsync(spawn1).thenAccept(ok -> Tasks.sync(() -> afterTeleport(match)));
        two.teleportAsync(spawn2).thenAccept(ok -> Tasks.sync(() -> afterTeleport(match)));
        Tasks.later(() -> {
            if (match.state() == MatchState.PREPARING || match.state() == MatchState.WAITING) {
                abort(match, "teleport-timeout");
            }
        }, 20L * 12);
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
        if (one == null || two == null || !one.isOnline() || !two.isOnline()) {
            abort(match, "offline-after-teleport");
            return;
        }
        freeze(one, match.spawnFor(one.getUniqueId()));
        freeze(two, match.spawnFor(two.getUniqueId()));
        match.freezeLocations(
                match.spawnFor(one.getUniqueId()) == null ? null : match.spawnFor(one.getUniqueId()).clone(),
                match.spawnFor(two.getUniqueId()) == null ? null : match.spawnFor(two.getUniqueId()).clone()
        );
        if (match.kit() != null) {
            match.kit().apply(one);
            match.kit().apply(two);
        } else {
            prepareOwnInventoryFighter(one);
            prepareOwnInventoryFighter(two);
        }
        if (plugin.settings().showBossBar()) {
            BossBar bar = BossBar.bossBar(match.bossName(), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
            match.bossBar(bar);
            one.showBossBar(bar);
            two.showBossBar(bar);
        }
        match.state(MatchState.COUNTDOWN);
        int countdown = match.kit() == null
                ? plugin.settings().countdownSeconds()
                : Math.max(1, match.kit().countdown() > 0 ? match.kit().countdown() : plugin.settings().countdownSeconds());
        match.countdownLeft(countdown);
    }

    private void prepareOwnInventoryFighter(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        double health = max == null ? 20.0 : max.getValue();
        player.setHealth(Math.max(1.0, health));
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setFireTicks(0);
        player.setGameMode(GameMode.SURVIVAL);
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
            TagResolver mode = Messages.p("mode", match.ranked() ? "RANKED" : "UNRANKED");
            plugin.messages().title(one, "match-countdown-title", "match-countdown-subtitle", Messages.p("count", String.valueOf(left)), Messages.p("player", one.getName()), mode);
            plugin.messages().title(two, "match-countdown-title", "match-countdown-subtitle", Messages.p("count", String.valueOf(left)), Messages.p("player", two.getName()), mode);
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
            plugin.messages().title(one, "match-start-title", "match-start-subtitle",
                    Messages.p("player", one.getName()),
                    Messages.p("mode", match.ranked() ? "RANKED" : "UNRANKED"),
                    Messages.p("opponent", two == null ? "?" : two.getName()));
            Sounds.play(one, plugin.settings().sound("match-start"));
        }
        if (two != null) {
            unfreeze(two);
            plugin.messages().title(two, "match-start-title", "match-start-subtitle",
                    Messages.p("player", two.getName()),
                    Messages.p("mode", match.ranked() ? "RANKED" : "UNRANKED"),
                    Messages.p("opponent", one == null ? "?" : one.getName()));
            Sounds.play(two, plugin.settings().sound("match-start"));
        }
    }

    public void handleDeath(Player dead) {
        Match match = byPlayer.get(dead.getUniqueId());
        if (match == null || !match.active()) {
            return;
        }
        if (InventoryPolicy.allowDeathDrops(match.ownInventory(), match.keepInventory(dead.getUniqueId()))) {
            plugin.backups().consumeWithoutRestore(dead.getUniqueId());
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
        String kitId = match.kitId();
        if (winner == null || loser == null) {
            if (draw) {
                PlayerStats one = plugin.stats().cachedOrDefault(match.playerOneId(), match.playerOneName());
                PlayerStats two = plugin.stats().cachedOrDefault(match.playerTwoId(), match.playerTwoName());
                one.recordDraw(kitId);
                two.recordDraw(kitId);
            }
            return;
        }
        PlayerStats winStats = plugin.stats().cachedOrDefault(winner.getUniqueId(), winner.getName());
        PlayerStats loseStats = plugin.stats().cachedOrDefault(loser.getUniqueId(), loser.getName());
        EloService.Result elo = plugin.elo().apply(winStats, loseStats, match.ranked());
        if (draw) {
            winStats.recordDraw(kitId);
            loseStats.recordDraw(kitId);
        } else {
            winStats.recordWin(kitId, elo.winnerAfter(), match.ranked());
            int loserElo = elo.loserAfter();
            if (match.ranked() && (loser == null || !loser.isOnline())) {
                loserElo = Math.max(plugin.settings().minElo(), loserElo - plugin.settings().rankedQuitPenalty());
            }
            loseStats.recordLoss(kitId, loserElo, match.ranked());
            plugin.hooks().reward(winner);
            if (match.ranked() && plugin.ranks() != null && winStats.streak() > 1) {
                plugin.ranks().maybeStreakReward(winner, winStats.streak());
            }
            if (match.ranked() && plugin.ranks() != null) {
                plugin.ranks().applyRankChange(winner, elo.winnerBefore(), elo.winnerAfter());
                if (loser != null) {
                    plugin.ranks().applyRankChange(loser, elo.loserBefore(), loserElo);
                }
            }
        }
        plugin.stats().saveMysqlCompatible(winStats);
        plugin.stats().saveMysqlCompatible(loseStats);
        plugin.stats().saveHistory(new MatchRecord(
                match.id(),
                winner.getUniqueId(),
                loser.getUniqueId(),
                winner.getName(),
                loser.getName(),
                kitId,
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
        if (plugin.scoreboards() != null) {
            plugin.scoreboards().clear(match.playerOneId());
            plugin.scoreboards().clear(match.playerTwoId());
        }
        Player one = match.playerOne();
        Player two = match.playerTwo();
        restoreInventory(match, one);
        restoreInventory(match, two);
        java.util.concurrent.CompletableFuture<Void> teleportOne = teleportToLobby(match, one);
        java.util.concurrent.CompletableFuture<Void> teleportTwo = teleportToLobby(match, two);
        java.util.concurrent.CompletableFuture.allOf(teleportOne, teleportTwo).thenRun(() -> Tasks.sync(() -> {
            DuelInstance instance = match.instance();
            if (instance != null && plugin.instances() != null) {
                plugin.instances().release(instance);
            } else {
                plugin.arenas().release(match.arena(), match.id());
            }
            byPlayer.remove(match.playerOneId());
            byPlayer.remove(match.playerTwoId());
            plugin.sessions().clear(match.playerOneId());
            plugin.sessions().clear(match.playerTwoId());
            match.state(MatchState.CLOSED);
            matches.remove(match.id());
            if (drawStatsApplied) {
                PlayerStats statsOne = plugin.stats().cachedOrDefault(match.playerOneId(), match.playerOneName());
                PlayerStats statsTwo = plugin.stats().cachedOrDefault(match.playerTwoId(), match.playerTwoName());
                statsOne.recordDraw(match.kitId());
                statsTwo.recordDraw(match.kitId());
                plugin.stats().saveMysqlCompatible(statsOne);
                plugin.stats().saveMysqlCompatible(statsTwo);
            }
            offerRematch(match);
        }));
    }

    private void restoreInventory(Match match, Player player) {
        if (player == null) {
            return;
        }
        if (player.isDead() && plugin.settings().autoRespawn()) {
            player.spigot().respawn();
        }
        unfreeze(player);
        InventorySnapshot snapshot = plugin.backups().snapshot(player.getUniqueId());
        boolean restore = snapshot == null || InventoryPolicy.shouldRestore(
                match.ownInventory() || snapshot.ownInventory(),
                snapshot == null ? match.keepInventory(player.getUniqueId()) : snapshot.keepInventory(),
                snapshot != null && snapshot.consumed()
        );
        if (restore) {
            plugin.backups().restore(player, false);
        } else {
            plugin.backups().consumeWithoutRestore(player.getUniqueId());
        }
    }

    private java.util.concurrent.CompletableFuture<Void> teleportToLobby(Match match, Player player) {
        if (player == null || !player.isOnline()) {
            return java.util.concurrent.CompletableFuture.completedFuture(null);
        }
        InventorySnapshot snapshot = plugin.backups().snapshot(player.getUniqueId());
        Location original = snapshot == null ? null : snapshot.location();
        Location lobby = plugin.settings().useOriginalLocation() && original != null && original.getWorld() != null
                ? original
                : plugin.settings().lobby();
        if (lobby == null || lobby.getWorld() == null) {
            plugin.getLogger().severe("[TELEPORT] Lobby invalid pentru " + player.getName()
                    + " configuredWorld=" + plugin.settings().configuredLobbyWorld()
                    + " lobby=" + (lobby == null ? "null" : "world-unloaded")
                    + " match=" + match.id());
            if (original != null && original.getWorld() != null) {
                lobby = original;
                plugin.getLogger().warning("[TELEPORT] Se foloseste locatia originala salvata in backup pentru " + player.getName());
            }
        }
        if (lobby == null || lobby.getWorld() == null) {
            plugin.getLogger().severe("[TELEPORT] Nicio destinatie valida pentru " + player.getName() + ". Jucatorul ramane pe loc.");
            return java.util.concurrent.CompletableFuture.completedFuture(null);
        }
        Location destination = lobby.clone();
        plugin.getLogger().info("[TELEPORT] " + player.getName() + " -> " + destination.getWorld().getName()
                + " " + destination.getBlockX() + "," + destination.getBlockY() + "," + destination.getBlockZ());
        return player.teleportAsync(destination).thenAccept(ok -> {
            if (!ok) {
                plugin.getLogger().severe("[TELEPORT] teleportAsync a esuat pentru " + player.getName()
                        + " destinatie=" + destination.getWorld().getName());
            } else {
                player.setGameMode(GameMode.SURVIVAL);
            }
        }).exceptionally(ex -> {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "[TELEPORT] exceptie pentru " + player.getName(), ex);
            return null;
        });
    }

    private final Map<UUID, RematchOffer> rematches = new ConcurrentHashMap<>();

    private void offerRematch(Match match) {
        if (match.kit() == null) {
            return;
        }
        long expires = System.currentTimeMillis() + plugin.settings().rematchSeconds() * 1000L;
        rematches.put(match.playerOneId(), new RematchOffer(match.playerTwoId(), match.kitId(), match.ranked(), expires));
        rematches.put(match.playerTwoId(), new RematchOffer(match.playerOneId(), match.kitId(), match.ranked(), expires));
        Player one = Bukkit.getPlayer(match.playerOneId());
        Player two = Bukkit.getPlayer(match.playerTwoId());
        if (one != null) {
            plugin.messages().send(one, "rematch-offer", Messages.p("player", match.playerTwoName()));
        }
        if (two != null) {
            plugin.messages().send(two, "rematch-offer", Messages.p("player", match.playerOneName()));
        }
    }

    public boolean rematch(Player player) {
        RematchOffer offer = rematches.remove(player.getUniqueId());
        if (offer == null || offer.expires < System.currentTimeMillis()) {
            plugin.messages().send(player, "rematch-expired");
            return false;
        }
        Player opponent = Bukkit.getPlayer(offer.opponent);
        if (opponent == null) {
            plugin.messages().send(player, "player-not-found", Messages.p("player", "adversar"));
            return false;
        }
        rematches.remove(opponent.getUniqueId());
        Kit kit = plugin.kits().get(offer.kitId);
        if (kit == null) {
            return plugin.matches().startOwnInventory(player, opponent);
        }
        return plugin.matches().startMatch(player, opponent, kit, offer.ranked);
    }

    private record RematchOffer(UUID opponent, String kitId, boolean ranked, long expires) {
    }

    public void abort(Match match, String reason) {
        if (match.state() == MatchState.CLOSED) {
            return;
        }
        plugin.getLogger().info("Abort duel " + match.id() + " reason=" + reason);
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
        Arena arena = match.playArena();
        if (arena == null) {
            return;
        }
        if (!arena.inside(player.getLocation())) {
            Location spawn = match.spawnFor(player.getUniqueId());
            arena.pushBack(player, spawn);
        }
    }

    public Collection<Match> all() {
        return matches.values();
    }
}
