package dev.darkvisuals.compat;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.*;

/** GUI extraction records geometry and uniforms; drawing happens once the native GUI is ready. */
public final class BufferRenderer {
    private static final ArrayDeque<GuiSubmission> QUEUED=new ArrayDeque<>();
    private static final GlUniform PROJECTION=new GlUniform(16,false,new float[16]);
    private static boolean immediate;
    private static Clip guiClip;
    private record Clip(int x, int y, int right, int top) {
        Clip intersect(Clip other) {
            return new Clip(Math.max(x, other.x), Math.max(y, other.y),
                    Math.min(right, other.right), Math.min(top, other.top));
        }
    }
    public static void clipGui(GuiGraphics graphics, float left, float top, float right, float bottom, Runnable draw) {
        var target = Minecraft.getInstance().getMainRenderTarget();
        float sx = target.width / (float) graphics.guiWidth(), sy = target.height / (float) graphics.guiHeight();
        Clip previous = guiClip;
        var clip = new Clip((int) Math.ceil(left * sx), target.height - (int) Math.floor(bottom * sy),
                (int) Math.floor(right * sx), target.height - (int) Math.ceil(top * sy));
        guiClip = previous == null ? clip : previous.intersect(clip);
        try { draw.run(); }
        finally { guiClip = previous; }
    }
    private interface GuiSubmission {
        void render();
        default void discard() {}
    }
    private record Draw(MeshData mesh,ShaderProgram shader,RenderPipeline pipeline,Matrix4f model,
                        Matrix4f projection,float[] color,Map<String,float[]> uniforms,
                        Map<Integer,GpuTextureView> textures,Clip clip) implements GuiSubmission {
        public void render() { BufferRenderer.render(this); }
        public void discard() { mesh.close(); }
    }
    private BufferRenderer() {}
    public static void immediate(boolean value) { immediate=value; }
    public static boolean isImmediate() { return immediate; }
    static void enqueueGui(Runnable draw) { enqueue(draw::run); }
    private static void enqueue(GuiSubmission draw) {
        if(QUEUED.size()>=4096) {
            draw.discard();
            throw new IllegalStateException("Legacy GUI submission limit exceeded");
        }
        QUEUED.addLast(draw);
    }
    public static void drawWithGlobalProgram(MeshData mesh) {
        if(mesh==null) return;
        var shader=RenderSystem.getShader();
        if(shader==null) { mesh.close(); throw new IllegalStateException("No legacy shader selected"); }
        var state=mesh.drawState();
        var uniforms=new LinkedHashMap<String,float[]>();
        shader.uniforms().forEach((name,value)->uniforms.put(name,value.snapshot()));
        Matrix4f projection=RenderSystem.projectionOverride();
        if(projection!=null) projection=new Matrix4f(projection);
        else if(!immediate) {
            var window=Minecraft.getInstance().getWindow();
            projection=new Matrix4f().setOrtho(0,window.getGuiScaledWidth(),window.getGuiScaledHeight(),0,0,10000);
        }
        Clip clip = immediate ? null : guiClip;
        int[] viewport = RenderSystem.viewport();
        if (viewport != null) {
            var viewportClip = new Clip(viewport[0], viewport[1], viewport[0] + viewport[2], viewport[1] + viewport[3]);
            clip = clip == null ? viewportClip : clip.intersect(viewportClip);
        }
        if (clip != null && (clip.right <= clip.x || clip.top <= clip.y)) { mesh.close(); return; }
        Draw draw=new Draw(mesh,shader,shader.pipeline(state.format(),state.mode()),
                new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix()),projection,
                RenderSystem.getShaderColor().clone(),uniforms,new HashMap<>(RenderSystem.TEXTURES),clip);
        if(immediate) render(draw);
        else enqueue(draw);
    }
    public static void draw(MeshData mesh) { drawWithGlobalProgram(mesh); }
    public static void flush() {
        try { while(!QUEUED.isEmpty()) QUEUED.removeFirst().render(); }
        finally { discard(); }
    }
    public static void discard() { while(!QUEUED.isEmpty()) QUEUED.removeFirst().discard(); }
    public static void close() { discard(); PROJECTION.close(); }
    private static void render(Draw draw) {
        try(var mesh=draw.mesh) {
            var state=mesh.drawState(); var format=state.format();
            var vertexBuffer=format.uploadImmediateVertexBuffer(mesh.vertexBuffer());
            var indices=com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(state.mode());
            var indexBuffer=mesh.indexBuffer()!=null?format.uploadImmediateIndexBuffer(mesh.indexBuffer()):indices.getBuffer(state.indexCount());
            var indexType=mesh.indexBuffer()!=null?state.indexType():indices.type();
            var nativeSystem=com.mojang.blaze3d.systems.RenderSystem.getDevice();
            var transform=com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms().writeTransform(
                    draw.model,new Vector4f(draw.color),new Vector3f(),new Matrix4f());
            // Buffer uploads must finish before opening a render pass on the 1.21.11 encoder.
            var preparedUniforms=new LinkedHashMap<String,com.mojang.blaze3d.buffers.GpuBufferSlice>();
            if(draw.projection!=null) {
                PROJECTION.set(draw.projection);
                preparedUniforms.put("Projection",PROJECTION.buffer().slice());
            }
            for(var entry:draw.shader.uniforms().entrySet()) {
                String name=entry.getKey(); var uniform=entry.getValue();
                if(name.equals("ProjMat") && draw.projection==null)
                    preparedUniforms.put("ProjMatData",com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrixBuffer());
                else {
                    if(name.equals("ProjMat")) uniform.set(draw.projection);
                    else if(name.equals("ModelViewMat")) uniform.set(draw.model);
                    else if(name.equals("ColorModulator")) uniform.set(draw.color);
                    else uniform.set(draw.uniforms.get(name));
                    preparedUniforms.put(name+"Data",uniform.buffer().slice());
                }
            }
            var target=Minecraft.getInstance().getMainRenderTarget();
            try(var pass=nativeSystem.createCommandEncoder().createRenderPass(()->"Dark Iridium migrated effect",
                    target.getColorTextureView(),OptionalInt.empty(),target.getDepthTextureView(),OptionalDouble.empty())) {
                pass.setPipeline(draw.pipeline);
                if(draw.clip!=null)
                    pass.enableScissor(draw.clip.x, draw.clip.y, draw.clip.right - draw.clip.x, draw.clip.top - draw.clip.y);
                com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms",transform);
                preparedUniforms.forEach(pass::setUniform);
                for(int slot=0;slot<draw.shader.samplers().size();slot++) {
                    var texture=draw.textures.get(slot);
                    if(texture!=null) pass.bindTexture(draw.shader.samplers().get(slot),texture,
                            com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                }
                pass.setVertexBuffer(0,vertexBuffer); pass.setIndexBuffer(indexBuffer,indexType);
                pass.drawIndexed(0,0,state.indexCount(),1);
            }
        }
    }
}
