package ro.blazemc.duels.queue;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.util.Tasks;
import ro.blazemc.duels.util.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AnnouncementManager {
    private final DuelsPlugin plugin;
    private final Map<QueueType, Long> lastBroadcast = new ConcurrentHashMap<>();

    public AnnouncementManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Tasks.timer(this::tick, 20L * 10, 20L * 10);
    }

    private void tick() {
        if (!plugin.settings().announcementsEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        long interval = plugin.settings().announcementIntervalSeconds() * 1000L;
        for (QueueType type : new QueueType[]{QueueType.RANDOM_KIT, QueueType.OWN_INVENTORY}) {
            if (!plugin.queues().hasWaiting(type)) {
                lastBroadcast.remove(type);
                continue;
            }
            Long last = lastBroadcast.get(type);
            if (last != null && now - last < interval) {
                continue;
            }
            lastBroadcast.put(type, now);
            broadcast(type);
        }
    }

    public void stop(QueueType type) {
        if (!plugin.queues().hasWaiting(type)) {
            lastBroadcast.remove(type);
        }
    }

    private void broadcast(QueueType type) {
        Component prefix = Text.parse(plugin.settings().prefix() + " ");
        Component body = plugin.messages().component("queue-announce");
        Component accept = plugin.messages().component("queue-announce-accept")
                .clickEvent(ClickEvent.runCommand(type == QueueType.OWN_INVENTORY ? "/simpleduelmenu own" : "/simpleduelmenu random"))
                .hoverEvent(HoverEvent.showText(plugin.messages().component("queue-announce-hover")));
        Component message = prefix.append(body).append(Component.space()).append(accept);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.sessions().isBusy(player.getUniqueId()) || plugin.queues().entry(player.getUniqueId()) != null) {
                continue;
            }
            if (!plugin.preferences().get(player.getUniqueId()).announceQueue()) {
                continue;
            }
            player.sendMessage(message);
        }
    }
}
