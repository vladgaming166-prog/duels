package ro.blazemc.duels.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Serializes complete ItemStacks (NBT/components via Paper bytes) while also
 * supporting a human-readable YAML format for default kits.
 */
public final class ItemSerializer {
    private ItemSerializer() {
    }

    public static @NotNull ItemStack[] fromBytes(@Nullable String base64, int size) {
        ItemStack[] empty = new ItemStack[size];
        if (base64 == null || base64.isBlank()) {
            return empty;
        }
        try {
            ItemStack[] decoded = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(base64));
            ItemStack[] result = new ItemStack[size];
            System.arraycopy(decoded, 0, result, 0, Math.min(size, decoded.length));
            return result;
        } catch (Exception ex) {
            return empty;
        }
    }

    public static @NotNull String toBytes(@Nullable ItemStack[] items) {
        if (items == null) {
            return "";
        }
        List<ItemStack> list = new ArrayList<>(items.length);
        for (ItemStack item : items) {
            list.add(item == null ? ItemStack.empty() : item);
        }
        return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(list));
    }

    public static @NotNull String toBytes(@Nullable ItemStack item) {
        if (item == null || item.isEmpty()) {
            return "";
        }
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public static @Nullable ItemStack fromSingleBytes(@Nullable String base64) {
        if (base64 == null || base64.isBlank()) {
            return null;
        }
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(base64));
        } catch (Exception ex) {
            return null;
        }
    }

    public static @Nullable ItemStack read(@Nullable ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        String bytes = section.getString("bytes");
        if (bytes != null && !bytes.isBlank()) {
            ItemStack fromBytes = fromSingleBytes(bytes);
            if (fromBytes != null && !fromBytes.isEmpty()) {
                return fromBytes;
            }
        }
        String materialName = section.getString("material");
        if (materialName == null || materialName.isBlank()) {
            return null;
        }
        Material material = Material.matchMaterial(materialName);
        if (material == null || material.isAir()) {
            return null;
        }
        ItemStack item = new ItemStack(material, Math.max(1, section.getInt("amount", 1)));
        item.editMeta(meta -> applyMeta(meta, section, item));
        return item;
    }

    public static void write(ConfigurationSection section, @Nullable ItemStack item) {
        if (section == null) {
            return;
        }
        if (item == null || item.isEmpty()) {
            section.set("material", null);
            section.set("bytes", null);
            return;
        }
        section.set("material", item.getType().name());
        section.set("amount", item.getAmount());
        section.set("bytes", toBytes(item));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        if (meta.hasDisplayName()) {
            section.set("name", Text.MINI.serialize(meta.displayName()));
        }
        if (meta.hasLore() && meta.lore() != null) {
            List<String> lore = new ArrayList<>();
            for (Component line : meta.lore()) {
                lore.add(Text.MINI.serialize(line));
            }
            section.set("lore", lore);
        }
        if (!item.getEnchantments().isEmpty()) {
            for (Map.Entry<Enchantment, Integer> entry : item.getEnchantments().entrySet()) {
                section.set("enchantments." + entry.getKey().getKey().value(), entry.getValue());
            }
        }
        if (meta.isUnbreakable()) {
            section.set("unbreakable", true);
        }
        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        if (cmd != null && !cmd.getFloats().isEmpty()) {
            section.set("custom-model-data", cmd.getFloats().getFirst().intValue());
        }
    }

    private static void applyMeta(ItemMeta meta, ConfigurationSection section, ItemStack item) {
        String name = section.getString("name");
        if (name != null && !name.isBlank()) {
            meta.displayName(Text.parse(name));
        }
        List<String> lore = section.getStringList("lore");
        if (!lore.isEmpty()) {
            List<Component> parsed = new ArrayList<>();
            for (String line : lore) {
                parsed.add(Text.parse(line));
            }
            meta.lore(parsed);
        }
        if (section.getBoolean("unbreakable")) {
            meta.setUnbreakable(true);
        }
        int cmd = section.getInt("custom-model-data", 0);
        if (cmd > 0) {
            CustomModelDataComponent component = meta.getCustomModelDataComponent();
            component.setFloats(List.of((float) cmd));
            meta.setCustomModelDataComponent(component);
        }
        ConfigurationSection enchants = section.getConfigurationSection("enchantments");
        if (enchants != null) {
            for (String key : enchants.getKeys(false)) {
                Enchantment enchantment = Registries.enchantment(key);
                if (enchantment != null) {
                    meta.addEnchant(enchantment, enchants.getInt(key), true);
                }
            }
        }
        for (String flagName : section.getStringList("item-flags")) {
            try {
                meta.addItemFlags(ItemFlag.valueOf(flagName.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (meta instanceof PotionMeta potionMeta) {
            String potion = section.getString("potion");
            if (potion != null) {
                PotionType type = Registries.potion(potion);
                if (type != null) {
                    potionMeta.setBasePotionType(type);
                }
            }
            if (section.contains("color")) {
                potionMeta.setColor(Color.fromRGB(section.getInt("color")));
            }
            ConfigurationSection customEffects = section.getConfigurationSection("custom-effects");
            if (customEffects != null) {
                for (String id : customEffects.getKeys(false)) {
                    ConfigurationSection effectSection = customEffects.getConfigurationSection(id);
                    if (effectSection == null) {
                        continue;
                    }
                    PotionEffectType type = Registries.effect(effectSection.getString("type", id));
                    if (type == null) {
                        continue;
                    }
                    potionMeta.addCustomEffect(new PotionEffect(
                            type,
                            effectSection.getInt("duration", 200),
                            effectSection.getInt("amplifier", 0),
                            effectSection.getBoolean("ambient", false),
                            effectSection.getBoolean("particles", true),
                            effectSection.getBoolean("icon", true)
                    ), true);
                }
            }
        }
        if (meta instanceof SkullMeta skullMeta) {
            String skull = section.getString("skull");
            if (skull != null && !skull.isBlank() && !"self".equalsIgnoreCase(skull) && !"target".equalsIgnoreCase(skull)) {
                try {
                    skullMeta.setOwningPlayer(org.bukkit.Bukkit.getOfflinePlayer(java.util.UUID.fromString(skull)));
                } catch (IllegalArgumentException ex) {
                    skullMeta.setOwningPlayer(org.bukkit.Bukkit.getOfflinePlayer(skull));
                }
            }
        }
        NamespacedKey model = Registries.key(section.getString("item-model"));
        if (model != null) {
            meta.setItemModel(model);
        }
    }
}
