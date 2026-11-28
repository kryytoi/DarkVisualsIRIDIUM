package dev.darkvisuals.mixin;

import dev.darkvisuals.client.util.UserTabBadge;
import dev.darkvisuals.modules.impl.utility.UserTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Optional;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public class UserTabTextDisplayMixin {

    @ModifyVariable(
            method = "splitLines",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Component darkvisuals$addBadgeToTextDisplay(Component text) {
        try {
            UserTab userTab = UserTab.getInstance();
            if (userTab == null || !userTab.isToggled() || !userTab.getShowAboveHead().getValue() || text == null) {
                return text;
            }

            if (userTab.hasBadge(text)) return text;

            String name = userTab.findDarkVisualsUserName(text.getString());
            if (name == null) return text;

            return darkvisuals$insertBadgeBeforeName(text, name);
        } catch (Throwable ignored) {
            return text;
        }
    }

    @Unique
    private static Component darkvisuals$insertBadgeBeforeName(Component text, String name) {
        MutableComponent rebuilt = Component.empty();
        String lowerName = name.toLowerCase();
        boolean[] inserted = {false};

        text.visit((style, str) -> {
            if (!inserted[0]) {
                int idx = str.toLowerCase().indexOf(lowerName);
                if (idx != -1) {

                    if (idx > 0) {
                        rebuilt.append(Component.literal(str.substring(0, idx)).setStyle(style));
                    }

                    rebuilt.append(UserTabBadge.apply(Component.empty()));

                    rebuilt.append(Component.literal(str.substring(idx)).setStyle(style));
                    inserted[0] = true;
                    return Optional.empty();
                }
            }
            rebuilt.append(Component.literal(str).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);

        if (!inserted[0]) {
            return UserTabBadge.apply(text);
        }

        return rebuilt;
    }
}
