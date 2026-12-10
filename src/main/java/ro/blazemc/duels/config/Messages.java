package ro.blazemc.duels.config;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import ro.blazemc.duels.util.Text;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class Messages {
    private final FileConfiguration file;
    private final Settings settings;

    public Messages(FileConfiguration file, Settings settings) {
        this.file = file;
        this.settings = settings;
    }

    public String raw(String key) {
        return file.getString(key, "<red>Mesaj lipsa: " + key);
    }

    public Component component(String key, TagResolver... resolvers) {
        return Text.parse(raw(key), resolvers);
    }

    public Component prefixed(String key, TagResolver... resolvers) {
        Component prefix = Text.parse(settings.prefix() + " ");
        return prefix.append(component(key, resolvers));
    }

    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        sender.sendMessage(prefixed(key, resolvers));
    }

    public void sendRaw(Audience audience, Component component) {
        audience.sendMessage(component);
    }

    public void actionBar(Player player, String key, TagResolver... resolvers) {
        player.sendActionBar(component(key, resolvers));
    }

    public void title(Player player, String titleKey, String subtitleKey, TagResolver... resolvers) {
        player.showTitle(Title.title(
                component(titleKey, resolvers),
                component(subtitleKey, resolvers),
                Title.Times.times(Duration.ofMillis(80), Duration.ofMillis(900), Duration.ofMillis(120))
        ));
    }

    public List<String> list(String key) {
        List<String> values = file.getStringList(key);
        return values == null ? new ArrayList<>() : values;
    }

    public static TagResolver p(String key, String value) {
        return Placeholder.unparsed(key, value == null ? "" : value);
    }

    public static TagResolver p(String key, Component value) {
        return Placeholder.component(key, value);
    }
}
