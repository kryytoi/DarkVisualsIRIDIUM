package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.util.notify.Notify;
import dev.darkvisuals.client.util.notify.NotifyIcons;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import net.minecraft.core.BlockPos;

public class CoordsClipboard extends Module {

    private final BooleanSetting tpCommand = new BooleanSetting("Формат /tp", false);
    private final BooleanSetting includeDimension = new BooleanSetting("Измерение", true);

    public CoordsClipboard() {
        super("CoordsClipboard", Category.Utility, "Копировать координаты в буфер");
    }

    @Override
    public void onEnable() {
        super.onEnable();

        try {
            if (mc.player == null || mc.level == null) return;

            BlockPos pos = mc.player.blockPosition();
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();

            StringBuilder builder = new StringBuilder();
            if (tpCommand.getValue()) builder.append("/tp ");
            builder.append(x).append(" ").append(y).append(" ").append(z);

            if (includeDimension.getValue() && mc.level.dimension() != null) {
                String dim = mc.level.dimension().identifier().getPath();
                builder.append(" (").append(dim).append(")");
            }

            String result = builder.toString();
            mc.keyboardHandler.setClipboard(result);
            darkvisuals.getInstance().getNotifyManager()
                    .add(new Notify(NotifyIcons.successIcon, "Скопировано: " + result, 1500));
        } catch (Throwable ignored) {
        } finally {
            setToggled(false);
        }
    }
}
