package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.util.models.CapModel;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;

public class Cap extends Module {

    private final CapModel model = new CapModel();
    private float propellerRotation = 0.0f;
    private float propellerSpeed = 0.0f;

    public Cap() {
        super("Cap", Category.Render, "Кепка с пропеллером на игроке");
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null) return;

        if (!mc.player.onGround() && mc.player.getDeltaMovement().y < -0.08) {
            propellerSpeed = Math.min(propellerSpeed + 4.0f, 60.0f);
        } else {
            propellerSpeed = Math.max(propellerSpeed - 2.0f, 0.0f);
        }
        propellerRotation += propellerSpeed;
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (mc.player == null || mc.level == null) return;
        if (mc.options.getCameraType().isFirstPerson()) return;

        float tickDelta = event.getTickDelta();

        double x = Mth.lerp(tickDelta, mc.player.xo, mc.player.getX());
        double y = Mth.lerp(tickDelta, mc.player.yo, mc.player.getY());
        double z = Mth.lerp(tickDelta, mc.player.zo, mc.player.getZ());

        Camera camera = mc.gameRenderer.getMainCamera();
        net.minecraft.world.phys.Vec3 cam = camera.position();

        PoseStack ms = event.getMatrices();
        ms.pushPose();

        double headOffsetY = mc.player.isShiftKeyDown() ? 1.25D : 1.5D;
        ms.translate(x - cam.x, y + headOffsetY - cam.y, z - cam.z);

        float yaw = Mth.lerp(tickDelta, mc.player.yHeadRotO, mc.player.yHeadRot);
        float pitch = Mth.lerp(tickDelta, mc.player.xRotO, mc.player.getXRot());

        ms.mulPose(Axis.YN.rotationDegrees(yaw));
        ms.mulPose(Axis.XP.rotationDegrees(pitch));
        ms.mulPose(Axis.YP.rotationDegrees(180.0F));

        BlockPos lightPos = BlockPos.containing(x, y + headOffsetY, z);
        int light = LightTexture.pack(
                mc.level.getBrightness(LightLayer.BLOCK, lightPos),
                mc.level.getBrightness(LightLayer.SKY, lightPos)
        );

        MultiBufferSource.BufferSource vcp = mc.renderBuffers().bufferSource();
        model.render(ms, vcp, light, propellerRotation);
        vcp.endBatch();

        ms.popPose();
    }
}
