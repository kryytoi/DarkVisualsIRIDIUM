package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.BuildSpaceManager;
import dev.darkvisuals.client.ui.structureeditor.StructureData;
import dev.darkvisuals.client.ui.structureeditor.StructureEditorScreen;
import dev.darkvisuals.client.util.notify.Notify;
import dev.darkvisuals.client.util.notify.NotifyIcons;
import dev.darkvisuals.client.util.render.StructureRenderer;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ButtonSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.awt.*;
import java.io.File;

public class StructureVisualer extends Module {

    private final ButtonSetting buildButton = new ButtonSetting("Сделай дом", this::startBuilding);
    private final BooleanSetting hologram = new BooleanSetting("Голограмма", true);
    private final BooleanSetting outline = new BooleanSetting("Обводка блоков", true);
    private final NumberSetting opacity = new NumberSetting("Прозрачность", 0.5f, 0.15f, 0.95f, 0.05f);

    private final StructureData structure = new StructureData();
    private final File configFile;

    public StructureVisualer() {
        super("Structure Visualer", Category.Render, I18n.get("module.structurevisualer.description"));
        getSettings().add(buildButton);
        getSettings().add(hologram);
        getSettings().add(outline);
        getSettings().add(opacity);

        configFile = new File(darkvisuals.getInstance().getGlobalsDir(), "structure_visualer.json");
        structure.loadFromFile(configFile);
    }

    public StructureData getStructure() {
        return structure;
    }

    public void saveStructure() {
        structure.saveToFile(configFile);
    }

    public void openEditor() {
        mc.setScreen(new StructureEditorScreen(this));
    }

    public void startBuilding() {
        if (mc.screen != null) mc.setScreen(null);
        BuildSpaceManager.getInstance().enter();
    }

    public void applyStructure(StructureData data) {
        if (data.isEmpty()) {
            darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.failIcon,
                    "Дом пуст — постройте его в режиме стройки.", 2500));
            return;
        }
        structure.copyFrom(data);

        if (fullNullCheck()) {

            structure.clearAnchor();
        } else {
            BlockPos pos = currentTargetPos();
            structure.setAnchor(pos.getX(), pos.getY(), pos.getZ());
        }

        structure.saveToFile(configFile);
        if (!isToggled()) setToggled(true);

        darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                "Дом поставлен к прицелу и закреплён на месте!", 3000));
    }

    private BlockPos currentTargetPos() {
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockHitResult bhr = (BlockHitResult) hit;
            return bhr.getBlockPos().relative(bhr.getDirection());
        }
        float yaw = (float) Math.toRadians(mc.player.getYRot());
        double dx = -Math.sin(yaw);
        double dz = Math.cos(yaw);
        return BlockPos.containing(
                mc.player.getX() + dx * 2.0,
                mc.player.getY() - 0.3,
                mc.player.getZ() + dz * 2.0
        );
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (!isToggled() || !hologram.getValue() || fullNullCheck()) return;
        if (structure.isEmpty()) return;

        if (!structure.hasAnchor()) {
            BlockPos pos = currentTargetPos();
            structure.setAnchor(pos.getX(), pos.getY(), pos.getZ());
            structure.saveToFile(configFile);
        }
        BlockPos anchor = structure.getAnchor();

        PoseStack ms = e.getMatrices();
        float alpha = Math.max(0.15f, Math.min(1f, opacity.getValue()));

        StructureRenderer.renderBlocks(ms, structure.getBlocks(), anchor, alpha);

        if (outline.getValue()) {
            Color edge = new Color(255, 255, 255, (int) (70 * alpha));
            for (StructureData.PlacedBlock pb : structure.getBlocks()) {
                if (StructureRenderer.resolveState(pb.blockId()) == null) continue;
                BlockPos wp = anchor.offset(pb.x(), pb.y(), pb.z());
                Render3D.renderBoxOutline(ms, new AABB(wp).deflate(0.005), edge);
            }
        }
    }
}
