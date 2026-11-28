from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
base=root/'src/legacy/java/dev/darkvisuals'
def write(relative,source):
    p=base/relative; p.parent.mkdir(parents=True,exist_ok=True); p.write_text(source,encoding='utf-8')
def edit(relative,fn):
    p=base/relative; p.write_text(fn(p.read_text(encoding='utf-8-sig')),encoding='utf-8')
for p in (base/'mixin').glob('*.java'):
    s=p.read_text(encoding='utf-8-sig').replace('getUuid()','getUUID()').replace('getProfile().getId()','getProfile().id()').replace('getProfile().getName()','getProfile().name()').replace('copyTransform(', 'copyFrom(')
    p.write_text(s,encoding='utf-8')
write('client/events/impl/EventGameShutdown.java','package dev.darkvisuals.client.events.impl; public final class EventGameShutdown extends dev.darkvisuals.client.events.Event {}\n')
edit('client/util/UserTabBadge.java',lambda s:s.replace('withFont(FONT)','withFont(new net.minecraft.network.chat.FontDescription.Resource(FONT))'))
edit('client/util/render/BoundsCapturingProvider.java',lambda s:s.replace('return new VertexConsumer() {','return new VertexConsumer() {\n            public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }'))
edit('mixin/NativeHudMixin.java',lambda s:s.replace('        dev.darkvisuals.client.managers.ThemeManager.getInstance().renderThemePulse(graphics);\n',''))
write('mixin/ItemEntityRendererMixin.java','''package dev.darkvisuals.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.darkvisuals.modules.impl.render.ItemPhysic;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    @Shadow @Final private RandomSource random;
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void physics(ItemEntityRenderState state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera,CallbackInfo ci) {
        var module=ItemPhysic.get(); if(module==null || !module.isToggled() || state.item.isEmpty()) return;
        pose.pushPose();
        try { pose.translate(0,.06,0); pose.mulPose(Axis.XP.rotationDegrees(-90));
            ItemEntityRenderer.submitMultipleFromCount(pose,nodes,state.lightCoords,state,random);
        } finally { pose.popPose(); }
        ci.cancel();
    }
}
''')
write('mixin/HeldItemRendererMixin.java','''package dev.darkvisuals.mixin;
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
''')
edit('mixin/ItemRendererMixin.java',lambda s:s.replace('MultiBufferSource vertexConsumers','net.minecraft.client.renderer.SubmitNodeCollector vertexConsumers').replace('Lnet/minecraft/client/renderer/MultiBufferSource;','Lnet/minecraft/client/renderer/SubmitNodeCollector;'))
write('mixin/EntityRenderDispatcherMixin.java','''package dev.darkvisuals.mixin;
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
''')
write('mixin/BlockEntityRenderDispatcherMixin.java','''package dev.darkvisuals.mixin;
import dev.darkvisuals.modules.impl.utility.Optimization;
import dev.darkvisuals.compat.LegacyWorldHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    @Inject(method="tryExtractRenderState",at=@At("HEAD"),cancellable=true)
    private void visibility(BlockEntity entity,float delta,net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay,CallbackInfoReturnable<?> cir) {
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().position();
        if(Optimization.shouldCullBlockEntity(entity.getBlockPos(),camera.x,camera.y,camera.z,LegacyWorldHooks.frustum)) cir.setReturnValue(null);
    }
}
''')
write('mixin/ArmorFeatureRendererMixin.java','''package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.NoRender;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(HumanoidArmorLayer.class)
public class ArmorFeatureRendererMixin {
    @Inject(method="submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",at=@At("HEAD"),cancellable=true)
    private void armor(CallbackInfo ci) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(NoRender.class);
        if(module!=null && module.isToggled() && module.armor.getValue()) ci.cancel();
    }
}
''')
write('mixin/LivingEntityRendererMixin.java','''package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.HitColor;
import dev.darkvisuals.client.managers.ThemeManager;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method="getModelTint",at=@At("RETURN"),cancellable=true)
    private void tint(LivingEntityRenderState state,CallbackInfoReturnable<Integer> cir) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(HitColor.class);
        if(module==null || !module.isToggled() || !state.hasRedOverlay) return;
        var color=ThemeManager.getInstance().getCurrentTheme().getBackgroundColor();
        int alpha=Math.clamp((int)(255*module.alpha.getValue()),0,255);
        cir.setReturnValue((alpha<<24)|(color.getRGB()&0xffffff));
        state.hasRedOverlay=false;
    }
}
''')
write('mixin/EntityRendererNameProtectMixin.java','''package dev.darkvisuals.mixin;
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
''')
# These old hooks referenced removed immediate-mode factories. Their behavior is
# supplied by native state extraction and the native armor hook above.
for obsolete in ['FeatureRendererMixin.java','CustomGlintStrengthMixin.java']:
    p=base/'mixin'/obsolete
    p.unlink(missing_ok=True)
print('Adapted native model submissions')
