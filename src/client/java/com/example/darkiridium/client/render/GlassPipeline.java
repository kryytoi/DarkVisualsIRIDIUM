package com.example.darkiridium.client.render;

import com.example.darkiridium.Darkiridium;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/** Adapted from the supplied GlassPipeline.java, glass.vsh and glass.fsh.
 * Requests run before vanilla GUI batches, so glass never samples its own output.
 */
public final class GlassPipeline {
    private record Shape(float x,float y,float width,float height,float radius,float alpha,int tint,
                         float distortion,float wave,float edge,float shine) {}
    private static RenderPipeline pipeline(String name,String uniform,boolean blend) {
        var builder=RenderPipeline.builder().withLocation(Darkiridium.id("pipeline/"+name))
                .withVertexShader(Darkiridium.id("core/"+name)).withFragmentShader(Darkiridium.id("core/"+name))
                .withVertexFormat(DefaultVertexFormat.EMPTY,VertexFormat.Mode.TRIANGLES)
                .withUniform(uniform,UniformType.UNIFORM_BUFFER).withSampler("Sampler0")
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
        if(blend) builder.withBlend(BlendFunction.TRANSLUCENT);
        return builder.build();
    }
    private static final RenderPipeline GLASS=pipeline("glass","BlurData",true);
    private static final RenderPipeline BLUR=pipeline("glass_blur","BlurDirection",false);
    private static final List<Shape> QUEUE=new ArrayList<>();
    private static final ByteBuffer DATA=ByteBuffer.allocateDirect(160).order(ByteOrder.nativeOrder());
    private static GpuBuffer uniforms,blurUniforms,vertices;
    private static GpuTexture scene,ping,pong;
    private static GpuTextureView sceneView,pingView,pongView;
    private static int cachedWidth,cachedHeight;
    private static boolean failed;
    private GlassPipeline() {}
    public static boolean available() { return !failed; }
    public static void request(float x,float y,float width,float height,float radius,float alpha,int tint,
                               float distortion,float wave,float edge,float shine) {
        if(!failed && alpha>.001f && width>0 && height>0 && QUEUE.size()<128)
            QUEUE.add(new Shape(x,y,width,height,radius,alpha,tint,distortion,wave,edge,shine));
    }
    private static GpuTexture texture(String name,int width,int height,int usage) {
        return RenderSystem.getDevice().createTexture("darkiridium:"+name,usage,TextureFormat.RGBA8,width,height,1,1);
    }
    private static void initialize(int width,int height) {
        var device=RenderSystem.getDevice();
        if(uniforms==null) {
            uniforms=device.createBuffer(()->"darkiridium:glass_uniform",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,160);
            blurUniforms=device.createBuffer(()->"darkiridium:blur_uniform",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,16);
            var dummy=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).putInt(0); dummy.flip();
            vertices=device.createBuffer(()->"darkiridium:glass_vertex",GpuBuffer.USAGE_VERTEX,dummy);
        }
        if(scene!=null && cachedWidth==width && cachedHeight==height) return;
        closeTextures(); cachedWidth=width; cachedHeight=height;
        int sample=GpuTexture.USAGE_TEXTURE_BINDING;
        scene=texture("glass_scene",width,height,sample|GpuTexture.USAGE_COPY_DST);
        ping=texture("glass_ping",Math.max(1,width/2),Math.max(1,height/2),sample|GpuTexture.USAGE_RENDER_ATTACHMENT);
        pong=texture("glass_pong",Math.max(1,width/2),Math.max(1,height/2),sample|GpuTexture.USAGE_RENDER_ATTACHMENT);
        sceneView=device.createTextureView(scene); pingView=device.createTextureView(ping); pongView=device.createTextureView(pong);
    }
    private static void blur(GpuTextureView input,GpuTextureView output,float dx,float dy) {
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        DATA.clear(); DATA.putFloat(dx).putFloat(dy).putFloat(0).putFloat(0).flip();
        encoder.writeToBuffer(blurUniforms.slice(),DATA);
        try(var pass=encoder.createRenderPass(()->"darkiridium:glass_blur",output,OptionalInt.empty())) {
            pass.setPipeline(BLUR); pass.setVertexBuffer(0,vertices);
            pass.setUniform("BlurDirection",blurUniforms);
            pass.bindTexture("Sampler0",input,RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)); pass.draw(0,6);
        }
    }
    public static void renderQueued() {
        if(QUEUE.isEmpty()) return;
        try {
            var client=Minecraft.getInstance(); var target=client.getMainRenderTarget();
            if(target.getColorTexture()==null) return;
            initialize(target.width,target.height);
            var encoder=RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(target.getColorTexture(),scene,0,0,0,0,0,target.width,target.height);
            float guiScale=(float)client.getWindow().getGuiScale();
            blur(sceneView,pingView,guiScale*1.5f/target.width,0);
            blur(pingView,pongView,0,guiScale*.75f/ping.getHeight(0));
            float screenWidth=client.getWindow().getGuiScaledWidth(), screenHeight=client.getWindow().getGuiScaledHeight();
            for(var shape:QUEUE) {
                DATA.clear();
                DATA.putFloat(shape.x).putFloat(shape.y).putFloat(shape.width).putFloat(shape.height);
                DATA.putFloat(screenWidth).putFloat(screenHeight).putFloat(guiScale).putFloat(shape.alpha);
                DATA.putFloat(target.width).putFloat(target.height).putFloat(0).putFloat(0);
                for(int i=0;i<4;i++) DATA.putFloat(shape.radius);
                for(int i=0;i<4;i++) DATA.putFloat(0);
                for(int shift:new int[]{16,8,0,24}) DATA.putFloat((shape.tint>>>shift&255)/255f);
                DATA.putFloat(shape.distortion).putFloat(shape.wave).putFloat(shape.edge).putFloat(shape.shine);
                DATA.putFloat(shape.x).putFloat(shape.y).putFloat(shape.width).putFloat(shape.height);
                for(int i=0;i<4;i++) DATA.putFloat(0);
                DATA.putFloat(1).putFloat(0).putFloat(0).putFloat(0).flip();
                encoder.writeToBuffer(uniforms.slice(),DATA);
                try(var pass=encoder.createRenderPass(()->"darkiridium:glass",target.getColorTextureView(),OptionalInt.empty())) {
                    pass.setPipeline(GLASS); pass.setVertexBuffer(0,vertices); pass.setUniform("BlurData",uniforms);
                    pass.bindTexture("Sampler0",pongView,RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)); pass.draw(0,6);
                }
            }
        } catch(RuntimeException failure) {
            failed=true; Darkiridium.LOGGER.warn("Liquid Glass unavailable; using Default surfaces",failure); close();
        } finally { QUEUE.clear(); }
    }
    private static void closeTextures() {
        if(sceneView!=null) sceneView.close(); if(pingView!=null) pingView.close(); if(pongView!=null) pongView.close();
        if(scene!=null) scene.close(); if(ping!=null) ping.close(); if(pong!=null) pong.close();
        scene=null; ping=null; pong=null; sceneView=null; pingView=null; pongView=null;
    }
    public static void close() {
        QUEUE.clear(); closeTextures();
        if(uniforms!=null) uniforms.close(); if(blurUniforms!=null) blurUniforms.close(); if(vertices!=null) vertices.close();
        uniforms=null; blurUniforms=null; vertices=null;
    }
}
