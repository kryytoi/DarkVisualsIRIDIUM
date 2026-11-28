package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.NoRender;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(HumanoidArmorLayer.class)
public class ArmorFeatureRendererMixin {
    @Inject(method="submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",at=@At("HEAD"),cancellable=true)
    private void armor(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.armor.getValue()) ci.cancel();
    }
}
