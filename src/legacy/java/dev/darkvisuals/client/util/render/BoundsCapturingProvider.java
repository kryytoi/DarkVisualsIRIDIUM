package dev.darkvisuals.client.util.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class BoundsCapturingProvider implements MultiBufferSource {
    private final MultiBufferSource delegate;

    public float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
    public float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

    public BoundsCapturingProvider(MultiBufferSource delegate) {
        this.delegate = delegate;
    }

    public boolean hasBounds() {
        return minX <= maxX;
    }

    private void track(float x, float y, float z) {
        if (x < minX) minX = x;
        if (y < minY) minY = y;
        if (z < minZ) minZ = z;
        if (x > maxX) maxX = x;
        if (y > maxY) maxY = y;
        if (z > maxZ) maxZ = z;
    }

    @Override
    public VertexConsumer getBuffer(RenderType layer) {
        VertexConsumer real = delegate.getBuffer(layer);
        return new VertexConsumer() {
            public VertexConsumer setColor(int color) { real.setColor(color); return this; }
            public VertexConsumer setLineWidth(float width) { real.setLineWidth(width); return this; }
            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                track(x, y, z);
                real.addVertex(x, y, z);
                return this;
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                real.setColor(red, green, blue, alpha);
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                real.setUv(u, v);
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                real.setUv1(u, v);
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                real.setUv2(u, v);
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                real.setNormal(x, y, z);
                return this;
            }
        };
    }
}
