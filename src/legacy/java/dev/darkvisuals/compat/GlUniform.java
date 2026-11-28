package dev.darkvisuals.compat;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.*;
import org.joml.Matrix4f;

/** One std140 uniform block replaces each former standalone GL uniform. */
public final class GlUniform implements AutoCloseable {
    private final int count;
    private final boolean integer;
    private float[] values;
    private GpuBuffer buffer;
    private boolean dirty=true;
    public GlUniform(int count,boolean integer,float[] initial) { this.count=count; this.integer=integer; values=initial.clone(); }
    public void set(float... values) { this.values=values.clone(); dirty=true; }
    public void set(int value) { set((float)value); }
    public void set(Matrix4f matrix) { set(matrix.get(new float[16])); }
    public void set(float a,float b,float c) { set(new float[]{a,b,c}); }
    public void set(float a,float b,float c,float d) { set(new float[]{a,b,c,d}); }
    public void set(float a,float b) { set(new float[]{a,b}); }
    public void set(float value) { set(new float[]{value}); }
    public void setAndFlip(float a,float b,float c,float d) { set(a,b,c,d); }
    public float[] snapshot() { return values.clone(); }
    public GpuBuffer buffer() {
        var device=com.mojang.blaze3d.systems.RenderSystem.getDevice();
        int size=Math.max(16,((count*4+15)/16)*16);
        if(buffer==null) buffer=device.createBuffer(()->"Dark Iridium legacy uniform",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,size);
        if(dirty) {
            var data=ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder());
            for(int i=0;i<count;i++) { float value=i<values.length?values[i]:0; if(integer) data.putInt((int)value); else data.putFloat(value); }
            while(data.position()<size) data.put((byte)0);
            data.flip(); device.createCommandEncoder().writeToBuffer(buffer.slice(),data); dirty=false;
        }
        return buffer;
    }
    public void close() { if(buffer!=null) buffer.close(); buffer=null; }
}
