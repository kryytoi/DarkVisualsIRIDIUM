package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.NoRender;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ParticleEngine.class)
public class ParticleManagerMixin {
    @Inject(method="extract",at=@At("HEAD"),cancellable=true)
    private void particles(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.particles.getValue()) ci.cancel();
    }
}
