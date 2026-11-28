package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.util.models.GibBrain;
import dev.darkvisuals.client.util.models.GibModel;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

public class Gib extends Module {

    private final GibBrain brain = new GibBrain();
    private final GibModel model = new GibModel();

    public Gib() {
        super("Gib", Category.Render, "Гыб — полукот :3");
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null) return;

        brain.setEntity(mc.player);
        brain.onUpdate();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (mc.player == null || mc.level == null) return;

        float tickDelta = event.getTickDelta();
        Vec3 gibWorldPos = brain.getPos(tickDelta);

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.position();

        PoseStack ms = event.getMatrices();
        ms.pushPose();
        ms.translate(gibWorldPos.x - cam.x, gibWorldPos.y - cam.y, gibWorldPos.z - cam.z);

        float age = mc.player.tickCount + tickDelta;
        model.setRotationAngles(age, brain);

        BlockPos lightPos = BlockPos.containing(gibWorldPos);
        int light = LightTexture.pack(
                mc.level.getBrightness(LightLayer.BLOCK, lightPos),
                mc.level.getBrightness(LightLayer.SKY, lightPos)
        );

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();

        MultiBufferSource.BufferSource vcp = mc.renderBuffers().bufferSource();
        model.render(ms, vcp, brain, light);
        vcp.endBatch();

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        ms.popPose();
    }

    @Override
    public void onEnable() {
        if (mc.player != null) {
            brain.setEntity(mc.player);
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }
}
