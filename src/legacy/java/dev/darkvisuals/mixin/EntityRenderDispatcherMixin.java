package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.utility.*;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void visibility(Entity entity,Frustum frustum,double x,double y,double z,CallbackInfoReturnable<Boolean> cir) {
        if(HideACBot.shouldHideEntity(entity)) { cir.setReturnValue(false); return; }
        var module=darkvisuals.getInstance().getModuleManager().getModule(Optimization.class);
        if(module==null || !module.isToggled()) return;
        boolean player=entity instanceof Player,item=entity instanceof ItemEntity;
        if((item && (module.hideItems.getValue() || !module.tryConsumeItemBudget())) ||
           (player && module.hidePlayers.getValue()) || (!player && !item && module.hideEntities.getValue()) ||
           Optimization.shouldCullEntity(entity,x,y,z,frustum)) cir.setReturnValue(false);
    }
}
