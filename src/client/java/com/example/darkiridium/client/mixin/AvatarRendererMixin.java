package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.cosmetic.GlassesPreview;
import com.example.darkiridium.client.cosmetic.GlassesState;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("TAIL"))
    private void darkiridium$extractGlasses(Avatar avatar,AvatarRenderState state,float delta,CallbackInfo ci) {
        boolean local = avatar == Minecraft.getInstance().player;
        var cosmetics = (GlassesState) state;
        var preview = Wardrobe.preview();
        cosmetics.darkiridium$wardrobe(local && (!GlassesPreview.extracting() || preview != null && !preview.body())
                        ? (preview != null ? preview : Wardrobe.head()) : null,
                local && (!GlassesPreview.extracting() || preview != null && preview.body())
                        ? (preview != null ? preview : Wardrobe.back()) : null);
        cosmetics.darkiridium$glasses(local && preview == null &&
                (GlassesPreview.extracting() || ClickGuiManager.get().glassesEnabled()));
        ((GlassesState)state).darkiridium$previewAlpha(GlassesPreview.extracting()?GlassesPreview.alpha():1);
        if(GlassesPreview.extracting()) {
            // The try-on shows an upright skin; only this new preview state is modified.
            state.headEquipment=net.minecraft.world.item.ItemStack.EMPTY;
            state.chestEquipment=net.minecraft.world.item.ItemStack.EMPTY;
            state.legsEquipment=net.minecraft.world.item.ItemStack.EMPTY;
            state.feetEquipment=net.minecraft.world.item.ItemStack.EMPTY;
            state.headItem.clear(); state.heldOnHead.clear(); state.wornHeadType=null; state.wornHeadProfile=null;
            state.leftHandItemState.clear(); state.rightHandItemState.clear();
            state.leftHandItemStack=net.minecraft.world.item.ItemStack.EMPTY; state.rightHandItemStack=net.minecraft.world.item.ItemStack.EMPTY;
            state.leftArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
            state.rightArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
            state.pose=net.minecraft.world.entity.Pose.STANDING; state.isCrouching=false; state.isFallFlying=false;
            state.isVisuallySwimming=false; state.isPassenger=false; state.isUsingItem=false; state.isAutoSpinAttack=false;
            state.isInvisible=false; state.isInvisibleToPlayer=false; state.isSpectator=false; state.isUpsideDown=false;
            state.swimAmount=0; state.attackTime=0; state.walkAnimationSpeed=0; state.deathTime=0;
            state.hasRedOverlay=false; state.showCape=false; state.arrowCount=0; state.stingerCount=0;
            state.parrotOnLeftShoulder=null; state.parrotOnRightShoulder=null;
            state.boundingBoxWidth=.6f; state.boundingBoxHeight=1.8f;
        }
    }
}
