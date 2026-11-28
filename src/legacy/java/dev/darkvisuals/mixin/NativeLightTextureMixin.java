package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.Fullbright;
import dev.darkvisuals.modules.impl.utility.Optimization;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(LightTexture.class)
public class NativeLightTextureMixin {
    @Shadow @Final private GpuTexture texture;
    @Inject(method="updateLightTexture",at=@At("HEAD"),cancellable=true)
    private void update(float partial,CallbackInfo ci) {
        var modules=darkvisuals.getInstance().getModuleManager();
        var fullbright=modules.getModule(Fullbright.class);
        if(fullbright!=null && fullbright.isToggled()) {
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(texture,-1);
            ci.cancel(); return;
        }
        var optimization=modules.getModule(Optimization.class);
        if(optimization!=null && optimization.isToggled() && optimization.slowerLight.getValue()
                && ++Optimization.lightFrameCounter%4!=0) ci.cancel();
    }
}
