package dev.darkvisuals.compat;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.*;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.client.util.world.WorldUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import net.minecraft.world.phys.AABB;

public final class LegacyWorldHooks {
    public static Frustum frustum;
    private LegacyWorldHooks() {}
    public static boolean visible(AABB box) { return frustum==null || frustum.isVisible(box); }
    public static void register() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client->{
            dev.darkvisuals.client.util.math.Counter.updateFPS();
            dev.darkvisuals.client.managers.HitDetectionManager.getInstance().cleanup();
            if(client.player!=null) darkvisuals.post(new EventPlayerTick());
        });
    }
    public static void begin(Camera camera,DeltaTracker ticks,Matrix4f view,Matrix4f projection) {
        dev.darkvisuals.modules.impl.utility.Optimization.recordWorldFrame();
        dev.darkvisuals.modules.impl.utility.Optimization.renderedItemsThisFrame.set(0);
        WorldUtils.lastWorld.set(view); WorldUtils.lastProj.set(projection); WorldUtils.lastModelView.identity();
        Render3D.prepare(); Render3D.clearCustomHitBoxQueues(); Render3D.clearBlockOverlayQueues();
        Render3D.setTickDelta(ticks.getGameTimeDeltaPartialTick(true));
        darkvisuals.post(new EventRender3D.World(camera,view,ticks));
    }
    public static void draw(DeltaTracker ticks,Matrix4f view,Matrix4f projection) {
        RenderSystem.getModelViewStack().pushMatrix().identity().mul(view);
        RenderSystem.setProjectionMatrix(projection,com.mojang.blaze3d.ProjectionType.PERSPECTIVE);
        BufferRenderer.immediate(true);
        try {
            darkvisuals.post(new EventRender3D.Game(ticks,new PoseStack()));
            com.example.darkiridium.client.visual.NewYear.drawWorld(new PoseStack());
            com.example.darkiridium.client.cosmetic.BlockCosmeticRenderer.drawWorld(new PoseStack());
            com.example.darkiridium.client.visual.SkeletonEsp.drawWorld(ticks);
            com.example.darkiridium.client.visual.CustomVisuals.draw(new PoseStack());
            LegacyEntities.flush();
            Render3D.draw(Render3D.QUADS,Render3D.DEBUG_LINES,false);
            Render3D.draw(Render3D.SHINE_QUADS,Render3D.SHINE_DEBUG_LINES,true);
            Render3D.renderCustomHitBox(); Render3D.renderBlockOverlay();
        } finally {
            Render3D.rendering=false;
            BufferRenderer.immediate(false); RenderSystem.resetProjection();
            RenderSystem.getModelViewStack().popMatrix();
        }
    }
    public static void close() {
        darkvisuals.post(new EventGameShutdown());
        dev.darkvisuals.util.DiscordRichPresenceUtil.shutdownDiscord();
        dev.darkvisuals.client.managers.CosmeticsSyncManager.shutdown();
        dev.darkvisuals.client.managers.UserTabManager.shutdown();
        dev.darkvisuals.client.util.perf.Perf.close();
        LegacyEntities.close(); BufferRenderer.close(); RenderSystem.close();
    }
}
