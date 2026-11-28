package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BindSetting;
import dev.darkvisuals.modules.settings.api.Bind;
import dev.darkvisuals.client.events.impl.EventTick;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public class FTHelper extends Module {

    private final BindSetting disorientBind = new BindSetting("setting.disorientBind", new Bind(GLFW.GLFW_KEY_H, false));
    private final BindSetting trapBind = new BindSetting("setting.trapBind", new Bind(GLFW.GLFW_KEY_T, false));

    private boolean disorientLatch = false;
    private boolean trapLatch = false;

    public FTHelper() {
        super("FTHelper", Category.Utility, I18n.get("module.fthelper.description"));
        getSettings().add(disorientBind);
        getSettings().add(trapBind);
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (!isToggled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        long window = mc.getWindow().handle();

        boolean disorientDown = isBindDown(window, disorientBind.getValue());
        if (disorientDown && !disorientLatch) {
            switchToItem(mc, Items.ENDER_EYE);
            disorientLatch = true;
        } else if (!disorientDown) disorientLatch = false;

        boolean trapDown = isBindDown(window, trapBind.getValue());
        if (trapDown && !trapLatch) {
            switchToItem(mc, Items.NETHERITE_SCRAP);
            trapLatch = true;
        } else if (!trapDown) trapLatch = false;
    }

    private static boolean isBindDown(long window, Bind bind) {
        if (bind.isMouse()) return GLFW.glfwGetMouseButton(window, bind.getKey()) == GLFW.GLFW_PRESS;
        return GLFW.glfwGetKey(window, bind.getKey()) == GLFW.GLFW_PRESS;
    }

    private void switchToItem(Minecraft mc, Item item) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.getItem() == item) {
                mc.player.getInventory().setSelectedSlot(i);
                break;
            }
        }
    }
}
