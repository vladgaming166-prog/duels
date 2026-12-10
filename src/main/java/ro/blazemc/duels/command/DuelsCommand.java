package ro.blazemc.duels.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.statistics.PlayerStats;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class DuelsCommand implements CommandExecutor, TabCompleter {
    private final DuelsPlugin plugin;

    public DuelsCommand(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.messages().send(sender, "players-only");
                return true;
            }
            plugin.guis().openMain(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "queue" -> queue(sender, args);
            case "stats" -> stats(sender, args);
            case "challenge" -> challenge(sender, args);
            case "accept" -> accept(sender, args);
            case "deny" -> deny(sender, args);
            case "leave" -> leave(sender);
            case "spectate" -> spectate(sender, args);
            case "kit" -> kit(sender);
            case "ranked" -> ranked(sender);
            case "rematch" -> rematch(sender);
            case "announce", "announcements" -> announce(sender, false);
            case "announceown" -> announce(sender, true);
            case "admin" -> admin(sender, args);
            default -> {
                plugin.messages().send(sender, "unknown-subcommand");
                yield true;
            }
        };
    }

    private boolean queue(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.queue")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        boolean ranked = args.length >= 2 && args[1].equalsIgnoreCase("ranked");
        if (args.length >= 3) {
            Kit kit = plugin.kits().get(args[2]);
            if (kit == null) {
                plugin.messages().send(player, "kit-not-found", Messages.p("kit", args[2]));
                return true;
            }
            plugin.queues().join(player, kit, ranked || (args.length >= 2 && args[1].equalsIgnoreCase("ranked")));
            return true;
        }
        plugin.guis().openQueue(player, ranked);
        return true;
    }

    private boolean stats(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.stats")) {
            plugin.messages().send(sender, "no-permission");
            return true;
        }
        Player target;
        if (args.length >= 2) {
            if (!sender.hasPermission("duels.stats.others")) {
                plugin.messages().send(sender, "no-permission");
                return true;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.messages().send(sender, "player-not-found", Messages.p("player", args[1]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            plugin.messages().send(sender, "players-only");
            return true;
        }
        sendStats(sender, target);
        if (sender instanceof Player player) {
            plugin.guis().openStats(player, target);
        }
        return true;
    }

    private void sendStats(CommandSender sender, Player target) {
        PlayerStats stats = plugin.stats().cachedOrDefault(target.getUniqueId(), target.getName());
        plugin.messages().send(sender, "stats-header", Messages.p("player", target.getName()));
        sendStat(sender, "Rank", plugin.ranks() == null ? "BRONZE" : plugin.ranks().assigned(stats).tier().name());
        sendStat(sender, "Elo", String.valueOf(stats.elo()));
        sendStat(sender, "Victorii", String.valueOf(stats.wins()));
        sendStat(sender, "Infrangeri", String.valueOf(stats.losses()));
        sendStat(sender, "Meciuri", String.valueOf(stats.matches()));
        sendStat(sender, "Winrate", String.format(Locale.US, "%.1f%%", stats.winRate()));
        sendStat(sender, "Streak", stats.streak() + " (best " + stats.bestStreak() + ")");
        sendStat(sender, "Kit favorit", stats.favoriteKit());
    }

    private void sendStat(CommandSender sender, String label, String value) {
        plugin.messages().send(sender, "stats-line", Messages.p("label", label), Messages.p("value", value));
    }

    private boolean challenge(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.challenge")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        if (args.length < 2) {
            plugin.guis().openChallenge(player);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(player, "player-not-found", Messages.p("player", args[1]));
            return true;
        }
        if (args.length >= 3) {
            Kit kit = plugin.kits().get(args[2]);
            if (kit == null) {
                plugin.messages().send(player, "kit-not-found", Messages.p("kit", args[2]));
                return true;
            }
            boolean ranked = args.length >= 4 && args[3].equalsIgnoreCase("ranked");
            plugin.challenges().send(player, target, kit, ranked);
            return true;
        }
        plugin.challenges().beginSelect(player, target);
        return true;
    }

    private boolean accept(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.accept") || args.length < 2) {
            plugin.messages().send(player, args.length < 2 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels accept <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(player, "player-not-found", Messages.p("player", args[1]));
            return true;
        }
        plugin.challenges().accept(player, target);
        return true;
    }

    private boolean deny(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.deny") || args.length < 2) {
            plugin.messages().send(player, args.length < 2 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels deny <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(player, "player-not-found", Messages.p("player", args[1]));
            return true;
        }
        plugin.challenges().deny(player, target);
        return true;
    }

    private boolean leave(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.leave")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        if (plugin.queues().leave(player)) {
            return true;
        }
        if (plugin.spectators().leave(player)) {
            return true;
        }
        if (plugin.matches().byPlayer(player.getUniqueId()) != null) {
            plugin.matches().leave(player);
            return true;
        }
        plugin.messages().send(player, "match-not-in");
        return true;
    }

    private boolean spectate(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.spectate")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        if (args.length < 2) {
            plugin.guis().openMatches(player);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(player, "player-not-found", Messages.p("player", args[1]));
            return true;
        }
        plugin.spectators().spectate(player, target);
        return true;
    }

    private boolean ranked(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        plugin.guis().openRanked(player);
        return true;
    }

    private boolean announce(CommandSender sender, boolean own) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        var prefs = plugin.preferences().get(player.getUniqueId());
        if (own) {
            prefs.announceOwn(!prefs.announceOwn());
            plugin.preferences().save(prefs);
            plugin.messages().send(player, prefs.announceOwn() ? "announce-own-enabled" : "announce-own-disabled");
        } else {
            prefs.announceQueue(!prefs.announceQueue());
            plugin.preferences().save(prefs);
            plugin.messages().send(player, prefs.announceQueue() ? "announce-enabled" : "announce-disabled");
        }
        return true;
    }

    private boolean rematch(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        plugin.matches().rematch(player);
        return true;
    }

    private boolean kit(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.kit")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        plugin.guis().openKits(player, "browse");
        return true;
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin")) {
            plugin.messages().send(sender, "admin-no-permission");
            return true;
        }
        if (args.length == 1) {
            if (sender instanceof Player player) {
                plugin.guis().openAdmin(player);
            } else {
                plugin.messages().send(sender, "players-only");
            }
            return true;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("duels.admin.reload")) {
                    plugin.messages().send(sender, "no-permission");
                    yield true;
                }
                plugin.reloadAll();
                plugin.messages().send(sender, "reload-success");
                yield true;
            }
            case "createkit" -> adminCreateKit(sender, args);
            case "deletekit" -> adminDeleteKit(sender, args);
            case "createarena" -> adminCreateArena(sender, args);
            case "deletearena" -> adminDeleteArena(sender, args);
            case "setspawn", "setarenaspawn" -> adminSetSpawn(sender, args);
            case "setarena", "setspectatorspawn" -> adminSetArena(sender, args);
            case "setlobby" -> adminSetLobby(sender);
            case "setworld" -> adminSetWorld(sender, args);
            case "setregion" -> adminSetRegion(sender, args);
            case "wand" -> adminWand(sender);
            case "setpos1" -> adminSetPos(sender, 1);
            case "setpos2" -> adminSetPos(sender, 2);
            case "regions" -> adminRegions(sender);
            case "setelo" -> adminSetElo(sender, args);
            case "setrank" -> adminSetRank(sender, args);
            case "resetstats" -> adminResetStats(sender, args);
            case "matches" -> adminMatches(sender);
            case "queues" -> adminQueues(sender);
            case "arenas" -> adminArenas(sender);
            case "instances" -> adminInstances(sender);
            case "lobbycheck" -> adminLobbyCheck(sender);
            case "recovery" -> adminRecovery(sender);
            case "stats" -> adminStats(sender, args);
            case "end" -> adminEnd(sender, args);
            default -> {
                plugin.messages().send(sender, "unknown-subcommand");
                yield true;
            }
        };
    }

    private boolean adminCreateKit(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.admin.kit") || args.length < 3) {
            plugin.messages().send(player, args.length < 3 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels admin createkit <name>"));
            return true;
        }
        String name = args[2].toLowerCase(Locale.ROOT);
        if (plugin.kits().get(name) != null) {
            plugin.messages().send(player, "kit-exists", Messages.p("kit", name));
            return true;
        }
        Kit kit = plugin.kits().createFromPlayer(player, name);
        plugin.messages().send(player, "kit-created", Messages.p("kit", kit.displayNamePlain()));
        plugin.guis().openKitEditor(player, kit);
        return true;
    }

    private boolean adminDeleteKit(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.kit") || args.length < 3) {
            plugin.messages().send(sender, args.length < 3 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels admin deletekit <name>"));
            return true;
        }
        String name = args[2];
        if (plugin.kits().get(name) == null) {
            plugin.messages().send(sender, "kit-not-found", Messages.p("kit", name));
            return true;
        }
        plugin.kits().delete(name);
        plugin.messages().send(sender, "kit-deleted", Messages.p("kit", name));
        return true;
    }

    private boolean adminCreateArena(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.admin.arena") || args.length < 3) {
            plugin.messages().send(player, args.length < 3 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels admin createarena <name>"));
            return true;
        }
        String name = args[2].toLowerCase(Locale.ROOT);
        if (plugin.arenas().get(name) != null) {
            plugin.messages().send(player, "arena-exists", Messages.p("arena", name));
            return true;
        }
        Arena arena = plugin.arenas().create(name, player);
        plugin.messages().send(player, "arena-created", Messages.p("arena", arena.name()));
        return true;
    }

    private boolean adminDeleteArena(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.arena") || args.length < 3) {
            plugin.messages().send(sender, args.length < 3 ? "invalid-usage" : "no-permission", Messages.p("usage", "/duels admin deletearena <name>"));
            return true;
        }
        if (plugin.arenas().get(args[2]) == null) {
            plugin.messages().send(sender, "arena-not-found", Messages.p("arena", args[2]));
            return true;
        }
        plugin.arenas().delete(args[2]);
        plugin.messages().send(sender, "arena-deleted", Messages.p("arena", args[2]));
        return true;
    }

    private boolean adminSetSpawn(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.admin.arena") || args.length < 4) {
            plugin.messages().send(player, "invalid-usage", Messages.p("usage", "/duels admin setspawn <arena> <1|2>"));
            return true;
        }
        Arena arena = plugin.arenas().get(args[2]);
        if (arena == null) {
            plugin.messages().send(player, "arena-not-found", Messages.p("arena", args[2]));
            return true;
        }
        int slot;
        try {
            slot = Integer.parseInt(args[3]);
        } catch (NumberFormatException ex) {
            plugin.messages().send(player, "invalid-usage", Messages.p("usage", "/duels admin setspawn <arena> <1|2>"));
            return true;
        }
        if (slot != 1 && slot != 2) {
            plugin.messages().send(player, "invalid-usage", Messages.p("usage", "/duels admin setspawn <arena> <1|2>"));
            return true;
        }
        plugin.arenas().setSpawn(arena, slot, player.getLocation());
        plugin.messages().send(player, "arena-spawn-set", Messages.p("arena", arena.name()), Messages.p("slot", String.valueOf(slot)));
        return true;
    }

    private boolean adminSetArena(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.admin.arena") || args.length < 3) {
            plugin.messages().send(player, "invalid-usage", Messages.p("usage", "/duels admin setarena <name>"));
            return true;
        }
        Arena arena = plugin.arenas().get(args[2]);
        if (arena == null) {
            arena = plugin.arenas().create(args[2], player);
        }
        arena.spectatorSpawn(player.getLocation());
        arena.worldName(player.getWorld().getName());
        plugin.arenas().save(arena);
        plugin.messages().send(player, "arena-spectator-set", Messages.p("arena", arena.name()));
        return true;
    }

    private boolean adminSetLobby(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        plugin.getConfig().set("lobby.world", player.getWorld().getName());
        plugin.getConfig().set("lobby.x", player.getLocation().getX());
        plugin.getConfig().set("lobby.y", player.getLocation().getY());
        plugin.getConfig().set("lobby.z", player.getLocation().getZ());
        plugin.getConfig().set("lobby.yaw", player.getLocation().getYaw());
        plugin.getConfig().set("lobby.pitch", player.getLocation().getPitch());
        plugin.saveConfig();
        plugin.reloadAll();
        plugin.messages().send(player, "lobby-set");
        return true;
    }

    private boolean adminStats(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.stats") || args.length < 3) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin stats <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Messages.p("player", args[2]));
            return true;
        }
        sendStats(sender, target);
        if (sender instanceof Player player) {
            plugin.guis().openStats(player, target);
        }
        return true;
    }

    private boolean adminSetWorld(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.arena") || args.length < 3) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin setworld <world>"));
            return true;
        }
        String world = args[2];
        plugin.getConfig().set("worlds.arena", world);
        plugin.getConfig().set("instances.template-world", world);
        plugin.saveConfig();
        plugin.reloadAll();
        plugin.messages().send(sender, "world-set", Messages.p("world", world));
        return true;
    }

    private boolean adminSetRegion(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        if (!player.hasPermission("duels.admin.arena") || args.length < 3) {
            plugin.messages().send(player, "invalid-usage", Messages.p("usage", "/duels admin setregion <name>"));
            return true;
        }
        var region = plugin.regions().createFromSelection(player, args[2]);
        if (region == null) {
            plugin.messages().send(player, "region-incomplete");
            return true;
        }
        Arena linked = plugin.arenas().get(region.id());
        if (linked != null && region.pos1() != null && region.pos2() != null) {
            linked.worldName(region.worldName());
            linked.bounds(
                    region.pos1().getBlockX(), region.pos1().getBlockY(), region.pos1().getBlockZ(),
                    region.pos2().getBlockX(), region.pos2().getBlockY(), region.pos2().getBlockZ()
            );
            plugin.arenas().save(linked);
            region.linkedArena(linked.id());
            plugin.regions().save(region);
        }
        plugin.messages().send(player, "region-saved",
                Messages.p("region", region.name()),
                Messages.p("world", region.worldName()));
        return true;
    }

    private boolean adminWand(CommandSender sender) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        player.getInventory().addItem(plugin.wand().createWand());
        plugin.messages().send(player, "region-wand");
        return true;
    }

    private boolean adminSetPos(CommandSender sender, int slot) {
        Player player = player(sender);
        if (player == null) {
            return true;
        }
        var selection = plugin.regions().selection(player);
        if (slot == 1) {
            selection.pos1(player.getLocation());
            plugin.messages().send(player, "region-pos1", Messages.p("coords", ro.blazemc.duels.region.RegionManager.format(player.getLocation())));
        } else {
            selection.pos2(player.getLocation());
            plugin.messages().send(player, "region-pos2", Messages.p("coords", ro.blazemc.duels.region.RegionManager.format(player.getLocation())));
        }
        return true;
    }

    private boolean adminRegions(CommandSender sender) {
        if (plugin.regions().all().isEmpty()) {
            plugin.messages().send(sender, "region-none");
        } else {
            for (var region : plugin.regions().all()) {
                plugin.messages().send(sender, "region-list-line",
                        Messages.p("region", region.name()),
                        Messages.p("world", region.worldName() == null ? "-" : region.worldName()));
            }
        }
        if (sender instanceof Player player) {
            plugin.guis().openRegions(player);
        }
        return true;
    }

    private boolean adminEnd(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.end") || args.length < 3) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin end <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Messages.p("player", args[2]));
            return true;
        }
        Match match = plugin.matches().byPlayer(target.getUniqueId());
        if (match == null) {
            plugin.messages().send(sender, "admin-end-not-in-match");
            return true;
        }
        plugin.matches().endByAdmin(target);
        plugin.messages().send(sender, "match-ended-admin", Messages.p("player", target.getName()));
        return true;
    }

    private boolean adminSetElo(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.stats") || args.length < 4) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin setelo <player> <elo>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Messages.p("player", args[2]));
            return true;
        }
        int elo;
        try {
            elo = Integer.parseInt(args[3]);
        } catch (NumberFormatException ex) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin setelo <player> <elo>"));
            return true;
        }
        var stats = plugin.stats().cachedOrDefault(target.getUniqueId(), target.getName());
        int before = stats.elo();
        stats.elo(Math.max(plugin.settings().minElo(), Math.min(plugin.settings().maxElo(), elo)));
        plugin.stats().saveMysqlCompatible(stats);
        plugin.ranks().applyRankChange(target, before, stats.elo());
        plugin.messages().send(sender, "admin-elo-set", Messages.p("player", target.getName()), Messages.p("elo", String.valueOf(stats.elo())));
        return true;
    }

    private boolean adminSetRank(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.stats") || args.length < 4) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin setrank <player> <rank>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Messages.p("player", args[2]));
            return true;
        }
        var tier = ro.blazemc.duels.rank.RankTier.fromId(args[3]);
        var definition = plugin.ranks().byTier(tier);
        var stats = plugin.stats().cachedOrDefault(target.getUniqueId(), target.getName());
        int before = stats.elo();
        stats.elo(definition.minimumElo());
        plugin.stats().saveMysqlCompatible(stats);
        plugin.ranks().applyRankChange(target, before, stats.elo());
        plugin.messages().send(sender, "admin-rank-set", Messages.p("player", target.getName()), Messages.p("rank", definition.displayName()));
        return true;
    }

    private boolean adminResetStats(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin.stats") || args.length < 3) {
            plugin.messages().send(sender, "invalid-usage", Messages.p("usage", "/duels admin resetstats <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "player-not-found", Messages.p("player", args[2]));
            return true;
        }
        var stats = plugin.stats().cachedOrDefault(target.getUniqueId(), target.getName());
        stats.wins(0);
        stats.losses(0);
        stats.matches(0);
        stats.kills(0);
        stats.deaths(0);
        stats.streak(0);
        stats.elo(plugin.settings().startingElo());
        stats.placementsLeft(plugin.settings().placementMatches());
        stats.currentRank("bronze");
        stats.previousRank("bronze");
        plugin.stats().saveMysqlCompatible(stats);
        plugin.ranksDisplay().refresh(target);
        plugin.messages().send(sender, "admin-stats-reset", Messages.p("player", target.getName()));
        return true;
    }

    private boolean adminMatches(CommandSender sender) {
        plugin.messages().send(sender, "admin-matches-header");
        for (var match : plugin.matches().active()) {
            plugin.messages().send(sender, "admin-matches-line",
                    Messages.p("p1", match.playerOneName()),
                    Messages.p("p2", match.playerTwoName()),
                    Messages.p("kit", match.kitId()),
                    Messages.p("mode", match.ranked() ? "RANKED" : "UNRANKED"));
        }
        return true;
    }

    private boolean adminQueues(CommandSender sender) {
        plugin.messages().send(sender, "admin-queues-header");
        for (var entry : plugin.queues().waitingOnline()) {
            plugin.messages().send(sender, "admin-queues-line",
                    Messages.p("player", entry.playerName()),
                    Messages.p("kit", entry.kitId()),
                    Messages.p("mode", entry.ranked() ? "RANKED" : "UNRANKED"));
        }
        return true;
    }

    private boolean adminArenas(CommandSender sender) {
        if (sender instanceof Player player) {
            plugin.guis().openArenas(player);
        }
        for (var arena : plugin.arenas().all()) {
            plugin.messages().send(sender, "admin-arena-line",
                    Messages.p("arena", arena.id()),
                    Messages.p("world", arena.worldName() == null ? "-" : arena.worldName()),
                    Messages.p("ready", arena.ready() ? "da" : "nu"));
        }
        return true;
    }

    private boolean adminInstances(CommandSender sender) {
        plugin.messages().send(sender, "admin-instances-header");
        plugin.messages().send(sender, "admin-instances-line",
                Messages.p("enabled", String.valueOf(plugin.instances().enabled())),
                Messages.p("world", plugin.settings().arenaWorld()));
        return true;
    }

    private boolean adminLobbyCheck(CommandSender sender) {
        var lobby = plugin.settings().lobby();
        plugin.messages().send(sender, "admin-lobby-check",
                Messages.p("world", plugin.settings().configuredLobbyWorld()),
                Messages.p("loaded", lobby == null || lobby.getWorld() == null ? "NU" : "DA"));
        return true;
    }

    private boolean adminRecovery(CommandSender sender) {
        plugin.messages().send(sender, "admin-recovery-header");
        for (var snapshot : plugin.backups().activeSnapshots()) {
            plugin.messages().send(sender, "admin-recovery-line",
                    Messages.p("player", snapshot.playerName()),
                    Messages.p("state", snapshot.state().name()));
        }
        return true;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        plugin.messages().send(sender, "players-only");
        return null;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(args[0], List.of("queue", "stats", "challenge", "accept", "deny", "leave", "spectate", "kit", "ranked", "rematch", "announce", "announceown", "admin"));
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "stats", "challenge", "accept", "deny", "spectate" -> players(args[1]);
                case "queue" -> filter(args[1], List.of("ranked", "unranked"));
                case "admin" -> sender.hasPermission("duels.admin")
                        ? filter(args[1], List.of("createkit", "deletekit", "createarena", "deletearena", "setspawn", "setarenaspawn", "setarena", "setspectatorspawn", "setlobby", "setworld", "setregion", "wand", "setpos1", "setpos2", "regions", "setelo", "setrank", "resetstats", "matches", "queues", "arenas", "instances", "lobbycheck", "recovery", "reload", "stats", "end"))
                        : List.of();
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if (args[0].equalsIgnoreCase("queue")) {
                return filter(args[2], plugin.kits().ids());
            }
            if (args[0].equalsIgnoreCase("challenge")) {
                return filter(args[2], plugin.kits().ids());
            }
            if (args[0].equalsIgnoreCase("admin")) {
                return switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "deletekit" -> filter(args[2], plugin.kits().ids());
                    case "deletearena", "setspawn", "setarenaspawn", "setarena", "setspectatorspawn" -> filter(args[2], plugin.arenas().ids());
                    case "setregion" -> filter(args[2], plugin.regions().ids());
                    case "stats", "end" -> players(args[2]);
                    default -> List.of();
                };
            }
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("admin")
                && (args[1].equalsIgnoreCase("setspawn") || args[1].equalsIgnoreCase("setarenaspawn"))) {
            return filter(args[3], List.of("1", "2"));
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("challenge")) {
            return filter(args[3], List.of("ranked", "unranked"));
        }
        return List.of();
    }

    private List<String> players(String prefix) {
        return filter(prefix, Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
    }

    private List<String> filter(String prefix, List<String> values) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(value);
            }
        }
        return result;
    }

    @SafeVarargs
    private List<String> merge(List<String>... lists) {
        return Stream.of(lists).flatMap(List::stream).toList();
    }
}
