package dev.darkvisuals.mixin;
import dev.darkvisuals.modules.impl.utility.Optimization;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(WeatherEffectRenderer.class)
public class NativeWeatherMixin {
    @Inject(method={"extractRenderState","tickRainParticles"},at=@At("HEAD"),cancellable=true)
    private void hide(CallbackInfo ci) { if(Optimization.isWeatherHidden()) ci.cancel(); }
}
