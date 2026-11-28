package dev.darkvisuals.client;

import java.awt.Color;

import dev.darkvisuals.client.util.Wrapper;
import dev.darkvisuals.client.util.ColorUtils;
import lombok.experimental.UtilityClass;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

@UtilityClass
public class ChatUtils implements Wrapper {

    public void sendMessage(String message) {
        if (mc == null || mc.player == null) return;
        MutableComponent text = Component.literal("");
        for (int i = 0; i < "darkvisuals".length(); i++) {
            text.append(Component.literal("darkvisuals".charAt(i) + "")
                    .setStyle(Style.EMPTY
                            .withBold(true)
                            .withColor(TextColor.fromRgb(ColorUtils.gradient(ColorUtils.getGlobalColor(), Color.WHITE, (float) i / "darkvisuals".length()).getRGB()))
                    )
            );
        }

        text.append(Component.literal(" ⇨ ")
                .setStyle(Style.EMPTY
                        .withBold(false)
                        .withColor(TextColor.fromRgb(new Color(200, 200, 200).getRGB()))
                )
        );

        text.append(Component.literal(message)
                .setStyle(Style.EMPTY
                        .withBold(false)
                        .withColor(TextColor.fromRgb(new Color(200, 200, 200).getRGB()))
                )
        );

        mc.player.displayClientMessage(text, false);
    }
}
