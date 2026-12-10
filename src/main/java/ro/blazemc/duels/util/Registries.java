package ro.blazemc.duels.util;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class Registries {
    private Registries() {
    }

    public static @Nullable NamespacedKey key(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        NamespacedKey parsed = NamespacedKey.fromString(normalized.contains(":") ? normalized : "minecraft:" + normalized);
        return parsed;
    }

    public static @Nullable Enchantment enchantment(String raw) {
        NamespacedKey namespacedKey = key(raw);
        if (namespacedKey == null) {
            return null;
        }
        return Registry.ENCHANTMENT.get(namespacedKey);
    }

    public static @Nullable PotionEffectType effect(String raw) {
        NamespacedKey namespacedKey = key(raw);
        if (namespacedKey == null) {
            return null;
        }
        return Registry.EFFECT.get(namespacedKey);
    }

    public static @Nullable PotionType potion(String raw) {
        NamespacedKey namespacedKey = key(raw);
        if (namespacedKey == null) {
            return null;
        }
        try {
            return Registry.POTION.get(namespacedKey);
        } catch (Throwable ignored) {
            try {
                return PotionType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
    }
}
