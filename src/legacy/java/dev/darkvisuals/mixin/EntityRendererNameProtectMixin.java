package dev.darkvisuals.mixin;
import dev.darkvisuals.modules.impl.utility.NameProtect;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(EntityRenderer.class)
public class EntityRendererNameProtectMixin {
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void name(Entity entity,EntityRenderState state,float delta,CallbackInfo ci) {
        var module=NameProtect.getInstance();
        if(module!=null && module.isToggled() && state.nameTag!=null)
            state.nameTag=net.minecraft.network.chat.Component.literal(module.replaceNames(state.nameTag.getString()));
    }
}
