package dev.darkvisuals.compat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import java.util.*;

/** Captures former GL state as immutable RenderPipeline options for each submission. */
public final class RenderSystem {
    static boolean depth=true,depthWrite=true,cull=true;
    static BlendFunction blend;
    static ShaderProgram shader;
    static final Map<ShaderProgramKey,ShaderProgram> SHADERS=new HashMap<>();
    static final Map<Integer,GpuTextureView> TEXTURES=new HashMap<>();
    private static final Map<GpuTexture,GpuTextureView> OWNED_VIEWS=new IdentityHashMap<>();
    private static final float[] COLOR={1,1,1,1};
    private static float lineWidth=1;
    private static Matrix4f projection;
    static com.mojang.blaze3d.platform.LogicOp logic=com.mojang.blaze3d.platform.LogicOp.NONE;
    private static int[] viewport;
    private static double clearDepth=1;
    private static final GlUniform PROJECTION=new GlUniform(16,false,new float[16]);
    public static void viewport(int x,int y,int width,int height) { viewport=new int[]{x,y,width,height}; }
    static int[] viewport() { return viewport; }
    public static void clearDepth(double value) { clearDepth=value; }
    public static void clear(int flags) {
        if((flags & 256)==0) return;
        double value=clearDepth;
        Runnable clear=()-> {
            var depthTexture=Minecraft.getInstance().getMainRenderTarget().getDepthTexture();
            if(depthTexture!=null)
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(depthTexture,value);
        };
        if(BufferRenderer.isImmediate()) clear.run();
        else BufferRenderer.enqueueGui(clear);
    }
    public static void enableColorLogicOp() { logic=com.mojang.blaze3d.platform.LogicOp.OR_REVERSE; }
    public static void disableColorLogicOp() { logic=com.mojang.blaze3d.platform.LogicOp.NONE; }
    public static void logicOp(GlStateManager.LogicOp operation) { logic=com.mojang.blaze3d.platform.LogicOp.valueOf(operation.name()); }
    public static void enableBlend() { if(blend==null) defaultBlendFunc(); }
    public static void disableBlend() { blend=null; }
    public static void defaultBlendFunc() { blend=BlendFunction.TRANSLUCENT; }
    public static void blendFunc(GlStateManager.SrcFactor src,GlStateManager.DstFactor dst) {
        blend=new BlendFunction(SourceFactor.valueOf(src.name()),DestFactor.valueOf(dst.name()));
    }
    public static void blendFunc(int src,int dst) { blendFuncSeparate(src,dst,src,dst); }
    public static void blendFuncSeparate(int src,int dst,int srcAlpha,int dstAlpha) {
        blend=new BlendFunction(source(src),destination(dst),source(srcAlpha),destination(dstAlpha));
    }
    public static void blendFuncSeparate(GlStateManager.SrcFactor a,GlStateManager.DstFactor b,GlStateManager.SrcFactor c,GlStateManager.DstFactor d) {
        blend=new BlendFunction(SourceFactor.valueOf(a.name()),DestFactor.valueOf(b.name()),SourceFactor.valueOf(c.name()),DestFactor.valueOf(d.name()));
    }
    private static SourceFactor source(int gl) { return SourceFactor.valueOf(factor(gl)); }
    private static DestFactor destination(int gl) { return DestFactor.valueOf(factor(gl)); }
    private static String factor(int gl) {
        return switch(gl) { case 0->"ZERO"; case 1->"ONE"; case 770->"SRC_ALPHA"; case 771->"ONE_MINUS_SRC_ALPHA";
            case 772->"DST_ALPHA"; case 773->"ONE_MINUS_DST_ALPHA"; case 774->"DST_COLOR"; case 775->"ONE_MINUS_DST_COLOR"; default->"ONE"; };
    }
    public static void enableCull() { cull=true; }
    public static void disableCull() { cull=false; }
    public static void enableDepthTest() { depth=true; }
    public static void disableDepthTest() { depth=false; }
    public static void depthMask(boolean value) { depthWrite=value; }
    public static void depthFunc(int value) { depth=value!=519; }
    public static void lineWidth(float value) { lineWidth=value; }
    public static float getShaderLineWidth() { return lineWidth; }
    public static void setShaderColor(float r,float g,float b,float a) { COLOR[0]=r; COLOR[1]=g; COLOR[2]=b; COLOR[3]=a; }
    public static float[] getShaderColor() { return COLOR; }
    public static ShaderProgram setShader(ShaderProgramKey key) { return shader=SHADERS.computeIfAbsent(key,ShaderProgram::new); }
    public static ShaderProgram setShader(ShaderProgram program) { return shader=program; }
    public static ShaderProgram getShader() { return shader; }
    public static void clearShader() { shader=null; }
    public static void setShaderTexture(int slot,Identifier texture) { TEXTURES.put(slot,Minecraft.getInstance().getTextureManager().getTexture(texture).getTextureView()); }
    public static void setShaderTexture(int slot,GpuTextureView texture) { if(texture==null) TEXTURES.remove(slot); else TEXTURES.put(slot,texture); }
    public static void setShaderTexture(int slot,GpuTexture texture) {
        if(texture==null) { TEXTURES.remove(slot); return; }
        setShaderTexture(slot,OWNED_VIEWS.computeIfAbsent(texture,t->com.mojang.blaze3d.systems.RenderSystem.getDevice().createTextureView(t)));
    }
    public static void setShaderTexture(int slot,int id) {
        if(id==0) TEXTURES.remove(slot);
        else setShaderTexture(slot,dev.darkvisuals.compat.TextureIds.view(id));
    }
    public static int getShaderTexture(int slot) { return TextureIds.id(TEXTURES.get(slot)); }
    public static Matrix4fStack getModelViewStack() { return com.mojang.blaze3d.systems.RenderSystem.getModelViewStack(); }
    public static Matrix4f getProjectionMatrix() {
        if(projection!=null) return projection;
        return Minecraft.getInstance().gameRenderer.getProjectionMatrix(Minecraft.getInstance().options.fov().get().floatValue());
    }
    public static com.mojang.blaze3d.ProjectionType getProjectionType() { return com.mojang.blaze3d.systems.RenderSystem.getProjectionType(); }
    public static void setProjectionMatrix(Matrix4f matrix,com.mojang.blaze3d.ProjectionType type) { projection=new Matrix4f(matrix); }
    public static void resetProjection() { projection=null; viewport=null; }
    static Matrix4f projectionOverride() {
        if(projection==null || viewport==null) return projection;
        var target=Minecraft.getInstance().getMainRenderTarget();
        return new Matrix4f().translate((2f*viewport[0]+viewport[2])/target.width-1,(2f*viewport[1]+viewport[3])/target.height-1,0)
                .scale(viewport[2]/(float)target.width,viewport[3]/(float)target.height,1).mul(projection);
    }
    static com.mojang.blaze3d.buffers.GpuBufferSlice projectionBuffer() { PROJECTION.set(projectionOverride()); return PROJECTION.buffer().slice(); }
    public static void recordRenderCall(Runnable call) { Minecraft.getInstance().execute(call); }
    public static void close() {
        BufferRenderer.discard();
        SHADERS.values().forEach(ShaderProgram::close); SHADERS.clear();
        OWNED_VIEWS.values().forEach(GpuTextureView::close); OWNED_VIEWS.clear(); TEXTURES.clear();
        PROJECTION.close(); TextureIds.clear();
    }
}
