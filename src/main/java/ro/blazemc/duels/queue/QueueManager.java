package ro.blazemc.duels.queue;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.session.PlayerState;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.Sounds;
import ro.blazemc.duels.util.Tasks;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public final class QueueManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, QueueEntry> byPlayer = new ConcurrentHashMap<>();
    private final Map<String, List<QueueEntry>> ranked = new ConcurrentHashMap<>();
    private final Map<String, List<QueueEntry>> unranked = new ConcurrentHashMap<>();
    private final ReentrantLock lock = new ReentrantLock();

    public QueueManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Tasks.timer(this::tick, 20L, 20L);
        Tasks.timer(this::updatePositions, plugin.settings().queuePositionTicks(), plugin.settings().queuePositionTicks());
    }

    public boolean join(Player player, Kit kit, boolean rankedQueue) {
        if (player == null || kit == null) {
            return false;
        }
        if (!kit.enabled() || !kit.queueEnabled()) {
            plugin.messages().send(player, "kit-disabled");
            return false;
        }
        if (rankedQueue && !kit.ranked()) {
            plugin.messages().send(player, "queue-disabled");
            return false;
        }
        if (!rankedQueue && !kit.unranked()) {
            plugin.messages().send(player, "queue-disabled");
            return false;
        }
        if (plugin.sessions().inMatch(player.getUniqueId()) || plugin.matches().byPlayer(player.getUniqueId()) != null) {
            plugin.messages().send(player, "queue-in-match");
            return false;
        }
        if (plugin.sessions().spectating(player.getUniqueId())) {
            plugin.messages().send(player, "queue-spectating");
            return false;
        }
        if (byPlayer.containsKey(player.getUniqueId())) {
            plugin.messages().send(player, "queue-already");
            return false;
        }
        if (!plugin.sessions().tryEnter(player.getUniqueId(), PlayerState.QUEUED)) {
            plugin.messages().send(player, "queue-already");
            return false;
        }
        PlayerStats stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        QueueEntry entry = new QueueEntry(player.getUniqueId(), player.getName(), kit.id(), rankedQueue, stats.elo());
        lock.lock();
        try {
            byPlayer.put(player.getUniqueId(), entry);
            bucket(rankedQueue).computeIfAbsent(kit.id(), key -> new ArrayList<>()).add(entry);
        } finally {
            lock.unlock();
        }
        plugin.messages().send(player, "queue-joined",
                Messages.p("kit", kit.displayNamePlain()),
                Messages.p("kit_mode", rankedQueue ? "Ranked" : "Unranked"));
        Sounds.play(player, plugin.settings().sound("queue-join"));
        return true;
    }

    public boolean leave(Player player) {
        QueueEntry entry = leaveSilent(player.getUniqueId());
        if (entry == null) {
            return false;
        }
        plugin.sessions().clear(player.getUniqueId());
        Kit kit = plugin.kits().get(entry.kitId());
        plugin.messages().send(player, "queue-left", Messages.p("kit", kit == null ? entry.kitId() : kit.displayNamePlain()));
        Sounds.play(player, plugin.settings().sound("queue-leave"));
        return true;
    }

    public QueueEntry leaveSilent(UUID uuid) {
        lock.lock();
        try {
            QueueEntry entry = byPlayer.remove(uuid);
            if (entry == null) {
                return null;
            }
            List<QueueEntry> list = bucket(entry.ranked()).get(entry.kitId());
            if (list != null) {
                list.removeIf(existing -> existing.playerId().equals(uuid));
            }
            return entry;
        } finally {
            lock.unlock();
        }
    }

    public QueueEntry entry(UUID uuid) {
        return byPlayer.get(uuid);
    }

    public int size(String kitId, boolean rankedQueue) {
        List<QueueEntry> list = bucket(rankedQueue).get(kitId);
        return list == null ? 0 : list.size();
    }

    public int position(UUID uuid) {
        QueueEntry entry = byPlayer.get(uuid);
        if (entry == null) {
            return 0;
        }
        List<QueueEntry> list = bucket(entry.ranked()).get(entry.kitId());
        if (list == null) {
            return 0;
        }
        int index = 0;
        for (QueueEntry existing : list) {
            index++;
            if (existing.playerId().equals(uuid)) {
                return index;
            }
        }
        return 0;
    }

    private void tick() {
        lock.lock();
        List<Runnable> starts = new ArrayList<>();
        try {
            expire();
            matchBucket(true, starts);
            matchBucket(false, starts);
        } finally {
            lock.unlock();
        }
        for (Runnable runnable : starts) {
            runnable.run();
        }
    }

    private void expire() {
        int timeout = plugin.settings().queueTimeoutSeconds();
        Iterator<Map.Entry<UUID, QueueEntry>> iterator = byPlayer.entrySet().iterator();
        while (iterator.hasNext()) {
            QueueEntry entry = iterator.next().getValue();
            if (entry.waitSeconds() < timeout) {
                continue;
            }
            iterator.remove();
            List<QueueEntry> list = bucket(entry.ranked()).get(entry.kitId());
            if (list != null) {
                list.removeIf(existing -> existing.playerId().equals(entry.playerId()));
            }
            plugin.sessions().clear(entry.playerId());
            Player player = Bukkit.getPlayer(entry.playerId());
            if (player != null) {
                plugin.messages().send(player, "queue-timeout");
            }
        }
    }

    private void matchBucket(boolean rankedQueue, List<Runnable> starts) {
        for (Map.Entry<String, List<QueueEntry>> bucket : bucket(rankedQueue).entrySet()) {
            List<QueueEntry> list = new ArrayList<>(bucket.getValue());
            list.sort((a, b) -> Integer.compare(b.waitSeconds(), a.waitSeconds()));
            boolean[] used = new boolean[list.size()];
            for (int i = 0; i < list.size(); i++) {
                if (used[i]) {
                    continue;
                }
                QueueEntry first = list.get(i);
                QueueEntry partner = null;
                int partnerIndex = -1;
                for (int j = i + 1; j < list.size(); j++) {
                    if (used[j]) {
                        continue;
                    }
                    QueueEntry candidate = list.get(j);
                    if (first.playerId().equals(candidate.playerId())) {
                        continue;
                    }
                    if (rankedQueue && !inRange(first, candidate)) {
                        continue;
                    }
                    partner = candidate;
                    partnerIndex = j;
                    break;
                }
                if (partner == null) {
                    continue;
                }
                used[i] = true;
                used[partnerIndex] = true;
                QueueEntry one = first;
                QueueEntry two = partner;
                removeLocked(one.playerId());
                removeLocked(two.playerId());
                String kitId = bucket.getKey();
                starts.add(() -> Tasks.sync(() -> {
                    Player p1 = Bukkit.getPlayer(one.playerId());
                    Player p2 = Bukkit.getPlayer(two.playerId());
                    Kit kit = plugin.kits().get(kitId);
                    if (p1 == null || p2 == null || kit == null) {
                        if (p1 != null) {
                            plugin.sessions().clear(p1.getUniqueId());
                        }
                        if (p2 != null) {
                            plugin.sessions().clear(p2.getUniqueId());
                        }
                        return;
                    }
                    plugin.sessions().clear(p1.getUniqueId());
                    plugin.sessions().clear(p2.getUniqueId());
                    plugin.matches().startMatch(p1, p2, kit, rankedQueue);
                }));
            }
        }
    }

    private boolean inRange(QueueEntry a, QueueEntry b) {
        int rangeA = a.currentRange(plugin.settings().eloRangeStart(), plugin.settings().eloRangeExpandPerSecond(), plugin.settings().eloRangeMax());
        int rangeB = b.currentRange(plugin.settings().eloRangeStart(), plugin.settings().eloRangeExpandPerSecond(), plugin.settings().eloRangeMax());
        int range = Math.max(rangeA, rangeB);
        return Math.abs(a.elo() - b.elo()) <= range;
    }

    private void removeLocked(UUID uuid) {
        QueueEntry entry = byPlayer.remove(uuid);
        if (entry == null) {
            return;
        }
        List<QueueEntry> list = bucket(entry.ranked()).get(entry.kitId());
        if (list != null) {
            list.removeIf(existing -> existing.playerId().equals(uuid));
        }
    }

    private void updatePositions() {
        for (QueueEntry entry : byPlayer.values()) {
            Player player = Bukkit.getPlayer(entry.playerId());
            if (player == null) {
                continue;
            }
            int position = position(entry.playerId());
            int eta = Math.max(3, plugin.settings().estimatedWaitBaseline() / Math.max(1, size(entry.kitId(), entry.ranked())));
            plugin.messages().actionBar(player, "queue-position",
                    Messages.p("position", String.valueOf(position)),
                    Messages.p("eta", String.valueOf(eta)));
        }
    }

    private Map<String, List<QueueEntry>> bucket(boolean rankedQueue) {
        return rankedQueue ? ranked : unranked;
    }

    public void clear() {
        lock.lock();
        try {
            byPlayer.clear();
            ranked.clear();
            unranked.clear();
        } finally {
            lock.unlock();
        }
    }
}
