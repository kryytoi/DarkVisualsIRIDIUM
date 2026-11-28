package dev.darkvisuals.client.util.world;

import dev.darkvisuals.mixin.accessors.IGameRenderer;
import dev.darkvisuals.client.util.Wrapper;
import lombok.experimental.UtilityClass;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

@UtilityClass
public class WorldUtils implements Wrapper {

    public final Matrix4f lastWorld = new Matrix4f(), lastProj = new Matrix4f(), lastModelView = new Matrix4f();

    public Vec3 getPosition(Vec3 pos) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        Vector3f target = new Vector3f();

        double deltaX = pos.x - camera.position().x;
        double deltaY = pos.y - camera.position().y;
        double deltaZ = pos.z - camera.position().z;

        Vector4f coords = new Vector4f((float) deltaX, (float) deltaY, (float) deltaZ, 1f).mul(lastWorld);
        Matrix4f matrixProj = new Matrix4f(lastProj);
        Matrix4f matrixModel = new Matrix4f(lastModelView);
        matrixProj.mul(matrixModel).project(coords.x(), coords.y(), coords.z(), viewport, target);

        return new Vec3(target.x / mc.getWindow().getGuiScale(), (mc.getWindow().getScreenHeight() - target.y) / mc.getWindow().getGuiScale(), target.z);
    }

    public double getScale(Vec3 position, double size) {
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double distance = cam.distanceTo(position);
        double fov = ((IGameRenderer) mc.gameRenderer).getFov$simple(mc.gameRenderer.getMainCamera(), mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), true);
        return Math.max(10f, 1000 / distance) * (size / 30f) / (fov == 70 ? 1 : fov / 70.0f);
    }
}
