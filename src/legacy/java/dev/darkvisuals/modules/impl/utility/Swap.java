package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventKey;
import dev.darkvisuals.client.ui.swap.SwapEditorScreen;
import dev.darkvisuals.client.util.notify.Notify;
import dev.darkvisuals.client.util.notify.NotifyIcons;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.api.Bind;
import dev.darkvisuals.modules.settings.impl.BindSetting;
import dev.darkvisuals.modules.settings.impl.ButtonSetting;
import dev.darkvisuals.modules.settings.impl.StringSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class Swap extends Module {

    // The item identifier to swap FROM (in offhand) - stored as item registry name
    private final StringSetting fromItem = new StringSetting("Предмет из", "minecraft:totem_of_undying", false);
    // The item identifier to swap TO (from hotbar)
    private final StringSetting toItem = new StringSetting("Предмет в", "minecraft:shield", false);
    // The bind to trigger swap
    private final BindSetting swapBind = new BindSetting("Бинд", new Bind(-1, false));
    // Button to open editor
    private final ButtonSetting editor = new ButtonSetting("Редактор",
            () -> Minecraft.getInstance().schedule(
                    () -> Minecraft.getInstance().setScreen(new SwapEditorScreen(this))));

    private boolean latch = false;

    public Swap() {
        super("Swap", Category.Utility, "Двусторонний свап: меняет предметы оффхенда из хотбара (щит ⇄ тотем и т.п.)");
    }

    public String getFromItem() { return fromItem.getValue(); }
    public String getToItem() { return toItem.getValue(); }
    public void setFromItem(String s) { fromItem.setValue(s); }
    public void setToItem(String s) { toItem.setValue(s); }

    @EventHandler
    public void onKey(EventKey e) {
        if (!isToggled() || fullNullCheck()) return;
        if (mc.screen != null) return;

        Bind bind = swapBind.getValue();
        if (bind == null || bind.isEmpty() || bind.isMouse()) return;
        if (bind.getKey() != e.getKey()) return;

        if (e.getAction() == GLFW.GLFW_PRESS && !latch) {
            latch = true;
            doSwap();
        } else if (e.getAction() == GLFW.GLFW_RELEASE) {
            latch = false;
        }
    }

    private void doSwap() {
        if (mc.player == null || mc.gameMode == null) return;

        String fromId = normalizeId(fromItem.getValue());
        String toId = normalizeId(toItem.getValue());
        if (fromId.isEmpty() && toId.isEmpty()) return;

        // Двусторонний свап: что сейчас в левой руке — то уходит в хотбар,
        // а вторая пара предметов оттуда приходит в руку.
        // "Предмет из" = щит, "Предмет в" = тотем -> бинд гоняет их туда-обратно.
        ItemStack offhand = mc.player.getOffhandItem();
        String offId = itemId(offhand);
        boolean offIsTo = !offId.isEmpty() && offId.equalsIgnoreCase(toId);

        String wantId = offIsTo ? fromId : toId;
        // если в руке "предмет в", но "предмет из" не задан — остаёмся на паре "в"
        if (wantId.isEmpty()) wantId = offIsTo ? toId : toId;
        if (wantId.isEmpty()) return;

        int hotbarSlot = findHotbarSlot(wantId);
        if (hotbarSlot < 0) return; // нужного предмета нет в хотбаре

        // Swap hotbar slot with offhand.
        // IMPORTANT: clickSlot uses PlayerScreenHandler slot IDs, and the offhand slot
        // there is 45 (PlayerScreenHandler.OFFHAND_ID). 40 is hotbar slot 4!
        // That's why the swap never reached the offhand before.
        mc.gameMode.handleInventoryMouseClick(
                mc.player.inventoryMenu.containerId,
                45, // offhand slot index in player screen handler
                hotbarSlot, // button = hotbar slot to swap with
                ClickType.SWAP,
                mc.player
        );

        // Уведомление: на что свапнуло (попадает и в Hyper Island)
        try {
            dev.darkvisuals.darkvisuals.getInstance().getNotifyManager().add(
                    new Notify(NotifyIcons.successIcon, "Свитч → " + prettify(wantId), 1200));
        } catch (Throwable ignored) {}
    }

    private int findHotbarSlot(String idToFind) {
        if (idToFind == null || idToFind.isEmpty()) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (itemId(stack).equalsIgnoreCase(idToFind)) return i;
        }
        return -1;
    }

    /** "shield" -> "Shield" — для уведомления. */
    private static String prettify(String id) {
        if (id == null || id.isEmpty()) return "?";
        String s = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        s = s.replace('_', ' ').trim();
        if (s.isEmpty()) return "?";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        try {
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** "shield" -> "minecraft:shield" — чтобы в настройках можно было писать без префикса. */
    private static String normalizeId(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return "";
        if (!s.contains(":")) s = "minecraft:" + s;
        return s;
    }
}
