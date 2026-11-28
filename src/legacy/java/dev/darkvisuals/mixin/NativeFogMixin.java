package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.*;
import dev.darkvisuals.modules.impl.utility.Optimization;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.Camera;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(FogRenderer.class)
public class NativeFogMixin {
    @Inject(method="computeFogColor",at=@At("RETURN"),cancellable=true)
    private void color(CallbackInfoReturnable<Vector4f> cir) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(CustomFog.class);
        if(module!=null && module.isToggled()) {
            var color=module.getSkyColor();
            cir.setReturnValue(new Vector4f(color.getRed()/255f,color.getGreen()/255f,color.getBlue()/255f,color.getAlpha()/255f));
        }
    }
    @ModifyArgs(method="setupFog",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void distance(Args args) {
        var modules=darkvisuals.getInstance().getModuleManager();
        var fog=modules.getModule(CustomFog.class); var fluid=modules.getModule(NoFluid.class);
        Camera camera=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        if(Optimization.isNoFog() || (fluid!=null && fluid.shouldRemoveFog(camera.getFluidInCamera()))) {
            for(int i=3;i<9;i++) args.set(i,10000f);
        } else if(fog!=null && fog.isToggled()) {
            float end=Math.max(1,fog.getFogDistance());
            args.set(3,end*.6f); args.set(4,end*.6f);
            for(int i=5;i<9;i++) args.set(i,end);
        }
    }
}
