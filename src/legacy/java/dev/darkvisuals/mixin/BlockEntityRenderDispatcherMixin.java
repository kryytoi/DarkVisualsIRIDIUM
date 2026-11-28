package dev.darkvisuals.mixin;
import dev.darkvisuals.modules.impl.utility.Optimization;
import dev.darkvisuals.compat.LegacyWorldHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    @Inject(method="tryExtractRenderState",at=@At("HEAD"),cancellable=true)
    private void visibility(BlockEntity entity,float delta,net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay,CallbackInfoReturnable<?> cir) {
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().position();
        if(Optimization.shouldCullBlockEntity(entity.getBlockPos(),camera.x,camera.y,camera.z,LegacyWorldHooks.frustum)) cir.setReturnValue(null);
    }
}
