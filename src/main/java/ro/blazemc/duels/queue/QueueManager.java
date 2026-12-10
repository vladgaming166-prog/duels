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
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.ReentrantLock;

public final class QueueManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, QueueEntry> byPlayer = new ConcurrentHashMap<>();
    private final Map<String, List<QueueEntry>> buckets = new ConcurrentHashMap<>();
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<UUID, Long> lastCancel = new ConcurrentHashMap<>();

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
        QueueType type = rankedQueue ? QueueType.KIT_RANKED : QueueType.KIT_UNRANKED;
        return enqueue(player, kit.id(), type, rankedQueue, kit.displayNamePlain(), type.display());
    }

    public boolean joinRandom(Player player) {
        if (plugin.kits().enabled().isEmpty()) {
            plugin.messages().send(player, "queue-disabled");
            return false;
        }
        return enqueue(player, "__random__", QueueType.RANDOM_KIT, false, "Random Kit", QueueType.RANDOM_KIT.display());
    }

    public boolean joinOwnInventory(Player player) {
        return enqueue(player, "__own__", QueueType.OWN_INVENTORY, false, "Inventar propriu", QueueType.OWN_INVENTORY.display());
    }

    private boolean enqueue(Player player, String kitId, QueueType type, boolean rankedQueue, String kitLabel, String modeLabel) {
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
        QueueEntry entry = new QueueEntry(player.getUniqueId(), player.getName(), kitId, type, rankedQueue, stats.elo());
        lock.lock();
        try {
            byPlayer.put(player.getUniqueId(), entry);
            buckets.computeIfAbsent(entry.bucketId(), key -> new ArrayList<>()).add(entry);
        } finally {
            lock.unlock();
        }
        plugin.messages().send(player, "queue-joined",
                Messages.p("kit", kitLabel),
                Messages.p("kit_mode", modeLabel));
        Sounds.play(player, plugin.settings().sound("queue-join"));
        return true;
    }

    public boolean leave(Player player) {
        if (!byPlayer.containsKey(player.getUniqueId())) {
            return false;
        }
        int cooldown = plugin.settings().queueCancelCooldownSeconds();
        if (cooldown > 0) {
            Long last = lastCancel.get(player.getUniqueId());
            long now = System.currentTimeMillis();
            if (last != null && now - last < cooldown * 1000L) {
                int left = (int) Math.ceil((cooldown * 1000L - (now - last)) / 1000.0);
                plugin.messages().send(player, "queue-cancel-cooldown", Messages.p("seconds", String.valueOf(left)));
                return true;
            }
        }
        QueueEntry entry = leaveSilent(player.getUniqueId());
        if (entry == null) {
            return false;
        }
        plugin.sessions().clear(player.getUniqueId());
        Kit kit = plugin.kits().get(entry.kitId());
        String label = kit == null ? entry.type().display() : kit.displayNamePlain();
        lastCancel.put(player.getUniqueId(), System.currentTimeMillis());
        plugin.messages().send(player, "queue-left", Messages.p("kit", label));
        Sounds.play(player, plugin.settings().sound("queue-leave"));
        if (plugin.announcements() != null) {
            plugin.announcements().stop(entry.type());
        }
        return true;
    }

    public QueueEntry leaveSilent(UUID uuid) {
        lock.lock();
        try {
            QueueEntry entry = byPlayer.remove(uuid);
            if (entry == null) {
                return null;
            }
            List<QueueEntry> list = buckets.get(entry.bucketId());
            if (list != null) {
                list.removeIf(existing -> existing.playerId().equals(uuid));
            }
            if (plugin.announcements() != null) {
                plugin.announcements().stop(entry.type());
            }
            return entry;
        } finally {
            lock.unlock();
        }
    }

    public QueueEntry entry(UUID uuid) {
        return byPlayer.get(uuid);
    }

    public List<QueueEntry> waitingOnline() {
        List<QueueEntry> list = new ArrayList<>();
        for (QueueEntry entry : byPlayer.values()) {
            if (Bukkit.getPlayer(entry.playerId()) != null) {
                list.add(entry);
            }
        }
        return list;
    }

    public Collection<QueueEntry> allEntries() {
        return byPlayer.values();
    }

    public boolean hasWaiting(QueueType type) {
        for (QueueEntry entry : byPlayer.values()) {
            if (entry.type() == type && Bukkit.getPlayer(entry.playerId()) != null) {
                return true;
            }
        }
        return false;
    }

    public int size(String kitId, boolean rankedQueue) {
        QueueType type = rankedQueue ? QueueType.KIT_RANKED : QueueType.KIT_UNRANKED;
        List<QueueEntry> list = buckets.get(type.name() + ":" + type.bucketKey(kitId));
        return list == null ? 0 : list.size();
    }

    public int position(UUID uuid) {
        QueueEntry entry = byPlayer.get(uuid);
        if (entry == null) {
            return 0;
        }
        List<QueueEntry> list = buckets.get(entry.bucketId());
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
            for (String key : new ArrayList<>(buckets.keySet())) {
                matchBucket(key, starts);
            }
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
            List<QueueEntry> list = buckets.get(entry.bucketId());
            if (list != null) {
                list.removeIf(existing -> existing.playerId().equals(entry.playerId()));
            }
            plugin.sessions().clear(entry.playerId());
            if (plugin.announcements() != null) {
                plugin.announcements().stop(entry.type());
            }
            Player player = Bukkit.getPlayer(entry.playerId());
            if (player != null) {
                plugin.messages().send(player, "queue-timeout");
            }
        }
    }

    private void matchBucket(String bucketId, List<Runnable> starts) {
        List<QueueEntry> source = buckets.get(bucketId);
        if (source == null || source.size() < 2) {
            return;
        }
        List<QueueEntry> list = new ArrayList<>(source);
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
                if (first.playerId().equals(candidate.playerId()) || first.type() != candidate.type()) {
                    continue;
                }
                if (first.type() == QueueType.KIT_RANKED && !inRange(first, candidate)) {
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
            if (plugin.announcements() != null) {
                plugin.announcements().stop(one.type());
            }
            starts.add(() -> Tasks.sync(() -> startFromQueue(one, two)));
        }
    }

    private void startFromQueue(QueueEntry one, QueueEntry two) {
        Player p1 = Bukkit.getPlayer(one.playerId());
        Player p2 = Bukkit.getPlayer(two.playerId());
        if (p1 == null || p2 == null) {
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
        switch (one.type()) {
            case OWN_INVENTORY -> plugin.matches().startOwnInventory(p1, p2);
            case RANDOM_KIT -> {
                Kit kit = randomKit();
                if (kit == null) {
                    plugin.messages().send(p1, "queue-disabled");
                    plugin.messages().send(p2, "queue-disabled");
                    return;
                }
                plugin.matches().startMatch(p1, p2, kit, false);
            }
            case KIT_RANKED -> {
                Kit kit = plugin.kits().get(one.kitId());
                if (kit == null) {
                    return;
                }
                plugin.matches().startMatch(p1, p2, kit, true);
            }
            case KIT_UNRANKED -> {
                Kit kit = plugin.kits().get(one.kitId());
                if (kit == null) {
                    return;
                }
                plugin.matches().startMatch(p1, p2, kit, false);
            }
        }
    }

    private Kit randomKit() {
        List<Kit> kits = plugin.kits().queueable(false);
        if (kits.isEmpty()) {
            kits = plugin.kits().enabled();
        }
        if (kits.isEmpty()) {
            return null;
        }
        return kits.get(ThreadLocalRandom.current().nextInt(kits.size()));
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
        List<QueueEntry> list = buckets.get(entry.bucketId());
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
            int eta = Math.max(3, plugin.settings().estimatedWaitBaseline() / Math.max(1, Math.max(1, buckets.getOrDefault(entry.bucketId(), List.of()).size())));
            plugin.messages().actionBar(player, "queue-position",
                    Messages.p("position", String.valueOf(position)),
                    Messages.p("eta", String.valueOf(eta)));
        }
    }

    public void clear() {
        lock.lock();
        try {
            byPlayer.clear();
            buckets.clear();
        } finally {
            lock.unlock();
        }
    }
}
