package ro.blazemc.duels.inventory;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ro.blazemc.duels.util.ItemSerializer;
import ro.blazemc.duels.util.LocationUtil;
import ro.blazemc.duels.util.Registries;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class InventorySnapshot {
    private UUID sessionId;
    private UUID playerId;
    private String playerName;
    private UUID matchId;
    private BackupState state = BackupState.CREATED;
    private String contents;
    private String armor;
    private String extra;
    private String cursor;
    private int heldSlot;
    private int level;
    private float exp;
    private int totalExperience;
    private double health;
    private double maxHealth;
    private int food;
    private float saturation;
    private float exhaustion;
    private GameMode gameMode = GameMode.SURVIVAL;
    private boolean allowFlight;
    private boolean flying;
    private double absorption;
    private int fireTicks;
    private int freezeTicks;
    private int remainingAir;
    private float fallDistance;
    private Location location;
    private final List<StoredEffect> effects = new ArrayList<>();
    private long createdAt = System.currentTimeMillis();
    private boolean restored;
    private boolean consumed;
    private boolean ownInventory;
    private boolean keepInventory = true;

    public static InventorySnapshot capture(Player player, UUID matchId) {
        InventorySnapshot snapshot = new InventorySnapshot();
        snapshot.sessionId = UUID.randomUUID();
        snapshot.playerId = player.getUniqueId();
        snapshot.playerName = player.getName();
        snapshot.matchId = matchId;
        snapshot.state = BackupState.CREATED;
        PlayerInventory inventory = player.getInventory();
        snapshot.contents = ItemSerializer.toBytes(inventory.getStorageContents());
        snapshot.armor = ItemSerializer.toBytes(inventory.getArmorContents());
        snapshot.extra = ItemSerializer.toBytes(inventory.getExtraContents());
        snapshot.cursor = ItemSerializer.toBytes(player.getItemOnCursor());
        snapshot.heldSlot = inventory.getHeldItemSlot();
        snapshot.level = player.getLevel();
        snapshot.exp = player.getExp();
        snapshot.totalExperience = player.getTotalExperience();
        snapshot.health = player.getHealth();
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        snapshot.maxHealth = max == null ? 20.0 : max.getBaseValue();
        snapshot.food = player.getFoodLevel();
        snapshot.saturation = player.getSaturation();
        snapshot.exhaustion = player.getExhaustion();
        snapshot.gameMode = player.getGameMode();
        snapshot.allowFlight = player.getAllowFlight();
        snapshot.flying = player.isFlying();
        snapshot.absorption = player.getAbsorptionAmount();
        snapshot.fireTicks = player.getFireTicks();
        snapshot.freezeTicks = player.getFreezeTicks();
        snapshot.remainingAir = player.getRemainingAir();
        snapshot.fallDistance = player.getFallDistance();
        snapshot.location = player.getLocation().clone();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            snapshot.effects.add(StoredEffect.from(effect));
        }
        snapshot.createdAt = System.currentTimeMillis();
        return snapshot;
    }

    public void apply(Player player) {
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        player.setItemOnCursor(ItemStack.empty());
        inventory.setStorageContents(ItemSerializer.fromBytes(contents, 36));
        inventory.setArmorContents(ItemSerializer.fromBytes(armor, 4));
        ItemStack[] extraItems = ItemSerializer.fromBytes(extra, Math.max(1, inventory.getExtraContents().length));
        inventory.setExtraContents(extraItems);
        ItemStack cursorItem = ItemSerializer.fromSingleBytes(cursor);
        player.setItemOnCursor(cursorItem == null ? ItemStack.empty() : cursorItem);
        inventory.setHeldItemSlot(Math.max(0, Math.min(8, heldSlot)));

        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) {
            max.setBaseValue(maxHealth <= 0 ? 20.0 : maxHealth);
        }
        player.setHealth(Math.max(0.5, Math.min(player.getMaxHealth(), health <= 0 ? player.getMaxHealth() : health)));
        player.setFoodLevel(food);
        player.setSaturation(saturation);
        player.setExhaustion(exhaustion);
        player.setLevel(level);
        player.setExp(exp);
        player.setTotalExperience(totalExperience);
        player.setGameMode(gameMode == null ? GameMode.SURVIVAL : gameMode);
        player.setAllowFlight(allowFlight);
        player.setFlying(allowFlight && flying);
        player.setAbsorptionAmount(Math.max(0.0, absorption));
        player.setFireTicks(Math.max(0, fireTicks));
        player.setFreezeTicks(Math.max(0, freezeTicks));
        player.setRemainingAir(remainingAir);
        player.setFallDistance(0f);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        for (StoredEffect stored : effects) {
            PotionEffect effect = stored.toEffect();
            if (effect != null) {
                player.addPotionEffect(effect);
            }
        }
    }

    public void write(YamlConfiguration yaml) {
        yaml.set("session-id", sessionId.toString());
        yaml.set("player-id", playerId.toString());
        yaml.set("player-name", playerName);
        yaml.set("match-id", matchId == null ? null : matchId.toString());
        yaml.set("state", state.name());
        yaml.set("contents", contents);
        yaml.set("armor", armor);
        yaml.set("extra", extra);
        yaml.set("cursor", cursor);
        yaml.set("held-slot", heldSlot);
        yaml.set("level", level);
        yaml.set("exp", exp);
        yaml.set("total-experience", totalExperience);
        yaml.set("health", health);
        yaml.set("max-health", maxHealth);
        yaml.set("food", food);
        yaml.set("saturation", saturation);
        yaml.set("exhaustion", exhaustion);
        yaml.set("game-mode", gameMode.name());
        yaml.set("allow-flight", allowFlight);
        yaml.set("flying", flying);
        yaml.set("absorption", absorption);
        yaml.set("fire-ticks", fireTicks);
        yaml.set("freeze-ticks", freezeTicks);
        yaml.set("remaining-air", remainingAir);
        yaml.set("fall-distance", fallDistance);
        yaml.set("created-at", createdAt);
        yaml.set("restored", restored);
        yaml.set("consumed", consumed);
        yaml.set("own-inventory", ownInventory);
        yaml.set("keep-inventory", keepInventory);
        if (location != null) {
            LocationUtil.save(yaml.createSection("location"), location);
        }
        List<String> serializedEffects = new ArrayList<>();
        int index = 0;
        for (StoredEffect effect : effects) {
            yaml.set("effects." + index + ".type", effect.type);
            yaml.set("effects." + index + ".duration", effect.duration);
            yaml.set("effects." + index + ".amplifier", effect.amplifier);
            yaml.set("effects." + index + ".ambient", effect.ambient);
            yaml.set("effects." + index + ".particles", effect.particles);
            yaml.set("effects." + index + ".icon", effect.icon);
            serializedEffects.add(effect.type);
            index++;
        }
        yaml.set("effect-types", serializedEffects);
    }

    public static InventorySnapshot read(YamlConfiguration yaml) {
        InventorySnapshot snapshot = new InventorySnapshot();
        snapshot.sessionId = UUID.fromString(yaml.getString("session-id"));
        snapshot.playerId = UUID.fromString(yaml.getString("player-id"));
        snapshot.playerName = yaml.getString("player-name");
        String match = yaml.getString("match-id");
        snapshot.matchId = match == null || match.isBlank() ? null : UUID.fromString(match);
        snapshot.state = BackupState.valueOf(yaml.getString("state", "CREATED"));
        snapshot.contents = yaml.getString("contents", "");
        snapshot.armor = yaml.getString("armor", "");
        snapshot.extra = yaml.getString("extra", "");
        snapshot.cursor = yaml.getString("cursor", "");
        snapshot.heldSlot = yaml.getInt("held-slot");
        snapshot.level = yaml.getInt("level");
        snapshot.exp = (float) yaml.getDouble("exp");
        snapshot.totalExperience = yaml.getInt("total-experience");
        snapshot.health = yaml.getDouble("health", 20.0);
        snapshot.maxHealth = yaml.getDouble("max-health", 20.0);
        snapshot.food = yaml.getInt("food", 20);
        snapshot.saturation = (float) yaml.getDouble("saturation");
        snapshot.exhaustion = (float) yaml.getDouble("exhaustion");
        try {
            snapshot.gameMode = GameMode.valueOf(yaml.getString("game-mode", "SURVIVAL"));
        } catch (IllegalArgumentException ex) {
            snapshot.gameMode = GameMode.SURVIVAL;
        }
        snapshot.allowFlight = yaml.getBoolean("allow-flight");
        snapshot.flying = yaml.getBoolean("flying");
        snapshot.absorption = yaml.getDouble("absorption");
        snapshot.fireTicks = yaml.getInt("fire-ticks");
        snapshot.freezeTicks = yaml.getInt("freeze-ticks");
        snapshot.remainingAir = yaml.getInt("remaining-air", 300);
        snapshot.fallDistance = (float) yaml.getDouble("fall-distance");
        snapshot.createdAt = yaml.getLong("created-at", System.currentTimeMillis());
        snapshot.restored = yaml.getBoolean("restored");
        snapshot.consumed = yaml.getBoolean("consumed");
        snapshot.ownInventory = yaml.getBoolean("own-inventory");
        snapshot.keepInventory = yaml.getBoolean("keep-inventory", true);
        if (snapshot.consumed && snapshot.state != BackupState.CONSUMED) {
            snapshot.state = BackupState.CONSUMED;
        }
        snapshot.location = LocationUtil.read(yaml.getConfigurationSection("location"));
        if (yaml.isConfigurationSection("effects")) {
            for (String key : yaml.getConfigurationSection("effects").getKeys(false)) {
                snapshot.effects.add(new StoredEffect(
                        yaml.getString("effects." + key + ".type"),
                        yaml.getInt("effects." + key + ".duration"),
                        yaml.getInt("effects." + key + ".amplifier"),
                        yaml.getBoolean("effects." + key + ".ambient"),
                        yaml.getBoolean("effects." + key + ".particles", true),
                        yaml.getBoolean("effects." + key + ".icon", true)
                ));
            }
        }
        if (snapshot.location == null && yaml.isConfigurationSection("location")) {
            String world = yaml.getString("location.world");
            if (world != null && Bukkit.getWorld(world) == null) {
                snapshot.location = null;
            }
        }
        return snapshot;
    }

    public UUID sessionId() {
        return sessionId;
    }

    public UUID playerId() {
        return playerId;
    }

    public String playerName() {
        return playerName;
    }

    public BackupState state() {
        return state;
    }

    public void state(BackupState state) {
        this.state = state;
    }

    public Location location() {
        return location;
    }

    public boolean restored() {
        return restored || state == BackupState.RESTORED;
    }

    public void markRestored() {
        this.restored = true;
        this.state = BackupState.RESTORED;
    }

    public boolean consumed() {
        return consumed || state == BackupState.CONSUMED;
    }

    public void markConsumed() {
        this.consumed = true;
        this.state = BackupState.CONSUMED;
    }

    public boolean ownInventory() {
        return ownInventory;
    }

    public void ownInventory(boolean ownInventory) {
        this.ownInventory = ownInventory;
    }

    public boolean keepInventory() {
        return keepInventory;
    }

    public void keepInventory(boolean keepInventory) {
        this.keepInventory = keepInventory;
    }

    public long createdAt() {
        return createdAt;
    }

    public UUID matchId() {
        return matchId;
    }

    public record StoredEffect(String type, int duration, int amplifier, boolean ambient, boolean particles, boolean icon) {
        static StoredEffect from(PotionEffect effect) {
            return new StoredEffect(
                    effect.getType().getKey().value(),
                    effect.getDuration(),
                    effect.getAmplifier(),
                    effect.isAmbient(),
                    effect.hasParticles(),
                    effect.hasIcon()
            );
        }

        PotionEffect toEffect() {
            PotionEffectType effectType = Registries.effect(type);
            if (effectType == null) {
                effectType = PotionEffectType.getByName(type == null ? "" : type.toUpperCase(Locale.ROOT));
            }
            if (effectType == null) {
                return null;
            }
            return new PotionEffect(effectType, duration, amplifier, ambient, particles, icon);
        }
    }

    public Collection<StoredEffect> effects() {
        return effects;
    }
}
