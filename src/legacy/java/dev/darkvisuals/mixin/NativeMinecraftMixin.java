package dev.darkvisuals.mixin;
import dev.darkvisuals.modules.impl.render.CustomDeathScreen;
import dev.darkvisuals.client.ui.death.DarkDeathScreen;
import dev.darkvisuals.mixin.accessors.IDeathScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.DeathScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public class NativeMinecraftMixin {
    @Inject(method="setScreen",at=@At("HEAD"),cancellable=true)
    private void death(Screen screen,CallbackInfo ci) {
        if(!(screen instanceof DeathScreen) || screen instanceof DarkDeathScreen || !CustomDeathScreen.shouldReplace()) return;
        var access=(IDeathScreenAccessor)screen;
        ci.cancel(); ((Minecraft)(Object)this).setScreen(new DarkDeathScreen(access.darkvisuals$getMessage(),access.darkvisuals$isHardcore()));
    }
}
