package dev.darkvisuals.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.darkvisuals.modules.impl.render.ItemPhysic;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    @Shadow @Final private RandomSource random;
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void physics(ItemEntityRenderState state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera,CallbackInfo ci) {
        var module=ItemPhysic.get(); if(module==null || !module.isToggled() || state.item.isEmpty()) return;
        pose.pushPose();
        try { pose.translate(0,.06,0); pose.mulPose(Axis.XP.rotationDegrees(-90));
            ItemEntityRenderer.submitMultipleFromCount(pose,nodes,state.lightCoords,state,random);
        } finally { pose.popPose(); }
        ci.cancel();
    }
}
