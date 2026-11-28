package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.managers.AutoSaveManager;
import dev.darkvisuals.client.util.Wrapper;
import dev.darkvisuals.client.util.notify.Notify;
import dev.darkvisuals.client.util.notify.NotifyIcons;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.ButtonSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Options;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.lwjgl.glfw.GLFW;

 public class ViewModel extends Module implements Wrapper {

    public NumberSetting mainX = new NumberSetting("setting.mainX", 0f, -2f, 2f, 0.01f, () -> false);
    public NumberSetting mainY = new NumberSetting("setting.mainY", 0f, -2f, 2f, 0.01f, () -> false);
    public NumberSetting mainZ = new NumberSetting("setting.mainZ", 0f, -2f, 2f, 0.01f, () -> false);
    public NumberSetting offX = new NumberSetting("setting.offX", 0f, -2f, 2f, 0.01f, () -> false);
    public NumberSetting offY = new NumberSetting("setting.offY", 0f, -2f, 2f, 0.01f, () -> false);
    public NumberSetting offZ = new NumberSetting("setting.offZ", 0f, -2f, 2f, 0.01f, () -> false);

    private final ButtonSetting configureButton = new ButtonSetting("Настроить", this::openConfig);

    public enum EditedHand { MAIN, OFF }

    private boolean configuring;
    private EditedHand editedHand = EditedHand.MAIN;

    private boolean draggingLeft;
    private boolean draggingRight;
    private double lastCursorX, lastCursorY;
    private boolean cursorInitialized;

    private static final double DRAG_SENSITIVITY = 0.0035;
    private static final float SCROLL_SENSITIVITY = 0.03f;

    public ViewModel() {
        super("ViewModel", Category.Render, I18n.get("module.viewmodel.description"));
        getSettings().add(mainX);
        getSettings().add(mainY);
        getSettings().add(mainZ);
        getSettings().add(offX);
        getSettings().add(offY);
        getSettings().add(offZ);
        getSettings().add(configureButton);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (configuring) suppressMovementInput();
        });
    }

    public void openConfig() {
        if (configuring) return;
        configuring = true;
        editedHand = EditedHand.MAIN;
        draggingLeft = false;
        draggingRight = false;
        cursorInitialized = false;

        if (mc.screen != null) mc.setScreen(null);
        mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);

        mc.mouseHandler.releaseMouse();

        darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                "Настройка руки: ЛКМ по руке — выбрать и тащить, колесо — Z, ESC — выход", 2500));
    }

    public void closeConfig() {
        if (!configuring) return;
        configuring = false;
        draggingLeft = false;
        draggingRight = false;

        mc.mouseHandler.grabMouse();

        saveToConfig();

        darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                "Позиция руки сохранена", 1500));
    }

    private void saveToConfig() {
        try {
            AutoSaveManager asm = darkvisuals.getInstance().getAutoSaveManager();
            if (asm != null) asm.scheduleAutoSave();
        } catch (Throwable ignored) {}
    }

    public boolean isConfiguring() {
        return configuring;
    }

    public EditedHand getEditedHand() {
        return editedHand;
    }

    public void setEditedHand(EditedHand hand) {
        this.editedHand = hand;
    }

    public void toggleEditedHand() {
        editedHand = (editedHand == EditedHand.MAIN) ? EditedHand.OFF : EditedHand.MAIN;
        darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                editedHand == EditedHand.MAIN ? "Редактируется основная рука" : "Редактируется дополнительная рука", 1200));
    }

    private void suppressMovementInput() {
        Options o = mc.options;
        if (o == null) return;
        o.keyUp.setDown(false);
        o.keyDown.setDown(false);
        o.keyLeft.setDown(false);
        o.keyRight.setDown(false);
        o.keyJump.setDown(false);
        o.keySprint.setDown(false);
        o.keyShift.setDown(false);
        o.keyAttack.setDown(false);
        o.keyUse.setDown(false);
    }

    public boolean isBlockedMovementKey(int key, int scancode) {
        Options o = mc.options;
        if (o == null) return false;
        return o.keyUp.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyDown.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyLeft.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyRight.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyJump.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keySprint.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyAttack.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0))
                || o.keyUse.matches(new net.minecraft.client.input.KeyEvent(key,scancode,0));
    }

    public void handleMouseButton(int button, int action) {
        if (!configuring) return;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;
        boolean pressed = action == GLFW.GLFW_PRESS;

        if (pressed) {
            editedHand = handAtCursor();
            cursorInitialized = false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) draggingLeft = pressed;
        else draggingRight = pressed;
    }

     private EditedHand handAtCursor() {
        if (mc.player == null) return editedHand;
        double screenHalf = mc.getWindow().getScreenWidth() / 2.0;
        boolean cursorOnLeftHalf = lastCursorX < screenHalf;
        HumanoidArm mainArm = mc.player.getMainArm();
        boolean mainHandOnLeftHalf = (mainArm == HumanoidArm.LEFT);
        return (cursorOnLeftHalf == mainHandOnLeftHalf) ? EditedHand.MAIN : EditedHand.OFF;
    }

    public boolean handleCursorPos(double x, double y) {
        if (!configuring) return false;

        if (!cursorInitialized) {
            lastCursorX = x;
            lastCursorY = y;
            cursorInitialized = true;
            return true;
        }

        double dx = x - lastCursorX;
        double dy = y - lastCursorY;
        lastCursorX = x;
        lastCursorY = y;

        if (draggingLeft || draggingRight) {
            NumberSetting xSetting = editedHand == EditedHand.MAIN ? mainX : offX;
            NumberSetting ySetting = editedHand == EditedHand.MAIN ? mainY : offY;

            boolean isMainHand = editedHand == EditedHand.MAIN;
            HumanoidArm arm = (mc.player == null) ? HumanoidArm.RIGHT
                    : (isMainHand ? mc.player.getMainArm() : mc.player.getMainArm().getOpposite());
            double signedDx = (arm == HumanoidArm.LEFT) ? -dx : dx;

            float newX = (float) (xSetting.getValue() + signedDx * DRAG_SENSITIVITY);
            float newY = (float) (ySetting.getValue() - dy * DRAG_SENSITIVITY);

            xSetting.setValue(Mth.clamp(newX, xSetting.getMin(), xSetting.getMax()));
            ySetting.setValue(Mth.clamp(newY, ySetting.getMin(), ySetting.getMax()));
        }

        return true;
    }

    public boolean handleScroll(double verticalAmount) {
        if (!configuring) return false;

        NumberSetting zSetting = editedHand == EditedHand.MAIN ? mainZ : offZ;
        float newZ = (float) (zSetting.getValue() + verticalAmount * SCROLL_SENSITIVITY);
        zSetting.setValue(Mth.clamp(newZ, zSetting.getMin(), zSetting.getMax()));
        return true;
    }
}
