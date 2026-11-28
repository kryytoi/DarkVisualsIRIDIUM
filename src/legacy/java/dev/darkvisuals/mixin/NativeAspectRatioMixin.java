package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.AspectRatio;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(GameRenderer.class)
public class NativeAspectRatioMixin {
    @ModifyArg(method="getProjectionMatrix",at=@At(value="INVOKE",target="Lorg/joml/Matrix4f;perspective(FFFF)Lorg/joml/Matrix4f;",remap=false),index=1)
    private float aspect(float original) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(AspectRatio.class);
        return module!=null && module.isToggled()?module.getAspectRatio().getValue():original;
    }
}
