package dev.darkvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.NoRender;
import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WalkAnimationState.class)
public abstract class LimbAnimatorMixin {

    @ModifyReturnValue(method = "position()F", at = @At("RETURN"))
    public float getPos(float original) {
        if (darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).isToggled() && darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).limbs.getValue()) return 0;
        else return original;
    }

    @ModifyReturnValue(method = "position(F)F", at = @At("RETURN"))
    public float getPos2(float original) {
        if (darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).isToggled() && darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).limbs.getValue()) return 0;
        else return original;
    }

    @ModifyReturnValue(method = "speed()F", at = @At("RETURN"))
    public float getSpeed(float original) {
        if (darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).isToggled() && darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).limbs.getValue()) return 0;
        else return original;
    }

    @ModifyReturnValue(method = "speed(F)F", at = @At("RETURN"))
    public float getSpeed2(float original) {
        if (darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).isToggled() && darkvisuals.getInstance().getModuleManager().getModule(NoRender.class).limbs.getValue()) return 0;
        else return original;
    }
}
