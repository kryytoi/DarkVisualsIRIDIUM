package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(GameRenderer.class)
public class NativeGameRendererMixin {
    @Inject(method="getFov",at=@At("RETURN"),cancellable=true)
    private void zoom(Camera camera,float delta,boolean changing,CallbackInfoReturnable<Float> cir) {
        var zoom=darkvisuals.getInstance().getModuleManager().getModule(Zoom.class);
        if(zoom!=null && zoom.isToggled()) cir.setReturnValue(zoom.applyZoom(cir.getReturnValue(),delta));
    }
    @Inject(method="bobHurt",at=@At("HEAD"),cancellable=true)
    private void hurt(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.hurtCam.getValue()) ci.cancel();
    }
    @Inject(method="displayItemActivation",at=@At("HEAD"),cancellable=true)
    private void totem(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.totem.getValue()) ci.cancel();
    }
}
