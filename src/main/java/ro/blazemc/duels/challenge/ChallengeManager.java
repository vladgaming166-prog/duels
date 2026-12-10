package ro.blazemc.duels.challenge;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.util.Sounds;
import ro.blazemc.duels.util.Tasks;
import ro.blazemc.duels.util.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ChallengeManager {
    private final DuelsPlugin plugin;
    private final Map<UUID, Challenge> outgoing = new ConcurrentHashMap<>();
    private final Map<String, Challenge> incoming = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldown = new ConcurrentHashMap<>();
    private final Map<UUID, PendingSelect> pendingKit = new ConcurrentHashMap<>();

    public ChallengeManager(DuelsPlugin plugin) {
        this.plugin = plugin;
        Tasks.timer(this::expire, 20L, 20L);
    }

    public void beginSelect(Player sender, Player target) {
        if (!precheck(sender, target)) {
            return;
        }
        pendingKit.put(sender.getUniqueId(), new PendingSelect(target.getUniqueId(), target.getName()));
        plugin.guis().openKits(sender, "challenge");
    }

    public boolean hasPendingSelect(UUID sender) {
        return pendingKit.containsKey(sender);
    }

    public PendingSelect pending(UUID sender) {
        return pendingKit.get(sender);
    }

    public void send(Player sender, Player target, Kit kit, boolean ranked) {
        if (!precheck(sender, target) || kit == null) {
            return;
        }
        if (!kit.enabled()) {
            plugin.messages().send(sender, "kit-disabled");
            return;
        }
        long now = System.currentTimeMillis();
        Long last = cooldown.get(sender.getUniqueId());
        int cooldownSeconds = plugin.settings().challengeCooldownSeconds();
        if (last != null && now - last < cooldownSeconds * 1000L) {
            long left = Math.max(1L, (cooldownSeconds * 1000L - (now - last) + 999L) / 1000L);
            plugin.messages().send(sender, "challenge-cooldown", Messages.p("seconds", String.valueOf(Math.max(1, left))));
            return;
        }
        if (outgoing.containsKey(sender.getUniqueId())) {
            plugin.messages().send(sender, "challenge-already");
            return;
        }
        Challenge challenge = new Challenge(
                sender.getUniqueId(), sender.getName(),
                target.getUniqueId(), target.getName(),
                kit.id(), ranked,
                now + plugin.settings().challengeExpirationSeconds() * 1000L
        );
        outgoing.put(sender.getUniqueId(), challenge);
        incoming.put(key(target.getUniqueId(), sender.getUniqueId()), challenge);
        pendingKit.remove(sender.getUniqueId());
        cooldown.put(sender.getUniqueId(), now);

        plugin.messages().send(sender, "challenge-sent",
                Messages.p("player", target.getName()),
                Messages.p("kit", kit.displayNamePlain()));
        plugin.messages().send(target, "challenge-received",
                Messages.p("player", sender.getName()),
                Messages.p("kit", kit.displayNamePlain()),
                Messages.p("mode", ranked ? "Ranked" : "Unranked"));

        Component accept = plugin.messages().component("challenge-click-accept")
                .clickEvent(ClickEvent.runCommand("/duels accept " + sender.getName()))
                .hoverEvent(HoverEvent.showText(plugin.messages().component("challenge-hover-accept")));
        Component deny = plugin.messages().component("challenge-click-deny")
                .clickEvent(ClickEvent.runCommand("/duels deny " + sender.getName()))
                .hoverEvent(HoverEvent.showText(plugin.messages().component("challenge-hover-deny")));
        target.sendMessage(Text.parse(plugin.settings().prefix() + " ").append(accept).append(Component.space()).append(deny));
        Sounds.play(target, plugin.settings().sound("challenge"));
        Sounds.play(sender, plugin.settings().sound("challenge"));
    }

    public void accept(Player target, Player sender) {
        Challenge challenge = incoming.remove(key(target.getUniqueId(), sender.getUniqueId()));
        if (challenge == null || challenge.expired()) {
            plugin.messages().send(target, "challenge-not-found");
            return;
        }
        outgoing.remove(sender.getUniqueId());
        Kit kit = plugin.kits().get(challenge.kitId());
        if (kit == null) {
            plugin.messages().send(target, "kit-not-found", Messages.p("kit", challenge.kitId()));
            return;
        }
        if (plugin.sessions().isBusy(target.getUniqueId()) || plugin.sessions().isBusy(sender.getUniqueId())) {
            plugin.messages().send(target, "challenge-busy");
            return;
        }
        plugin.messages().send(target, "challenge-accepted");
        plugin.messages().send(sender, "challenge-accepted");
        plugin.matches().startMatch(sender, target, kit, challenge.ranked());
    }

    public void deny(Player target, Player sender) {
        Challenge challenge = incoming.remove(key(target.getUniqueId(), sender.getUniqueId()));
        if (challenge == null) {
            plugin.messages().send(target, "challenge-not-found");
            return;
        }
        outgoing.remove(sender.getUniqueId());
        plugin.messages().send(target, "challenge-denied");
        plugin.messages().send(sender, "challenge-denied");
    }

    public void clear(UUID uuid) {
        Challenge out = outgoing.remove(uuid);
        if (out != null) {
            incoming.remove(key(out.target(), uuid));
        }
        incoming.entrySet().removeIf(entry -> entry.getValue().sender().equals(uuid) || entry.getValue().target().equals(uuid));
        pendingKit.remove(uuid);
    }

    private boolean precheck(Player sender, Player target) {
        if (target == null || !target.isOnline()) {
            plugin.messages().send(sender, "challenge-offline");
            return false;
        }
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            plugin.messages().send(sender, "challenge-self");
            return false;
        }
        if (plugin.sessions().isBusy(sender.getUniqueId()) || plugin.matches().byPlayer(sender.getUniqueId()) != null) {
            plugin.messages().send(sender, "queue-in-match");
            return false;
        }
        if (plugin.sessions().isBusy(target.getUniqueId()) || plugin.matches().byPlayer(target.getUniqueId()) != null) {
            plugin.messages().send(sender, "challenge-busy");
            return false;
        }
        return true;
    }

    private void expire() {
        outgoing.entrySet().removeIf(entry -> {
            if (!entry.getValue().expired()) {
                return false;
            }
            incoming.remove(key(entry.getValue().target(), entry.getKey()));
            Player sender = plugin.getServer().getPlayer(entry.getKey());
            if (sender != null) {
                plugin.messages().send(sender, "challenge-expired");
            }
            return true;
        });
    }

    private String key(UUID target, UUID sender) {
        return target + ":" + sender;
    }

    public record PendingSelect(UUID targetId, String targetName) {
    }
}
