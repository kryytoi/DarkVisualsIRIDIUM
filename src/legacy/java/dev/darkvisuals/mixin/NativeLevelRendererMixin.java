package dev.darkvisuals.mixin;
import dev.darkvisuals.compat.LegacyWorldHooks;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.joml.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(LevelRenderer.class)
public class NativeLevelRendererMixin {
    @Inject(method="prepareCullFrustum",at=@At("RETURN"))
    private void capture(Matrix4f view,Matrix4f projection,Vec3 camera,CallbackInfoReturnable<Frustum> cir) {
        LegacyWorldHooks.frustum=cir.getReturnValue();
    }
    @Inject(method="renderLevel",at=@At("HEAD"))
    private void begin(GraphicsResourceAllocator allocator,DeltaTracker ticks,boolean outline,Camera camera,
                       Matrix4f view,Matrix4f projection,Matrix4f culling,GpuBufferSlice fog,Vector4f color,boolean sky,CallbackInfo ci) {
        LegacyWorldHooks.begin(camera,ticks,view,projection);
    }
    @Inject(method="renderLevel",at=@At("RETURN"))
    private void finish(GraphicsResourceAllocator allocator,DeltaTracker ticks,boolean outline,Camera camera,
                       Matrix4f view,Matrix4f projection,Matrix4f culling,GpuBufferSlice fog,Vector4f color,boolean sky,CallbackInfo ci) {
        LegacyWorldHooks.draw(ticks,view,projection);
    }
}
