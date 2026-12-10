package ro.blazemc.duels.rank;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RankDisplayService {
    private final DuelsPlugin plugin;
    private final Map<UUID, UUID> holograms = new ConcurrentHashMap<>();
    private final boolean tabPresent;

    public RankDisplayService(DuelsPlugin plugin) {
        this.plugin = plugin;
        this.tabPresent = Bukkit.getPluginManager().getPlugin("TAB") != null
                || Bukkit.getPluginManager().getPlugin("tab") != null;
        if (tabPresent) {
            plugin.getLogger().info("TAB detectat. Rank-ul deasupra capului foloseste TextDisplay, fara echipe scoreboard. Configureaza TAB cu %duels_rank_display%.");
        }
    }

    public boolean tabPresent() {
        return tabPresent;
    }

    public void refresh(Player player) {
        if (player == null || !player.isOnline() || !plugin.settings().rankNametagEnabled()) {
            return;
        }
        remove(player.getUniqueId());
        PlayerStats stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        RankDefinition rank = plugin.ranks().assigned(stats);
        Location location = player.getLocation().clone().add(0, 2.15, 0);
        TextDisplay display = player.getWorld().spawn(location, TextDisplay.class, entity -> {
            entity.text(line(rank));
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setSeeThrough(true);
            entity.setShadowed(true);
            entity.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setTransformation(new Transformation(
                    new Vector3f(0f, 0.35f, 0f),
                    new Quaternionf(),
                    new Vector3f(1.05f, 1.05f, 1.05f),
                    new Quaternionf()
            ));
            entity.setInterpolationDuration(0);
        });
        player.addPassenger(display);
        player.hideEntity(plugin, display);
        holograms.put(player.getUniqueId(), display.getUniqueId());
    }

    public void refreshAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    public void remove(UUID uuid) {
        UUID entityId = holograms.remove(uuid);
        if (entityId == null) {
            return;
        }
        org.bukkit.entity.Entity entity = Bukkit.getEntity(entityId);
        if (entity != null) {
            entity.remove();
        }
    }

    public void shutdown() {
        for (UUID uuid : new java.util.ArrayList<>(holograms.keySet())) {
            remove(uuid);
        }
    }

    public Component line(RankDefinition rank) {
        String prefix = rank.prefix() == null || rank.prefix().isBlank() ? rank.displayName() : rank.prefix();
        return Text.parse(prefix);
    }

    public String tabConfigHint() {
        return """
                TAB (daca este instalat) — adauga in config TAB:
                Header / nametag prefix:
                  %duels_rank_display%
                PlaceholderAPI:
                  %duels_rank% %duels_rank_display% %duels_elo%
                DUELS nu suprascrie scoreboard-ul TAB. Rank-ul deasupra capului este un TextDisplay.
                """;
    }
}
