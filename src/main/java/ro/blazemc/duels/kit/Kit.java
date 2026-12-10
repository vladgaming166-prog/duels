package ro.blazemc.duels.kit;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ro.blazemc.duels.util.ItemSerializer;
import ro.blazemc.duels.util.Registries;
import ro.blazemc.duels.util.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Kit {
    private String id;
    private String name;
    private String description = "";
    private Material icon = Material.DIAMOND_SWORD;
    private ItemStack displayItem;
    private int guiSlot = -1;
    private boolean enabled = true;
    private boolean queueEnabled = true;
    private boolean ranked = true;
    private boolean unranked = true;
    private boolean allowBlockBreak = false;
    private int countdown = 5;
    private double startingHealth = 20.0;
    private int startingHunger = 20;
    private GameMode gameMode = GameMode.SURVIVAL;
    private final List<String> allowedArenas = new ArrayList<>();
    private final Map<Integer, ItemStack> contents = new HashMap<>();
    private ItemStack helmet;
    private ItemStack chestplate;
    private ItemStack leggings;
    private ItemStack boots;
    private ItemStack offhand;
    private final List<PotionEffect> effects = new ArrayList<>();

    public static Kit fromYaml(String fallbackId, YamlConfiguration yaml) {
        Kit kit = new Kit();
        kit.id = yaml.getString("id", fallbackId).toLowerCase(Locale.ROOT);
        kit.name = yaml.getString("name", kit.id);
        kit.description = yaml.getString("description", "");
        String iconName = yaml.getString("icon", "DIAMOND_SWORD");
        Material icon = Material.matchMaterial(iconName);
        kit.icon = icon == null ? Material.DIAMOND_SWORD : icon;
        kit.guiSlot = yaml.getInt("gui-slot", -1);
        kit.enabled = yaml.getBoolean("enabled", true);
        kit.queueEnabled = yaml.getBoolean("queue-enabled", true);
        kit.ranked = yaml.getBoolean("ranked", true);
        kit.unranked = yaml.getBoolean("unranked", true);
        kit.allowBlockBreak = yaml.getBoolean("allow-block-break", false);
        kit.countdown = yaml.getInt("countdown", 5);
        kit.startingHealth = yaml.getDouble("starting-health", 20.0);
        kit.startingHunger = yaml.getInt("starting-hunger", 20);
        try {
            kit.gameMode = GameMode.valueOf(yaml.getString("game-mode", "SURVIVAL"));
        } catch (IllegalArgumentException ex) {
            kit.gameMode = GameMode.SURVIVAL;
        }
        kit.allowedArenas.addAll(yaml.getStringList("allowed-arenas"));
        ConfigurationSection contents = yaml.getConfigurationSection("contents");
        if (contents != null) {
            for (String key : contents.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(key);
                    ItemStack item = ItemSerializer.read(contents.getConfigurationSection(key));
                    if (item != null) {
                        kit.contents.put(slot, item);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        kit.helmet = ItemSerializer.read(yaml.getConfigurationSection("armor.helmet"));
        kit.chestplate = ItemSerializer.read(yaml.getConfigurationSection("armor.chestplate"));
        kit.leggings = ItemSerializer.read(yaml.getConfigurationSection("armor.leggings"));
        kit.boots = ItemSerializer.read(yaml.getConfigurationSection("armor.boots"));
        kit.offhand = ItemSerializer.read(yaml.getConfigurationSection("offhand"));
        kit.displayItem = ItemSerializer.read(yaml.getConfigurationSection("display-item"));
        List<Map<?, ?>> effects = yaml.getMapList("potion-effects");
        for (Map<?, ?> map : effects) {
            Object typeName = map.get("type");
            if (typeName == null) {
                continue;
            }
            PotionEffectType type = Registries.effect(String.valueOf(typeName));
            if (type == null) {
                continue;
            }
            int duration = asInt(map.get("duration"), 20 * 60 * 60 * 8);
            int amplifier = asInt(map.get("amplifier"), 0);
            boolean ambient = asBoolean(map.get("ambient"), false);
            boolean particles = asBoolean(map.get("particles"), false);
            boolean iconEffect = asBoolean(map.get("icon"), false);
            kit.effects.add(new PotionEffect(type, duration, amplifier, ambient, particles, iconEffect));
        }
        return kit;
    }

    public void save(YamlConfiguration yaml) {
        yaml.set("id", id);
        yaml.set("name", name);
        yaml.set("description", description);
        yaml.set("icon", icon.name());
        yaml.set("gui-slot", guiSlot);
        yaml.set("enabled", enabled);
        yaml.set("queue-enabled", queueEnabled);
        yaml.set("ranked", ranked);
        yaml.set("unranked", unranked);
        yaml.set("allow-block-break", allowBlockBreak);
        yaml.set("countdown", countdown);
        yaml.set("starting-health", startingHealth);
        yaml.set("starting-hunger", startingHunger);
        yaml.set("game-mode", gameMode.name());
        yaml.set("allowed-arenas", allowedArenas);
        yaml.set("contents", null);
        for (Map.Entry<Integer, ItemStack> entry : contents.entrySet()) {
            ItemSerializer.write(yaml.createSection("contents." + entry.getKey()), entry.getValue());
        }
        ItemSerializer.write(yaml.createSection("armor.helmet"), helmet);
        ItemSerializer.write(yaml.createSection("armor.chestplate"), chestplate);
        ItemSerializer.write(yaml.createSection("armor.leggings"), leggings);
        ItemSerializer.write(yaml.createSection("armor.boots"), boots);
        ItemSerializer.write(yaml.createSection("offhand"), offhand);
        if (displayItem != null) {
            ItemSerializer.write(yaml.createSection("display-item"), displayItem);
        }
        List<Map<String, Object>> effectMaps = new ArrayList<>();
        for (PotionEffect effect : effects) {
            Map<String, Object> map = new HashMap<>();
            map.put("type", effect.getType().getKey().value());
            map.put("duration", effect.getDuration());
            map.put("amplifier", effect.getAmplifier());
            map.put("ambient", effect.isAmbient());
            map.put("particles", effect.hasParticles());
            map.put("icon", effect.hasIcon());
            effectMaps.add(map);
        }
        yaml.set("potion-effects", effectMaps);
    }

    public void captureFrom(Player player) {
        PlayerInventory inventory = player.getInventory();
        contents.clear();
        ItemStack[] storage = inventory.getStorageContents();
        for (int i = 0; i < storage.length; i++) {
            if (storage[i] != null && !storage[i].isEmpty()) {
                contents.put(i, storage[i].clone());
            }
        }
        ItemStack[] armor = inventory.getArmorContents();
        boots = cloneOrNull(armor, 0);
        leggings = cloneOrNull(armor, 1);
        chestplate = cloneOrNull(armor, 2);
        helmet = cloneOrNull(armor, 3);
        offhand = inventory.getItemInOffHand() == null || inventory.getItemInOffHand().isEmpty()
                ? null : inventory.getItemInOffHand().clone();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held != null && !held.isEmpty()) {
            icon = held.getType();
            displayItem = held.clone();
        }
        effects.clear();
        effects.addAll(player.getActivePotionEffects());
    }

    public void apply(Player player) {
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        player.setItemOnCursor(ItemStack.empty());
        ItemStack[] storage = new ItemStack[36];
        for (Map.Entry<Integer, ItemStack> entry : contents.entrySet()) {
            if (entry.getKey() >= 0 && entry.getKey() < storage.length && entry.getValue() != null) {
                storage[entry.getKey()] = entry.getValue().clone();
            }
        }
        inventory.setStorageContents(storage);
        inventory.setArmorContents(new ItemStack[]{
                clone(boots),
                clone(leggings),
                clone(chestplate),
                clone(helmet)
        });
        inventory.setItemInOffHand(clone(offhand) == null ? ItemStack.empty() : clone(offhand));
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        double health = startingHealth <= 0 ? 20.0 : startingHealth;
        if (max != null && max.getBaseValue() < health) {
            max.setBaseValue(health);
        }
        player.setHealth(Math.min(player.getMaxHealth(), health));
        player.setFoodLevel(Math.max(0, Math.min(20, startingHunger)));
        player.setSaturation(5f);
        player.setExhaustion(0f);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.setGameMode(gameMode);
        player.setAllowFlight(false);
        player.setFlying(false);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        for (PotionEffect effect : effects) {
            player.addPotionEffect(effect);
        }
        player.updateInventory();
    }

    public void applyPreview(org.bukkit.inventory.Inventory inventory) {
        inventory.clear();
        for (Map.Entry<Integer, ItemStack> entry : contents.entrySet()) {
            if (entry.getKey() >= 0 && entry.getKey() < 36 && entry.getValue() != null) {
                inventory.setItem(entry.getKey(), entry.getValue().clone());
            }
        }
        if (helmet != null) {
            inventory.setItem(36, helmet.clone());
        }
        if (chestplate != null) {
            inventory.setItem(37, chestplate.clone());
        }
        if (leggings != null) {
            inventory.setItem(38, leggings.clone());
        }
        if (boots != null) {
            inventory.setItem(39, boots.clone());
        }
        if (offhand != null) {
            inventory.setItem(40, offhand.clone());
        }
    }

    public ItemStack iconItem() {
        if (displayItem != null && !displayItem.isEmpty()) {
            return displayItem.clone();
        }
        return new ItemStack(icon);
    }

    public String displayNamePlain() {
        return Text.plain(Text.parse(name));
    }

    public String id() {
        return id;
    }

    public void id(String id) {
        this.id = id;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
    }

    public String description() {
        return description;
    }

    public Material icon() {
        return icon;
    }

    public int guiSlot() {
        return guiSlot;
    }

    public boolean enabled() {
        return enabled;
    }

    public void enabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean queueEnabled() {
        return queueEnabled;
    }

    public void queueEnabled(boolean queueEnabled) {
        this.queueEnabled = queueEnabled;
    }

    public boolean ranked() {
        return ranked;
    }

    public void ranked(boolean ranked) {
        this.ranked = ranked;
    }

    public boolean unranked() {
        return unranked;
    }

    public void unranked(boolean unranked) {
        this.unranked = unranked;
    }

    public boolean allowBlockBreak() {
        return allowBlockBreak;
    }

    public int countdown() {
        return countdown;
    }

    public List<String> allowedArenas() {
        return allowedArenas;
    }

    public boolean allowsArena(String arenaId) {
        return allowedArenas.isEmpty() || allowedArenas.contains(arenaId);
    }

    private static ItemStack clone(ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }

    private static ItemStack cloneOrNull(ItemStack[] armor, int index) {
        if (armor == null || index >= armor.length || armor[index] == null || armor[index].isEmpty()) {
            return null;
        }
        return armor[index].clone();
    }

    private static int asInt(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value));
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private static boolean asBoolean(Object value, boolean fallback) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value != null) {
            return Boolean.parseBoolean(String.valueOf(value));
        }
        return fallback;
    }
}
