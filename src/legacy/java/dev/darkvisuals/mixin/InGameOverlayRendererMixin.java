package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.NoRender;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ScreenEffectRenderer.class)
public class InGameOverlayRendererMixin {
    @Inject(method="renderFire",at=@At("HEAD"),cancellable=true)
    private static void fire(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.fire.getValue()) ci.cancel();
    }
    @Inject(method="renderTex",at=@At("HEAD"),cancellable=true)
    private static void wall(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.blocks.getValue()) ci.cancel();
    }
}
