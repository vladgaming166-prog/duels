package ro.blazemc.duels.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ItemBuilder {
    private final ItemStack item;

    public ItemBuilder(@NotNull Material material) {
        this.item = new ItemStack(material == null ? Material.STONE : material);
    }

    public ItemBuilder(@NotNull ItemStack stack) {
        this.item = stack.clone();
    }

    public ItemBuilder amount(int amount) {
        item.setAmount(Math.max(1, amount));
        return this;
    }

    public ItemBuilder name(String mini, TagResolver... resolvers) {
        item.editMeta(meta -> meta.displayName(Text.parse(mini, resolvers)));
        return this;
    }

    public ItemBuilder lore(List<String> lines, TagResolver... resolvers) {
        item.editMeta(meta -> {
            List<Component> lore = new ArrayList<>();
            for (String line : lines) {
                lore.add(Text.parse(line, resolvers));
            }
            meta.lore(lore);
        });
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        if (!glow) {
            return this;
        }
        item.editMeta(meta -> {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        });
        return this;
    }

    public ItemBuilder hideAttributes() {
        item.editMeta(meta -> meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS));
        return this;
    }

    public ItemBuilder color(String hex) {
        if (hex == null || hex.isBlank()) {
            return this;
        }
        String cleaned = hex.startsWith("#") ? hex.substring(1) : hex;
        if (cleaned.length() != 6) {
            return this;
        }
        try {
            int rgb = Integer.parseInt(cleaned, 16);
            org.bukkit.Color color = org.bukkit.Color.fromRGB(rgb);
            item.editMeta(meta -> {
                if (meta instanceof org.bukkit.inventory.meta.LeatherArmorMeta leather) {
                    leather.setColor(color);
                }
            });
        } catch (NumberFormatException ignored) {
        }
        return this;
    }

    public ItemBuilder customModelData(int data) {
        if (data <= 0) {
            return this;
        }
        item.editMeta(meta -> {
            CustomModelDataComponent component = meta.getCustomModelDataComponent();
            component.setFloats(List.of((float) data));
            meta.setCustomModelDataComponent(component);
        });
        return this;
    }

    public ItemBuilder skull(Player viewer, String mode, UUID targetId, String targetName) {
        if (item.getType() != Material.PLAYER_HEAD) {
            return this;
        }
        item.editMeta(SkullMeta.class, meta -> {
            OfflinePlayer owner = viewer;
            if ("target".equalsIgnoreCase(mode) && targetId != null) {
                owner = Bukkit.getOfflinePlayer(targetId);
            } else if (mode != null && !mode.isBlank() && !"self".equalsIgnoreCase(mode)) {
                try {
                    owner = Bukkit.getOfflinePlayer(UUID.fromString(mode));
                } catch (IllegalArgumentException ex) {
                    owner = Bukkit.getOfflinePlayer(mode);
                }
            }
            if (owner != null) {
                meta.setOwningPlayer(owner);
                try {
                    meta.setPlayerProfile(Bukkit.createProfile(owner.getUniqueId(), targetName != null ? targetName : owner.getName()));
                } catch (Throwable ignored) {
                }
            }
        });
        return this;
    }

    public ItemBuilder model(String namespaced) {
        NamespacedKey key = Registries.key(namespaced);
        if (key != null) {
            item.editMeta(meta -> meta.setItemModel(key));
        }
        return this;
    }

    public ItemStack build() {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }
}
