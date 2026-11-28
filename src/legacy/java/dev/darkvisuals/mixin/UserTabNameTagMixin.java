package dev.darkvisuals.mixin;
import dev.darkvisuals.client.util.UserTabBadge;
import dev.darkvisuals.modules.impl.utility.UserTab;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(EntityRenderer.class)
public class UserTabNameTagMixin {
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void badge(Entity entity,EntityRenderState state,float delta,CallbackInfo ci) {
        var text=state.nameTag;
        UserTab userTab = UserTab.getInstance();
        if (userTab == null || !userTab.isToggled() || !userTab.getShowAboveHead().getValue() || text == null) {
            return;
        }

        if (!userTab.containsDarkVisualsUser(text.getString())) return;

        state.nameTag=UserTabBadge.apply(text);
    }
}
