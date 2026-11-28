package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.BeautifulSky;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SkyRenderer.class)
public class NativeSkyMixin {
    @Inject(method="renderEndSky",at=@At("HEAD"),cancellable=true)
    private void end(CallbackInfo ci) {
        var sky=darkvisuals.getInstance().getModuleManager().getModule(BeautifulSky.class);
        if(sky!=null && sky.isToggled()) ci.cancel();
    }
}
