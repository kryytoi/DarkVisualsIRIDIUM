package dev.darkvisuals.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.SwingAnimation;
import dev.darkvisuals.modules.impl.render.ViewModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow protected abstract void swingArm(float swing,PoseStack pose,int sign,HumanoidArm arm);
    @Inject(method="renderArmWithItem",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",shift=At.Shift.AFTER,ordinal=0))
    private void position(AbstractClientPlayer player,float delta,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci) {
        var view=darkvisuals.getInstance().getModuleManager().getModule(ViewModel.class);
        if(view==null || !view.isToggled() || stack.isEmpty() || stack.has(DataComponents.MAP_ID)) return;
        boolean main=hand==InteractionHand.MAIN_HAND;
        float x=main?view.mainX.getValue():view.offX.getValue();
        float y=main?view.mainY.getValue():view.offY.getValue();
        float z=main?view.mainZ.getValue():view.offZ.getValue();
        if(player.getUseItem().getItem()==stack.getItem() && (stack.has(DataComponents.FOOD) || stack.getItem() instanceof PotionItem)) { x=0; z=0; }
        var arm=main?player.getMainArm():player.getMainArm().getOpposite();
        pose.translate(arm==HumanoidArm.LEFT?-x:x,y,z);
    }
    @Redirect(method="renderArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"))
    private void animation(ItemInHandRenderer self,float swing,PoseStack pose,int sign,HumanoidArm arm) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(SwingAnimation.class);
        if(module!=null && module.isToggled() && arm==HumanoidArm.RIGHT) module.renderSwordAnimation(pose,swing,0,arm);
        else swingArm(swing,pose,sign,arm);
    }
}
