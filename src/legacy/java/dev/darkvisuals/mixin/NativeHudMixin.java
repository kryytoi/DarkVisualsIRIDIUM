package dev.darkvisuals.mixin;
import com.example.darkiridium.client.hud.HudRenderer;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventRender2D;
import dev.darkvisuals.client.util.renderer.fonts.Fonts;
import dev.darkvisuals.modules.impl.render.*;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(Gui.class)
public class NativeHudMixin {
    @Inject(method="render",at=@At("TAIL"))
    private void render(GuiGraphics graphics,DeltaTracker ticks,CallbackInfo ci) {
        if(net.minecraft.client.Minecraft.getInstance().options.hideGui || !Fonts.load()) return;
        darkvisuals.post(new EventRender2D(graphics,ticks));
    }
    @Inject(method="renderCrosshair",at=@At("HEAD"),cancellable=true)
    private void crosshair(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(Crosshair.class);
        if(module!=null && module.isToggled()) ci.cancel();
    }
    @Inject(method="renderEffects",at=@At("HEAD"),cancellable=true)
    private void effects(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(HudRenderer.replacesVanillaEffects() || (module!=null && module.isToggled() && module.potions.getValue())) ci.cancel();
    }
    @Inject(method="renderScoreboardSidebar",at=@At("HEAD"),cancellable=true)
    private void scoreboard(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.scoreboard.getValue()) ci.cancel();
    }
}
