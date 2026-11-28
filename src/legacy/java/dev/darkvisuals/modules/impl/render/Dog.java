package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender3D;

import dev.darkvisuals.client.events.impl.EventTick;

import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.util.models.DogBrain;
import dev.darkvisuals.client.util.models.DogModel;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

public class Dog extends Module {

    private final DogBrain brain = new DogBrain();
    private final DogModel model = new DogModel();

    public Dog() {

        super("Taksa", Category.Render, "Таксааа :3");
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null) return;

        brain.setEntity(mc.player);
        brain.onUpdate();

        if (mc.options.keyAttack.isDown()
                && mc.crosshairPickEntity instanceof LivingEntity living
                && living.isAlive()
                && living != mc.player) {
            brain.setAttackTarget(living);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (mc.player == null || mc.level == null) return;

        float tickDelta = event.getTickDelta();
        Vec3 dogWorldPos = brain.getPos(tickDelta);

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.position();

        PoseStack ms = event.getMatrices();
        ms.pushPose();
        ms.translate(dogWorldPos.x - cam.x, dogWorldPos.y - cam.y, dogWorldPos.z - cam.z);

        float age = mc.player.tickCount + tickDelta;
        model.setRotationAngles(age, brain);

        BlockPos lightPos = BlockPos.containing(dogWorldPos);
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
