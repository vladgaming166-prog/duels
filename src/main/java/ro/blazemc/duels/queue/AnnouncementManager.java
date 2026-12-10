package ro.blazemc.duels.queue;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.util.Sounds;
import ro.blazemc.duels.util.Tasks;
import ro.blazemc.duels.util.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AnnouncementManager {
    private final DuelsPlugin plugin;
    private final Map<String, Long> lastBroadcast = new java.util.concurrent.ConcurrentHashMap<>();

    public AnnouncementManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Tasks.timer(this::tick, 20L, 20L);
    }

    private void tick() {
        if (!plugin.settings().announcementsEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        long interval = plugin.settings().announcementIntervalSeconds() * 1000L;
        Map<String, List<QueueEntry>> groups = new LinkedHashMap<>();
        for (QueueEntry entry : plugin.queues().waitingOnline()) {
            if (!plugin.preferences().get(entry.playerId()).announceOwn()) {
                continue;
            }
            if (entry.ranked() && !plugin.settings().announceRanked()) {
                continue;
            }
            if (!entry.ranked() && !plugin.settings().announceUnranked()) {
                continue;
            }
            groups.computeIfAbsent(entry.bucketId(), key -> new ArrayList<>()).add(entry);
        }
        lastBroadcast.keySet().removeIf(key -> !groups.containsKey(key));
        for (Map.Entry<String, List<QueueEntry>> group : groups.entrySet()) {
            Long last = lastBroadcast.get(group.getKey());
            if (last != null && now - last < interval) {
                continue;
            }
            lastBroadcast.put(group.getKey(), now);
            broadcast(group.getValue().getFirst());
        }
    }

    public void stop(QueueType type) {
        lastBroadcast.entrySet().removeIf(entry -> !plugin.queues().hasWaiting(type) && entry.getKey().startsWith(type.name()));
    }

    private void broadcast(QueueEntry sample) {
        Kit kit = plugin.kits().get(sample.kitId());
        String kitName = kit == null ? sample.type().display() : kit.displayNamePlain();
        String mode = sample.ranked() ? "RANKED" : "UNRANKED";
        String command = sample.ranked()
                ? "duels queue ranked " + (kit == null ? "" : kit.id())
                : "duels queue unranked " + (kit == null ? sample.kitId() : kit.id());
        if (sample.type() == QueueType.OWN_INVENTORY) {
            command = "simpleduelmenu own";
        } else if (sample.type() == QueueType.RANDOM_KIT) {
            command = "simpleduelmenu random";
        }
        Component prefix = Text.parse(plugin.settings().prefix() + " ");
        Component body = plugin.messages().component("queue-announce-mode",
                Messages.p("kit", kitName),
                Messages.p("mode", mode));
        Component accept = plugin.messages().component("queue-announce-accept")
                .clickEvent(ClickEvent.runCommand("/" + command.trim()))
                .hoverEvent(HoverEvent.showText(plugin.messages().component("queue-announce-hover")));
        Component message = prefix.append(body).append(Component.space()).append(accept);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.queues().entry(player.getUniqueId()) != null) {
                continue;
            }
            if (!plugin.preferences().get(player.getUniqueId()).announceQueue()) {
                continue;
            }
            player.sendMessage(message);
            Sounds.play(player, plugin.settings().sound("challenge"));
        }
    }
}
