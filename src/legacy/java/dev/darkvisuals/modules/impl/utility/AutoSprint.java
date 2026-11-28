package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.events.impl.EventTick;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

public class AutoSprint extends Module {

    public AutoSprint() {
        super("AutoSprint", Category.Utility, I18n.get("module.autosprint.description"));
    }

    @Override
    public void onEnable() {
        super.onEnable();
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            client.options.keySprint.setDown(true);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            client.options.keySprint.setDown(false);
        }
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (!isToggled()) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.options == null) return;

        client.options.keySprint.setDown(true);
    }
}
