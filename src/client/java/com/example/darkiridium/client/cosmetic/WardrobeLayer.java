package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.render.SceneMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import java.util.HashMap;
import java.util.Map;

final class WardrobeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final net.minecraft.resources.Identifier TEXTURE = Darkiridium.id("textures/entity/cosmetics/material.png");
    private static final Map<Wardrobe.Item, CosmeticMeshes.Model> CACHE = new HashMap<>();
    private WardrobeLayer(AvatarRenderer<?> renderer) { super(renderer); }

    static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new WardrobeLayer(avatar));
        });
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        GlassesState local = (GlassesState) state;
        draw(local.darkiridium$headItem(), pose, collector, light);
        draw(local.darkiridium$backItem(), pose, collector, light);
    }

    private void draw(Wardrobe.Item item, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (item == null) return;
        var model = CACHE.computeIfAbsent(item, CosmeticMeshes::item);
        pose.pushPose();
        try {
            if (item.body()) getParentModel().body.translateAndRotate(pose);
            else getParentModel().head.translateAndRotate(pose);
            submit(model, pose, collector, light, 1);
        } finally { pose.popPose(); }
    }

    static void submit(CosmeticMeshes.Model model, PoseStack pose, SubmitNodeCollector collector, int light, float opacity) {
        var material = opacity < 1 ? RenderTypes.entityTranslucent(TEXTURE) : RenderTypes.entityCutoutNoCull(TEXTURE);
        collector.submitCustomGeometry(pose, material,
                (transform, vertices) -> SceneMesh.submitEntity(model.solid(), transform, vertices, light, opacity));
        if (!model.glass().isEmpty()) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(TEXTURE),
                    (transform, vertices) -> SceneMesh.submitEntity(model.glass(), transform, vertices, light, opacity));
        }
    }
}
