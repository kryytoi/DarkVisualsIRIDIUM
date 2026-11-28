package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventRender2D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.util.renderer.Render2D;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import java.awt.*;

public class TotemCounter extends Module {

    private static final float ICON_SIZE = 16.0f;
    private static final float TEXT_SCALE = 1.0f;
    private static final Identifier TOTEM_TEXTURE = Identifier.fromNamespaceAndPath("minecraft", "textures/item/totem_of_undying.png");

    public TotemCounter() {
        super("TotemCounter", Category.Utility, I18n.get("module.totemcounter.description"));
    }

    @EventHandler
    public void onRender2D(EventRender2D e) {
        if (fullNullCheck()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int totemCount = countTotems();

        float centerX = mc.getWindow().getGuiScaledWidth() / 2.0f;
        float centerY = mc.getWindow().getGuiScaledHeight() / 2.0f;

        float iconX = centerX + 10.0f;
        float iconY = centerY - (ICON_SIZE / 2.0f);
        float textX = iconX + ICON_SIZE + 4.0f;
        float textY = iconY + (ICON_SIZE / 2.0f) - (mc.font.lineHeight * TEXT_SCALE / 2.0f);

        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).push();
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).translate(iconX, iconY, 0);
        Render2D.drawTexture(
                dev.darkvisuals.compat.GuiPose.stack(e.getContext()),
                0, 0, ICON_SIZE, ICON_SIZE,
                0f,
                TOTEM_TEXTURE,
                new Color(255, 255, 255, 255)
        );
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).pop();

        String countText = String.valueOf(totemCount);
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).push();
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).translate(textX, textY, 0);
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        e.getContext().drawString(
                mc.font,
                Component.nullToEmpty(countText),
                0,
                0,
                new Color(255, 255, 255, 255).getRGB(),
                true
        );
        dev.darkvisuals.compat.GuiPose.stack(e.getContext()).pop();
    }

    private int countTotems() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;

        int count = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            if (mc.player.getInventory().getItem(i).getItem() == Items.TOTEM_OF_UNDYING) {
                count += mc.player.getInventory().getItem(i).getCount();
            }
        }
        return count;
    }
}
