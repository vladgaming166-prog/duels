package ro.blazemc.duels.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.preference.PlayerPreferences;

import java.util.List;
import java.util.Locale;

public final class SimpleDuelCommand implements CommandExecutor, TabCompleter {
    private final DuelsPlugin plugin;

    public SimpleDuelCommand(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return true;
        }
        if (!player.hasPermission("duels.simplemenu") && !player.hasPermission("duels.use")) {
            plugin.messages().send(player, "no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.guis().openSimple(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "random" -> {
                player.closeInventory();
                plugin.queues().joinRandom(player);
                yield true;
            }
            case "own" -> {
                player.closeInventory();
                plugin.queues().joinOwnInventory(player);
                yield true;
            }
            case "kits" -> {
                plugin.guis().openQueue(player, false);
                yield true;
            }
            case "keep" -> {
                plugin.preferences().toggleKeepInventory(player.getUniqueId());
                plugin.guis().openSimple(player);
                yield true;
            }
            case "announce", "announcements" -> {
                PlayerPreferences prefs = plugin.preferences().get(player.getUniqueId());
                prefs.announceQueue(!prefs.announceQueue());
                plugin.preferences().save(prefs);
                plugin.messages().send(player, prefs.announceQueue() ? "announce-enabled" : "announce-disabled");
                yield true;
            }
            case "announceown" -> {
                PlayerPreferences prefs = plugin.preferences().get(player.getUniqueId());
                prefs.announceOwn(!prefs.announceOwn());
                plugin.preferences().save(prefs);
                plugin.messages().send(player, prefs.announceOwn() ? "announce-own-enabled" : "announce-own-disabled");
                yield true;
            }
            default -> {
                plugin.guis().openSimple(player);
                yield true;
            }
        };
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("random", "own", "kits", "keep", "announce", "announceown").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
