package dev.darkvisuals.client.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

 public final class UserTabBadge {

    public static final Identifier FONT = Identifier.fromNamespaceAndPath("darkvisuals", "user_tab");
    private static final String ICON_CHAR = "\uE100";
    private static final Style ICON_STYLE = Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(FONT));

    private UserTabBadge() {}

    public static Component prefix() {
        return Component.literal(ICON_CHAR + " ").setStyle(ICON_STYLE);
    }

    public static Component apply(Component original) {
        if (original == null) return null;
        return Component.empty().append(prefix()).append(original);
    }
}
