package dev.darkvisuals.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;

public final class LegacyEntities {
    private static final net.minecraft.client.renderer.SubmitNodeStorage NODES=new net.minecraft.client.renderer.SubmitNodeStorage();
    private static net.minecraft.client.renderer.feature.FeatureRenderDispatcher features;
    private static final GlUniform PROJECTION=new GlUniform(16,false,new float[16]);
    private LegacyEntities() {}
    private static void initialize() {
        if(features!=null) return;
        var mc=Minecraft.getInstance(); var buffers=mc.renderBuffers();
        features=new net.minecraft.client.renderer.feature.FeatureRenderDispatcher(NODES,mc.getBlockRenderer(),
                buffers.bufferSource(),mc.getAtlasManager(),buffers.outlineBufferSource(),buffers.crumblingBufferSource(),mc.font);
    }
    public static void flush() {
        if(features==null) return;
        features.renderAllFeatures(); Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        features.endFrame(); NODES.endFrame();
    }
    private static void schedule(Runnable submit) {
        initialize();
        var projection=RenderSystem.projectionOverride();
        if(BufferRenderer.isImmediate()) { submit.run(); return; }
        if(projection==null) projection=new org.joml.Matrix4f().setOrtho(0,Minecraft.getInstance().getWindow().getGuiScaledWidth(),Minecraft.getInstance().getWindow().getGuiScaledHeight(),0,0,10000);
        var copy=new org.joml.Matrix4f(projection);
        BufferRenderer.enqueueGui(()->{
            var previous=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrixBuffer();
            var type=com.mojang.blaze3d.systems.RenderSystem.getProjectionType();
            PROJECTION.set(copy);
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(PROJECTION.buffer().slice(),com.mojang.blaze3d.ProjectionType.PERSPECTIVE);
            try { submit.run(); flush(); }
            finally { com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(previous,type); }
        });
    }
    private static PoseStack copy(PoseStack pose) {
        var result=new PoseStack(); result.last().pose().set(pose.last().pose()); result.last().normal().set(pose.last().normal()); return result;
    }
    public static void close() { NODES.clear(); if(features!=null) features.close(); features=null; PROJECTION.close(); }
    public static CameraRenderState camera() {
        var state=new CameraRenderState(); var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
        state.pos=camera.position(); state.blockPos=camera.blockPosition(); state.orientation=camera.rotation(); state.initialized=camera.isInitialized();
        state.entityPos=state.pos; return state;
    }
    public static void render(EntityRenderDispatcher dispatcher,Entity entity,double x,double y,double z,float partial,
                              PoseStack pose,MultiBufferSource.BufferSource buffers,int light) {
        var state=dispatcher.extractEntity(entity,partial); state.lightCoords=light;
        var matrices=copy(pose); var camera=camera();
        schedule(()->dispatcher.submit(state,camera,x,y,z,matrices,NODES));
    }
    public static <S extends EntityRenderState> void preview(EntityRenderer<?, S> renderer,S state,PoseStack pose) {
        var matrices=copy(pose);
        var camera=camera();
        schedule(()->renderer.submit(state,matrices,NODES,camera));
    }
    public static void item(ItemStack stack,ItemDisplayContext display,int light,int overlay,PoseStack pose,
                            MultiBufferSource.BufferSource buffers,net.minecraft.world.level.Level level,int seed) {
        var state=new net.minecraft.client.renderer.item.ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state,stack,display,level,null,seed);
        var matrices=copy(pose); schedule(()->state.submit(matrices,NODES,light,overlay,0));
    }
}
