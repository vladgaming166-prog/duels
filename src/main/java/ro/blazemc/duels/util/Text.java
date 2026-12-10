package ro.blazemc.duels.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class Text {
    public static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Component UNITALIC = Component.empty().decoration(TextDecoration.ITALIC, false);

    private Text() {
    }

    public static @NotNull Component parse(@Nullable String input, TagResolver... resolvers) {
        if (input == null || input.isBlank()) {
            return Component.empty();
        }
        return UNITALIC.append(MINI.deserialize(input, resolvers));
    }

    public static @NotNull String plain(@Nullable Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }

    public static @NotNull String safe(@Nullable String value) {
        return value == null || value.isBlank() ? "" : value;
    }

    public static @NotNull String dashIfBlank(@Nullable String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
