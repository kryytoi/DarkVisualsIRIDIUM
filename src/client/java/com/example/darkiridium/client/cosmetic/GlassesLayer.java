package com.example.darkiridium.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class GlassesLayer extends RenderLayer<AvatarRenderState,PlayerModel> {
    private static final CosmeticMeshes.Model MODEL = CosmeticMeshes.glasses();
    private GlassesLayer(AvatarRenderer<?> renderer) { super(renderer); }
    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type,renderer,helper,context)-> {
            if(renderer instanceof AvatarRenderer<?> avatar) helper.register(new GlassesLayer(avatar));
        });
    }
    @Override public void submit(PoseStack pose,SubmitNodeCollector collector,int light,AvatarRenderState state,float yaw,float pitch) {
        if(!((GlassesState)state).darkiridium$glasses() || state.isInvisible || state.isSpectator) return;
        pose.pushPose();
        try {
            getParentModel().head.translateAndRotate(pose);
            float alpha=((GlassesState)state).darkiridium$previewAlpha();
            WardrobeLayer.submit(MODEL, pose, collector, light, alpha);
        } finally { pose.popPose(); }
    }
}
