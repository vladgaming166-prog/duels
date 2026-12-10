package ro.blazemc.duels.util;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import ro.blazemc.duels.DuelsPlugin;

public final class Sounds {
    private Sounds() {
    }

    public static void play(Player player, String configuredKey) {
        if (player == null || configuredKey == null || configuredKey.isBlank()) {
            return;
        }
        if (!DuelsPlugin.get().settings().soundsEnabled()) {
            return;
        }
        String namespaced = configuredKey.contains(":")
                ? configuredKey
                : "minecraft:" + configuredKey.toLowerCase().replace('_', '.');
        try {
            player.playSound(Sound.sound(Key.key(namespaced), Sound.Source.PLAYER, 1.0f, 1.0f));
        } catch (Exception ignored) {
            // invalid key in config should never crash a match
        }
    }

    public static void guiClick(Player player) {
        play(player, DuelsPlugin.get().settings().sound("gui-click"));
    }

    public static void guiOpen(Player player) {
        play(player, DuelsPlugin.get().settings().sound("gui-open"));
    }

    public static void error(Player player) {
        play(player, DuelsPlugin.get().settings().sound("error"));
    }
}
