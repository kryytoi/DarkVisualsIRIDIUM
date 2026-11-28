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

public class PvpHelper extends Module {

    private final BindSetting pearlBind = new BindSetting("setting.pearlBind", new Bind(GLFW.GLFW_KEY_P, false));

    private boolean pearlLatch = false;
    private boolean usingNow = false;
    private boolean forcedUseKey = false;

    public PvpHelper() {
        super("PvPHelper", Category.Utility, I18n.get("module.pvphelper.description"));
        getSettings().add(pearlBind);
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (!isToggled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        long window = mc.getWindow().handle();

        boolean pearlDown = isBindDown(window, pearlBind.getValue());
        if (pearlDown && !pearlLatch) {
            switchToItem(mc, Items.ENDER_PEARL);
            pearlLatch = true;
        } else if (!pearlDown) pearlLatch = false;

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

    private void handleHoldUse(long window, Minecraft mc, Bind bind, Item item) {
        boolean down = isBindDown(window, bind);
        if (down) {
            int slot = findInHotbar(mc, item);
            if (slot != -1) {
                mc.player.getInventory().setSelectedSlot(slot);

                mc.options.keyUse.setDown(true);
                forcedUseKey = true;

                if (!usingNow && mc.player.getUseItem().isEmpty()) {
                    usingNow = true;
                    mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
            }
        } else {
            if (forcedUseKey) {
                mc.options.keyUse.setDown(false);
                forcedUseKey = false;
            }
            if (usingNow) {
                usingNow = false;
                mc.player.releaseUsingItem();
            }
        }
    }

    private int findInHotbar(Minecraft mc, Item item) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.getItem() == item) return i;
        }
        return -1;
    }
}
