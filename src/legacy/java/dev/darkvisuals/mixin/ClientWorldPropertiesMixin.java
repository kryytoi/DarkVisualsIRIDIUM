package dev.darkvisuals.mixin;

import dev.darkvisuals.modules.impl.render.TimeChanger;
import net.minecraft.client.multiplayer.ClientLevel;
import dev.darkvisuals.darkvisuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientWorldPropertiesMixin  {

    @Shadow private long dayTime;

    @Inject(method = "setDayTime", at = @At("HEAD"), cancellable = true)
    public void setDayTimeHook(long dayTime, CallbackInfo ci) {
        TimeChanger tweaks = darkvisuals.getInstance().getModuleManager().getModule(TimeChanger.class);
        if (tweaks.isToggled()) {
            this.dayTime = (long) (tweaks.Time.getValue() * 1000L);
            ci.cancel();
        }
    }
}
