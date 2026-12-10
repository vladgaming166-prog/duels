package ro.blazemc.duels.gui;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ro.blazemc.duels.DuelsPlugin;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.config.Messages;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.match.Match;
import ro.blazemc.duels.statistics.MatchRecord;
import ro.blazemc.duels.statistics.PlayerStats;
import ro.blazemc.duels.util.ItemBuilder;
import ro.blazemc.duels.util.Sounds;
import ro.blazemc.duels.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class GuiManager {
    private final DuelsPlugin plugin;

    public GuiManager(DuelsPlugin plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player) {
        openConfigured(player, "main", "", statsResolvers(player, player));
    }

    public void openRanked(Player player) {
        var stats = plugin.stats().cachedOrDefault(player.getUniqueId(), player.getName());
        var rank = plugin.ranks().assigned(stats);
        var next = plugin.ranks().next(rank);
        openConfigured(player, "ranked", "",
                Placeholder.unparsed("player", player.getName()),
                Placeholder.unparsed("rank", rank.tier().name()),
                Placeholder.unparsed("rank_display", rank.displayName()),
                Placeholder.unparsed("elo", String.valueOf(stats.elo())),
                Placeholder.unparsed("next_rank", next.tier() == rank.tier() ? "-" : next.tier().name()),
                Placeholder.unparsed("next_elo", String.valueOf(next.minimumElo())),
                Placeholder.unparsed("progress", plugin.ranks().progressBar(stats.elo())),
                Placeholder.unparsed("wins", String.valueOf(stats.wins())),
                Placeholder.unparsed("losses", String.valueOf(stats.losses())),
                Placeholder.unparsed("winrate", String.format(java.util.Locale.US, "%.1f", stats.winRate())),
                Placeholder.unparsed("streak", String.valueOf(stats.streak())),
                Placeholder.unparsed("season", plugin.ranks().seasonName()));
    }

    public void openSimple(Player player) {
        FileConfiguration yaml = plugin.configs().menu("simple");
        if (yaml == null) {
            player.sendMessage(Text.parse("<red>Meniu lipsa: simple"));
            return;
        }
        boolean keep = plugin.preferences().keepInventory(player.getUniqueId());
        MenuHolder holder = new MenuHolder("simple", player.getUniqueId());
        Inventory inventory = createBase(player, yaml, holder,
                Placeholder.unparsed("keep_state", keep ? "ON" : "OFF"),
                Placeholder.unparsed("keep_color", keep ? "#00FF88" : "#FF4B5C"));
        ConfigurationSection keepSection = yaml.getConfigurationSection(keep ? "keep-on" : "keep-off");
        int keepSlot = yaml.getInt("keep-slot", yaml.getInt("items.keep.slot", 22));
        if (keepSection != null && keepSlot >= 0 && keepSlot < inventory.getSize()) {
            inventory.setItem(keepSlot, buildItem(player, keepSection,
                    Placeholder.unparsed("keep_state", keep ? "ON" : "OFF")));
            holder.action(keepSlot, "simple-keep");
        }
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openRegions(Player player) {
        MenuHolder holder = new MenuHolder("regions", player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, 54, Text.parse("<gradient:#00FF88:#00AA55><bold>REGIUNI DUELS</bold></gradient>"));
        holder.inventory(inventory);
        fill(inventory);
        border(inventory);
        int slot = 10;
        for (var region : plugin.regions().all()) {
            if (slot >= 44) {
                break;
            }
            inventory.setItem(slot, new ItemBuilder(region.pvpEnabled() ? Material.LIME_CONCRETE : Material.RED_CONCRETE)
                    .name("<white>" + region.name())
                    .lore(List.of(
                            "<gray>ID: <white>" + region.id(),
                            "<gray>Lume: <white>" + region.worldName(),
                            "<gray>PvP: <white>" + (region.pvpEnabled() ? "ON" : "OFF"),
                            "<gray>Arena: <white>" + (region.linkedArena() == null ? "-" : region.linkedArena())
                    ))
                    .hideAttributes()
                    .build());
            slot++;
            if ((slot + 1) % 9 == 0) {
                slot += 2;
            }
        }
        inventory.setItem(49, new ItemBuilder(Material.ARROW).name("<gray>Inapoi").hideAttributes().build());
        holder.action(49, "open:admin");
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openQueue(Player player, boolean ranked) {
        FileConfiguration yaml = plugin.configs().menu("queue");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("queue", player.getUniqueId());
        holder.context(ranked ? "ranked" : "unranked");
        Inventory inventory = createBase(player, yaml, holder, List.of(
                Placeholder.unparsed("queue_mode", ranked ? "Ranked" : "Unranked")
        ).toArray(TagResolver[]::new));
        placeKits(player, inventory, holder, yaml, plugin.kits().queueable(ranked), ranked ? "queue-ranked" : "queue-unranked");
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openKits(Player player, String context) {
        FileConfiguration yaml = plugin.configs().menu("kits");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("kits", player.getUniqueId());
        holder.context(context == null ? "browse" : context);
        Inventory inventory = createBase(player, yaml, holder);
        String actionPrefix = switch (holder.context()) {
            case "challenge" -> "challenge-kit";
            case "editor" -> "edit-kit";
            default -> "kit";
        };
        placeKits(player, inventory, holder, yaml, plugin.kits().enabled(), actionPrefix);
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openStats(Player player, Player target) {
        FileConfiguration yaml = plugin.configs().menu("stats");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("stats", player.getUniqueId());
        holder.context(target.getUniqueId().toString());
        Inventory inventory = createBase(player, yaml, holder, statsResolvers(player, target));
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openLeaderboard(Player player, String type) {
        FileConfiguration yaml = plugin.configs().menu("leaderboard");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("leaderboard", player.getUniqueId());
        holder.context(type == null ? "elo" : type);
        Inventory inventory = createBase(player, yaml, holder);
        List<Integer> slots = yaml.getIntegerList("list-slots");
        List<PlayerStats> list = switch (holder.context()) {
            case "wins" -> plugin.stats().topWins();
            case "streak" -> plugin.stats().topStreak();
            case "winrate" -> plugin.stats().topWinrate();
            default -> plugin.stats().topElo();
        };
        int rank = 1;
        for (int i = 0; i < slots.size() && i < list.size(); i++) {
            PlayerStats stats = list.get(i);
            int slot = slots.get(i);
            inventory.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skull(player, stats.uuid().toString(), stats.uuid(), stats.name())
                    .name("<gradient:#FFD54A:#FF9800><bold>#" + rank + "</bold></gradient> <white>" + stats.name())
                    .lore(List.of(
                            "<gray>Elo: <white>" + stats.elo(),
                            "<gray>Victorii: <white>" + stats.wins(),
                            "<gray>Winrate: <white>" + String.format(Locale.US, "%.1f", stats.winRate()) + "%",
                            "<gray>Streak: <white>" + stats.bestStreak()
                    ))
                    .hideAttributes()
                    .build());
            holder.action(slot, "stats:" + stats.uuid());
            rank++;
        }
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openMatches(Player player) {
        FileConfiguration yaml = plugin.configs().menu("matches");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("matches", player.getUniqueId());
        Inventory inventory = createBase(player, yaml, holder);
        List<Integer> slots = yaml.getIntegerList("list-slots");
        int index = 0;
        for (Match match : plugin.matches().active()) {
            if (index >= slots.size()) {
                break;
            }
            int slot = slots.get(index++);
            inventory.setItem(slot, new ItemBuilder(Material.IRON_SWORD)
                    .name("<white>" + match.playerOneName() + " <dark_gray>vs</dark_gray> <white>" + match.playerTwoName())
                    .lore(List.of(
                            "<gray>Kit: <aqua>" + (match.kit() == null ? "Inventar propriu" : match.kit().displayNamePlain()),
                            "<gray>Coada: <white>" + (match.ranked() ? "RANKED" : "UNRANKED"),
                            "<gray>Arena: <white>" + match.arena().name(),
                            "<gray>Timp: <white>" + match.remainingSeconds() + "s",
                            "",
                            "<green>Click pentru spectate"
                    ))
                    .hideAttributes()
                    .build());
            holder.action(slot, "spectate:" + match.playerOneName());
        }
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openRecent(Player player) {
        FileConfiguration yaml = plugin.configs().menu("recent");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("recent", player.getUniqueId());
        Inventory inventory = createBase(player, yaml, holder);
        List<Integer> slots = yaml.getIntegerList("list-slots");
        List<MatchRecord> records = plugin.stats().recent(player.getUniqueId(), Math.min(slots.size(), plugin.settings().historyLimit()));
        int index = 0;
        for (MatchRecord record : records) {
            if (index >= slots.size()) {
                break;
            }
            boolean win = player.getUniqueId().equals(record.winner());
            boolean draw = record.winner() == null;
            String result = draw ? "<gray>EGAL" : (win ? "<green>VICTORIE" : "<red>INFRANGERE");
            String opponent = player.getUniqueId().equals(record.winner()) ? record.loserName() : record.winnerName();
            int slot = slots.get(index++);
            inventory.setItem(slot, new ItemBuilder(win ? Material.LIME_BANNER : (draw ? Material.LIGHT_GRAY_BANNER : Material.RED_BANNER))
                    .name(result + " <dark_gray>•</dark_gray> <white>" + opponent)
                    .lore(List.of(
                            "<gray>Kit: <aqua>" + record.kit(),
                            "<gray>Ranked: <white>" + (record.ranked() ? "Da" : "Nu"),
                            "<gray>Elo: <white>" + (win ? record.winnerEloBefore() + " -> " + record.winnerEloAfter()
                                    : record.loserEloBefore() + " -> " + record.loserEloAfter())
                    ))
                    .hideAttributes()
                    .build());
        }
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openChallenge(Player player) {
        FileConfiguration yaml = plugin.configs().menu("challenge");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("challenge", player.getUniqueId());
        Inventory inventory = createBase(player, yaml, holder);
        List<Integer> slots = yaml.getIntegerList("list-slots");
        int index = 0;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.getUniqueId().equals(player.getUniqueId())) {
                continue;
            }
            if (index >= slots.size()) {
                break;
            }
            int slot = slots.get(index++);
            inventory.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skull(player, "target", other.getUniqueId(), other.getName())
                    .name("<white>" + plugin.hooks().displayName(other))
                    .lore(List.of(
                            "<gray>Click pentru a provoca",
                            plugin.sessions().isBusy(other.getUniqueId()) ? "<red>Ocupat" : "<green>Disponibil"
                    ))
                    .hideAttributes()
                    .build());
            holder.action(slot, "challenge-player:" + other.getName());
        }
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openAdmin(Player player) {
        openConfigured(player, "admin", "", statsResolvers(player, player));
    }

    public void openKitEditorList(Player player) {
        openKits(player, "editor");
    }

    public void openKitEditor(Player player, Kit kit) {
        FileConfiguration yaml = plugin.configs().menu("kiteditor");
        if (yaml == null) {
            return;
        }
        MenuHolder holder = new MenuHolder("kiteditor", player.getUniqueId());
        holder.context(kit.id());
        Inventory inventory = createBase(player, yaml, holder,
                Placeholder.unparsed("kit", kit.displayNamePlain()),
                Placeholder.unparsed("enabled", kit.enabled() ? "<green>Activat" : "<red>Dezactivat"),
                Placeholder.unparsed("ranked", kit.ranked() ? "<green>Da" : "<red>Nu"),
                Placeholder.unparsed("unranked", kit.unranked() ? "<green>Da" : "<red>Nu"),
                Placeholder.unparsed("queue", kit.queueEnabled() ? "<green>Da" : "<red>Nu")
        );
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openArenas(Player player) {
        MenuHolder holder = new MenuHolder("arenas", player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, 54, Text.parse("<gradient:#00FF88:#00AA55><bold>ARENE</bold></gradient>"));
        holder.inventory(inventory);
        fill(inventory);
        int slot = 10;
        for (Arena arena : plugin.arenas().all()) {
            if (slot >= 44) {
                break;
            }
            inventory.setItem(slot, new ItemBuilder(arena.ready() ? Material.LIME_CONCRETE : Material.RED_CONCRETE)
                    .name("<white>" + arena.name())
                    .lore(List.of(
                            "<gray>ID: <white>" + arena.id(),
                            "<gray>Lume: <white>" + arena.worldName(),
                            "<gray>Ocupata: <white>" + (arena.occupied() ? "Da" : "Nu"),
                            "<gray>Pregatita: <white>" + (arena.ready() ? "Da" : "Nu")
                    ))
                    .hideAttributes()
                    .build());
            slot++;
            if ((slot + 1) % 9 == 0) {
                slot += 2;
            }
        }
        inventory.setItem(49, new ItemBuilder(Material.ARROW).name("<gray>Inapoi").hideAttributes().build());
        holder.action(49, "open:admin");
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void openKitPreview(Player player, Kit kit) {
        MenuHolder holder = new MenuHolder("kitpreview", player.getUniqueId());
        holder.context(kit.id());
        Inventory inventory = Bukkit.createInventory(holder, 54, Text.parse("<gray>Preview <white>" + kit.displayNamePlain()));
        holder.inventory(inventory);
        kit.applyPreview(inventory);
        inventory.setItem(53, new ItemBuilder(Material.ARROW).name("<gray>Inapoi").hideAttributes().build());
        holder.action(53, "edit-kit:" + kit.id());
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    public void handleClick(Player player, MenuHolder holder, int slot, boolean right, boolean shift) {
        String action = holder.action(slot);
        if (action == null || action.isBlank()) {
            return;
        }
        Sounds.guiClick(player);
        execute(player, holder, action, right, shift);
    }

    public void execute(Player player, MenuHolder holder, String action, boolean right, boolean shift) {
        String[] parts = action.split(":", 3);
        String type = parts[0];
        String value = parts.length > 1 ? parts[1] : "";
        String extra = parts.length > 2 ? parts[2] : "";
        switch (type) {
            case "close" -> player.closeInventory();
            case "open" -> openNamed(player, value, extra, holder);
            case "command" -> {
                player.closeInventory();
                player.performCommand(action.substring("command:".length()));
            }
            case "queue-ranked" -> plugin.queues().join(player, plugin.kits().get(value), true);
            case "queue-unranked" -> plugin.queues().join(player, plugin.kits().get(value), false);
            case "kit" -> {
                Kit kit = plugin.kits().get(value);
                if (kit == null) {
                    return;
                }
                if (shift && player.hasPermission("duels.admin.kit")) {
                    player.closeInventory();
                    openKitEditor(player, kit);
                    return;
                }
                player.closeInventory();
                plugin.queues().join(player, kit, right);
            }
            case "challenge-player" -> {
                player.closeInventory();
                Player target = Bukkit.getPlayerExact(value);
                if (target == null) {
                    plugin.messages().send(player, "player-not-found", Messages.p("player", value));
                    return;
                }
                plugin.challenges().beginSelect(player, target);
            }
            case "challenge-kit" -> {
                Kit kit = plugin.kits().get(value);
                var pending = plugin.challenges().pending(player.getUniqueId());
                if (kit == null || pending == null) {
                    plugin.messages().send(player, "gui-need-kit");
                    return;
                }
                Player target = Bukkit.getPlayer(pending.targetId());
                player.closeInventory();
                plugin.challenges().send(player, target, kit, right && plugin.settings().challengeAllowRanked());
            }
            case "edit-kit" -> {
                Kit kit = plugin.kits().get(value);
                if (kit != null && player.hasPermission("duels.admin.kit")) {
                    openKitEditor(player, kit);
                }
            }
            case "spectate" -> {
                player.closeInventory();
                Player target = Bukkit.getPlayerExact(value);
                if (target == null) {
                    plugin.messages().send(player, "player-not-found", Messages.p("player", value));
                    return;
                }
                plugin.spectators().spectate(player, target);
            }
            case "stats" -> {
                try {
                    UUID uuid = UUID.fromString(value);
                    Player target = Bukkit.getPlayer(uuid);
                    if (target != null) {
                        openStats(player, target);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            case "leaderboard" -> openLeaderboard(player, value);
            case "kiteditor" -> handleKitEditor(player, holder, value);
            case "simple-random" -> {
                player.closeInventory();
                plugin.queues().joinRandom(player);
            }
            case "simple-own" -> {
                player.closeInventory();
                plugin.queues().joinOwnInventory(player);
            }
            case "simple-kits" -> openQueue(player, false);
            case "simple-keep" -> {
                plugin.preferences().toggleKeepInventory(player.getUniqueId());
                openSimple(player);
            }
            case "ranked-queue" -> {
                player.closeInventory();
                plugin.guis().openQueue(player, true);
            }
            case "unranked-queue" -> {
                player.closeInventory();
                plugin.guis().openQueue(player, false);
            }
            case "rematch" -> {
                player.closeInventory();
                plugin.matches().rematch(player);
            }
            case "simple-announce" -> {
                var prefs = plugin.preferences().get(player.getUniqueId());
                prefs.announceQueue(!prefs.announceQueue());
                plugin.preferences().save(prefs);
                plugin.messages().send(player, prefs.announceQueue() ? "announce-enabled" : "announce-disabled");
                openSimple(player);
            }
            default -> plugin.messages().send(player, "gui-no-action");
        }
    }

    private void handleKitEditor(Player player, MenuHolder holder, String action) {
        Kit kit = plugin.kits().get(holder.context());
        if (kit == null || !player.hasPermission("duels.admin.kit")) {
            return;
        }
        switch (action) {
            case "save-inventory" -> {
                kit.captureFrom(player);
                plugin.kits().save(kit);
                plugin.messages().send(player, "kit-saved", Messages.p("kit", kit.displayNamePlain()));
                openKitEditor(player, kit);
            }
            case "toggle-enabled" -> {
                kit.enabled(!kit.enabled());
                plugin.kits().save(kit);
                openKitEditor(player, kit);
            }
            case "toggle-ranked" -> {
                kit.ranked(!kit.ranked());
                plugin.kits().save(kit);
                openKitEditor(player, kit);
            }
            case "toggle-unranked" -> {
                kit.unranked(!kit.unranked());
                plugin.kits().save(kit);
                openKitEditor(player, kit);
            }
            case "toggle-queue" -> {
                kit.queueEnabled(!kit.queueEnabled());
                plugin.kits().save(kit);
                openKitEditor(player, kit);
            }
            case "set-icon" -> {
                kit.captureFrom(player);
                plugin.kits().save(kit);
                plugin.messages().send(player, "kit-saved", Messages.p("kit", kit.displayNamePlain()));
                openKitEditor(player, kit);
            }
            case "preview" -> openKitPreview(player, kit);
            default -> {
            }
        }
    }

    private void openNamed(Player player, String name, String extra, MenuHolder current) {
        switch (name) {
            case "main" -> openMain(player);
            case "queue" -> openQueue(player, "ranked".equalsIgnoreCase(extra));
            case "kits" -> openKits(player, "browse");
            case "stats" -> openStats(player, player);
            case "leaderboard" -> openLeaderboard(player, extra.isBlank() ? "elo" : extra);
            case "matches" -> openMatches(player);
            case "recent" -> openRecent(player);
            case "challenge" -> openChallenge(player);
            case "admin" -> openAdmin(player);
            case "kiteditor" -> openKitEditorList(player);
            case "arenas" -> openArenas(player);
            case "spectate" -> openMatches(player);
            case "simple" -> openSimple(player);
            case "ranked" -> openRanked(player);
            case "regions" -> openRegions(player);
            default -> plugin.messages().send(player, "gui-no-action");
        }
    }

    private void openConfigured(Player player, String menuId, String context, TagResolver... resolvers) {
        FileConfiguration yaml = plugin.configs().menu(menuId);
        if (yaml == null) {
            player.sendMessage(Text.parse("<red>Meniu lipsa: " + menuId));
            return;
        }
        MenuHolder holder = new MenuHolder(menuId, player.getUniqueId());
        holder.context(context);
        Inventory inventory = createBase(player, yaml, holder, resolvers);
        player.openInventory(inventory);
        Sounds.guiOpen(player);
    }

    private Inventory createBase(Player player, FileConfiguration yaml, MenuHolder holder, TagResolver... resolvers) {
        int size = Math.max(9, Math.min(54, yaml.getInt("size", 54)));
        Inventory inventory = Bukkit.createInventory(holder, size, Text.parse(yaml.getString("title", "DUELS"), resolvers));
        holder.inventory(inventory);
        if (yaml.getBoolean("fillers", true)) {
            fill(inventory);
        }
        if (yaml.getBoolean("border", true)) {
            border(inventory);
        }
        ConfigurationSection items = yaml.getConfigurationSection("items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection section = items.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                String permission = section.getString("permission");
                if (permission != null && !permission.isBlank() && !player.hasPermission(permission)) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, buildItem(player, section, resolvers));
                holder.action(slot, section.getString("action"));
            }
        }
        return inventory;
    }

    private ItemStack buildItem(Player player, ConfigurationSection section, TagResolver... resolvers) {
        String materialName = section.getString("material", "STONE");
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.STONE;
        }
        List<String> lore = section.getStringList("lore");
        ItemBuilder builder = new ItemBuilder(material)
                .name(section.getString("name", " "), resolvers)
                .lore(lore, resolvers)
                .customModelData(section.getInt("custom-model-data", 0))
                .glow(section.getBoolean("glow"))
                .hideAttributes();
        String skull = section.getString("skull");
        if (skull != null) {
            UUID target = player.getUniqueId();
            String targetName = player.getName();
            builder.skull(player, skull, target, targetName);
        }
        builder.color(section.getString("color"));
        return builder.build();
    }

    private void placeKits(Player player, Inventory inventory, MenuHolder holder, FileConfiguration yaml, List<Kit> kits, String actionPrefix) {
        List<Integer> slots = yaml.getIntegerList("kit-slots");
        List<String> loreTemplate = yaml.getStringList("kit-item-lore");
        int index = 0;
        for (Kit kit : kits) {
            int slot = kit.guiSlot() >= 0 && kit.guiSlot() < inventory.getSize() ? kit.guiSlot() : (index < slots.size() ? slots.get(index) : -1);
            if (slot < 0 || slot >= inventory.getSize()) {
                continue;
            }
            List<String> lore = new ArrayList<>();
            for (String line : loreTemplate) {
                lore.add(line
                        .replace("<kit_description>", kit.description())
                        .replace("<queue_size>", String.valueOf(plugin.queues().size(kit.id(), "queue-ranked".equals(actionPrefix))))
                        .replace("<ranked>", kit.ranked() ? "Da" : "Nu")
                        .replace("<unranked>", kit.unranked() ? "Da" : "Nu"));
            }
            ItemStack icon = new ItemBuilder(kit.iconItem())
                    .name(kit.name())
                    .lore(lore)
                    .hideAttributes()
                    .build();
            inventory.setItem(slot, icon);
            holder.action(slot, actionPrefix + ":" + kit.id());
            index++;
        }
    }

    private void fill(Inventory inventory) {
        Material filler = material(plugin.settings().fillerMaterial(), Material.GRAY_STAINED_GLASS_PANE);
        Material accent = material(plugin.settings().fillerAccentMaterial(), Material.LIME_STAINED_GLASS_PANE);
        ItemStack fill = new ItemBuilder(filler).name(" ").hideAttributes().build();
        ItemStack acc = new ItemBuilder(accent).name(" ").hideAttributes().build();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null || inventory.getItem(i).isEmpty()) {
                inventory.setItem(i, (i % 2 == 0) ? fill : acc.clone());
            }
        }
    }

    private void border(Inventory inventory) {
        Material border = material(plugin.settings().borderMaterial(), Material.BLACK_STAINED_GLASS_PANE);
        ItemStack item = new ItemBuilder(border).name(" ").hideAttributes().build();
        int size = inventory.getSize();
        int rows = size / 9;
        for (int i = 0; i < 9; i++) {
            inventory.setItem(i, item);
            inventory.setItem(size - 9 + i, item.clone());
        }
        for (int row = 1; row < rows - 1; row++) {
            inventory.setItem(row * 9, item.clone());
            inventory.setItem(row * 9 + 8, item.clone());
        }
    }

    private Material material(String name, Material fallback) {
        Material material = Material.matchMaterial(name == null ? "" : name);
        return material == null ? fallback : material;
    }

    private TagResolver[] statsResolvers(Player viewer, Player target) {
        PlayerStats stats = plugin.stats().cachedOrDefault(target.getUniqueId(), target.getName());
        return new TagResolver[]{
                Placeholder.unparsed("player", target.getName()),
                Placeholder.unparsed("stats_elo", String.valueOf(stats.elo())),
                Placeholder.unparsed("stats_wins", String.valueOf(stats.wins())),
                Placeholder.unparsed("stats_losses", String.valueOf(stats.losses())),
                Placeholder.unparsed("stats_matches", String.valueOf(stats.matches())),
                Placeholder.unparsed("stats_winrate", String.format(Locale.US, "%.1f", stats.winRate())),
                Placeholder.unparsed("stats_streak", String.valueOf(stats.streak())),
                Placeholder.unparsed("stats_best_streak", String.valueOf(stats.bestStreak())),
                Placeholder.unparsed("stats_favorite", stats.favoriteKit()),
                Placeholder.unparsed("stats_rank", plugin.ranks() == null ? "BRONZE" : plugin.ranks().assigned(stats).tier().name()),
                Placeholder.unparsed("stats_rank_display", plugin.ranks() == null ? "BRONZE" : plugin.ranks().assigned(stats).displayName())
        };
    }
}
