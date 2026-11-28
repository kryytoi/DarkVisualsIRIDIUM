package com.example.darkiridium.client.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import java.util.ArrayList;
import java.util.List;

/** One submission preserves the facet and optics drawing order in the deferred GUI renderer. */
public final class GuiMesh implements GuiElementRenderState {
    private record Vertex(float x, float y, int color) {}
    private final List<Vertex> vertices = new ArrayList<>();
    private final Matrix3x2f pose;
    private final ScreenRectangle bounds;

    public GuiMesh(GuiGraphics graphics, int x, int y, int width, int height) {
        this(new Matrix3x2f(graphics.pose()), x, y, width, height);
    }

    GuiMesh(Matrix3x2f matrix, int x, int y, int width, int height) {
        pose = new Matrix3x2f(matrix);
        bounds = new ScreenRectangle(x, y, width, height).transformMaxBounds(pose);
    }

    public void triangle(float ax, float ay, float bx, float by, float cx, float cy, int a, int b, int c) {
        vertices.add(new Vertex(ax, ay, a));
        vertices.add(new Vertex(bx, by, b));
        vertices.add(new Vertex(cx, cy, c));
        vertices.add(new Vertex(cx, cy, c)); // QUADS: a repeated corner forms a triangle.
    }

    void line(float ax, float ay, float bx, float by, float width, int start, int end) {
        float length = (float) Math.hypot(bx - ax, by - ay);
        if (length < 0.001f) return;
        float dx = -(by - ay) * width / (2 * length);
        float dy = (bx - ax) * width / (2 * length);
        vertices.add(new Vertex(ax + dx, ay + dy, start));
        vertices.add(new Vertex(bx + dx, by + dy, end));
        vertices.add(new Vertex(bx - dx, by - dy, end));
        vertices.add(new Vertex(ax - dx, ay - dy, start));
    }

    void halo(float x, float y, float rx, float ry, int centerColor) {
        int clear = centerColor & 0xFFFFFF;
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
            triangle(x, y, x + (float) Math.cos(b) * rx, y + (float) Math.sin(b) * ry,
                    x + (float) Math.cos(a) * rx, y + (float) Math.sin(a) * ry,
                    centerColor, clear, clear);
        }
    }

    void spark(float x, float y, float radius, int color) {
        int clear = color & 0xFFFFFF;
        triangle(x, y - radius, x + radius * 0.6f, y, x, y + radius, clear, color, clear);
        triangle(x, y - radius, x, y + radius, x - radius * 0.6f, y, clear, clear, color);
    }

    int primitiveCount() { return vertices.size() / 4; }

    boolean hasFiniteVertices() {
        return vertices.stream().allMatch(vertex -> Float.isFinite(vertex.x) && Float.isFinite(vertex.y));
    }

    public void disc(float x, float y, float radius, int color) {
        int clear = color & 0xFFFFFF;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, b = (i + 1) * Math.PI / 6;
            float ax = (float) Math.cos(a) * radius, ay = (float) Math.sin(a) * radius;
            float bx = (float) Math.cos(b) * radius, by = (float) Math.sin(b) * radius;
            triangle(x, y, x + ax * .6f, y + ay * .6f, x + bx * .6f, y + by * .6f, color, color, color);
            triangle(x + ax * .6f, y + ay * .6f, x + ax, y + ay, x + bx, y + by, color, clear, clear);
            triangle(x + ax * .6f, y + ay * .6f, x + bx, y + by, x + bx * .6f, y + by * .6f, color, clear, color);
        }
    }

    public void star(float x,float y,float radius,int color,boolean filled) {
        float px=x,py=y-radius;
        for(int i=1;i<=10;i++) {
            double angle=i*Math.PI/5-Math.PI/2;
            float length=i%2==0?radius:radius*.46f;
            float nx=x+(float)Math.cos(angle)*length,ny=y+(float)Math.sin(angle)*length;
            if(filled) triangle(x,y,px,py,nx,ny,color,color,color);
            else line(px,py,nx,ny,.76f,color,color);
            px=nx; py=ny;
        }
    }

    public void submit(GuiGraphics graphics) {
        if (!vertices.isEmpty()) graphics.guiRenderState.submitGuiElement(this);
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (Vertex vertex : vertices) {
            consumer.addVertexWith2DPose(pose, vertex.x, vertex.y).setColor(vertex.color);
        }
    }

    @Override
    public RenderPipeline pipeline() { return RenderPipelines.GUI; }

    @Override
    public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

    @Override
    public ScreenRectangle scissorArea() { return bounds; }

    @Override
    public ScreenRectangle bounds() { return bounds; }
}
