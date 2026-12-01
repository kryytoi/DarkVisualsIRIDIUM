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
    private final ScreenRectangle scissor;

    public GuiMesh(GuiGraphics graphics, int x, int y, int width, int height) {
        this(new Matrix3x2f(graphics.pose()), x, y, width, height, graphics.scissorStack.peek());
    }

    GuiMesh(Matrix3x2f matrix, int x, int y, int width, int height) {
        this(matrix, x, y, width, height, null);
    }

    private GuiMesh(Matrix3x2f matrix, int x, int y, int width, int height, ScreenRectangle activeScissor) {
        pose = new Matrix3x2f(matrix);
        bounds = new ScreenRectangle(x, y, width, height).transformMaxBounds(pose);
        scissor = activeScissor != null ? activeScissor : bounds;
    }

    public void triangle(float ax, float ay, float bx, float by, float cx, float cy, int a, int b, int c) {
        vertices.add(new Vertex(ax, ay, a));
        vertices.add(new Vertex(bx, by, b));
        vertices.add(new Vertex(cx, cy, c));
        vertices.add(new Vertex(cx, cy, c)); // QUADS: a repeated corner forms a triangle.
    }

    public void quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy,
                     int ca, int cb, int cc, int cd) {
        vertices.add(new Vertex(ax, ay, ca));
        vertices.add(new Vertex(bx, by, cb));
        vertices.add(new Vertex(cx, cy, cc));
        vertices.add(new Vertex(dx, dy, cd));
    }

    public void rect(float x, float y, float width, float height, int color) {
        if (width <= 0 || height <= 0 || (color >>> 24) == 0) return;
        quad(x, y, x, y + height, x + width, y + height, x + width, y, color, color, color, color);
    }

    public void roundedRect(float x, float y, float width, float height, float radius, int color) {
        if (width <= 0 || height <= 0 || (color >>> 24) == 0) return;
        float r = Math.max(0f, Math.min(radius, Math.min(width, height) * 0.5f));
        if (r < 0.75f) {
            rect(x, y, width, height, color);
            return;
        }
        float aa = 0.65f;
        int clear = color & 0xFFFFFF;
        float x0 = x, x1 = x + r, x2 = x + width - r, x3 = x + width;
        float y0 = y, y1 = y + r, y2 = y + height - r, y3 = y + height;

        // Center and straight edges (non-overlapping so translucent fills stay uniform).
        rect(x1, y1, x2 - x1, y2 - y1, color);
        rect(x1, y0, x2 - x1, r, color);
        rect(x1, y2, x2 - x1, r, color);
        rect(x0, y1, r, y2 - y1, color);
        rect(x2, y1, r, y2 - y1, color);

        // Straight outer anti-alias edges.
        quad(x1, y0 - aa, x1, y0, x2, y0, x2, y0 - aa, clear, color, color, clear);
        quad(x1, y3, x1, y3 + aa, x2, y3 + aa, x2, y3, color, clear, clear, color);
        quad(x0 - aa, y1, x0 - aa, y2, x0, y2, x0, y1, clear, clear, color, color);
        quad(x3, y1, x3, y2, x3 + aa, y2, x3 + aa, y1, color, color, clear, clear);

        // Four rounded corners with smooth radial feather.
        cornerFan(x1, y1, r, aa, Math.PI, Math.PI * 1.5, color, clear);
        cornerFan(x2, y1, r, aa, Math.PI * 1.5, Math.PI * 2.0, color, clear);
        cornerFan(x2, y2, r, aa, 0, Math.PI * 0.5, color, clear);
        cornerFan(x1, y2, r, aa, Math.PI * 0.5, Math.PI, color, clear);
    }

    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int color) {
        if (width <= 0 || height <= 0 || thickness <= 0 || (color >>> 24) == 0) return;
        float t = Math.max(0.9f, thickness);
        float rOuter = Math.max(0f, Math.min(radius, Math.min(width, height) * 0.5f));
        float rInner = Math.max(0f, rOuter - t);
        float x0 = x, x1 = x + rOuter, x2 = x + width - rOuter, x3 = x + width;
        float y0 = y, y1 = y + rOuter, y2 = y + height - rOuter, y3 = y + height;

        // Straight segments.
        if (x2 > x1) {
            rect(x1, y0, x2 - x1, t, color);
            rect(x1, y3 - t, x2 - x1, t, color);
        }
        if (y2 > y1) {
            rect(x0, y1, t, y2 - y1, color);
            rect(x3 - t, y1, t, y2 - y1, color);
        }

        // Corner arcs.
        if (rOuter >= 0.5f) {
            cornerRing(x1, y1, rInner, rOuter, Math.PI, Math.PI * 1.5, color);
            cornerRing(x2, y1, rInner, rOuter, Math.PI * 1.5, Math.PI * 2.0, color);
            cornerRing(x2, y2, rInner, rOuter, 0, Math.PI * 0.5, color);
            cornerRing(x1, y2, rInner, rOuter, Math.PI * 0.5, Math.PI, color);
        }
    }

    private void cornerFan(float cx, float cy, float r, float aa, double from, double to, int color, int clear) {
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            double a = from + (to - from) * i / steps;
            double b = from + (to - from) * (i + 1) / steps;
            float ax = (float) Math.cos(a), ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b), by = (float) Math.sin(b);
            // GUI +Y points down, so increasing angle is clockwise; emit CCW vertices for RenderPipelines.GUI.
            triangle(cx, cy, cx + bx * r, cy + by * r, cx + ax * r, cy + ay * r, color, color, color);
            quad(cx + bx * r, cy + by * r, cx + bx * (r + aa), cy + by * (r + aa),
                    cx + ax * (r + aa), cy + ay * (r + aa), cx + ax * r, cy + ay * r,
                    color, clear, clear, color);
        }
    }

    private void cornerRing(float cx, float cy, float rInner, float rOuter, double from, double to, int color) {
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            double a = from + (to - from) * i / steps;
            double b = from + (to - from) * (i + 1) / steps;
            float ax = (float) Math.cos(a), ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b), by = (float) Math.sin(b);
            quad(cx + bx * rInner, cy + by * rInner, cx + bx * rOuter, cy + by * rOuter,
                    cx + ax * rOuter, cy + ay * rOuter, cx + ax * rInner, cy + ay * rInner,
                    color, color, color, color);
        }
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

    public void ring(float cx, float cy, float radius, float thickness, int color) {
        if (radius <= 0 || thickness <= 0 || (color >>> 24) == 0) return;
        float rInner = Math.max(0f, radius - thickness * 0.5f);
        float rOuter = radius + thickness * 0.5f;
        int steps = 32;
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps, b = (i + 1) * Math.PI * 2 / steps;
            float ax = (float) Math.cos(a), ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b), by = (float) Math.sin(b);
            quad(cx + bx * rInner, cy + by * rInner, cx + bx * rOuter, cy + by * rOuter,
                    cx + ax * rOuter, cy + ay * rOuter, cx + ax * rInner, cy + ay * rInner,
                    color, color, color, color);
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
    public ScreenRectangle scissorArea() { return scissor; }

    @Override
    public ScreenRectangle bounds() { return bounds; }
}
