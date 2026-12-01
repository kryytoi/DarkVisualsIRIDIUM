package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import com.example.darkiridium.client.clickgui.GuiStyle;
import com.example.darkiridium.client.render.GlassPipeline;
import org.joml.Vector2f;

final class ClickGuiDrawing {
    private static final int ICON_TEXTURE_SIZE = 192;
    private static GuiStyle style=GuiStyle.DEFAULT;
    private static float opacity=1;
    static void begin(GuiStyle next,float alpha) { style=next; opacity=alpha; }
    static void end() { style=GuiStyle.DEFAULT; opacity=1; }
    static int color(int value) { return IridiumUi.opacity(value,opacity); }
    static float opacity() { return opacity; }
    static void opacity(float value) { opacity=value; }
    private ClickGuiDrawing() {}
    /** Sprite corners and borders are measured in reference pixels, then scaled together. */
    static void rounded(GuiGraphics graphics, ClickGuiLayout.Rect rect, float scale, String shape, int fill, int outline) {
        boolean glass=style==GuiStyle.LIQUID_GLASS && GlassPipeline.available() && !shape.equals("tab");
        float radius = switch(shape) { case "window"->10f; case "group"->7f; case "key"->3f; default->6f; } * scale;
        if(glass && (fill>>>24)>0) {
            var from=graphics.pose().transformPosition(new Vector2f(rect.x(),rect.y()));
            var to=graphics.pose().transformPosition(new Vector2f(rect.right(),rect.bottom()));
            float unit=scale/4*(to.x-from.x)/rect.width();
            int tint=IridiumUi.opacity(fill,shape.equals("window")?.52f:.60f);
            GlassPipeline.request(from.x,from.y,to.x-from.x,to.y-from.y,radius*4*unit/scale,
                    (fill>>>24)/255f*opacity,tint,shape.equals("window")?10:5,3,1.3f*unit,2);
        }
        int pad = 2;
        var mesh = new GuiMesh(graphics, rect.ix() - pad, rect.iy() - pad, rect.iw() + pad * 2, rect.ih() + pad * 2);
        if (!glass && (fill >>> 24) != 0) {
            int fillColor = color(style == GuiStyle.LIQUID_GLASS && shape.equals("tab") ? IridiumUi.opacity(fill, .5f) : fill);
            mesh.roundedRect(rect.x(), rect.y(), rect.width(), rect.height(), radius, fillColor);
        }
        if ((outline >>> 24) != 0) {
            mesh.roundedOutline(rect.x(), rect.y(), rect.width(), rect.height(), radius, Math.max(0.95f, scale * 0.9f), color(outline));
        }
        mesh.submit(graphics);
    }
    static void icon(GuiGraphics graphics, String name, float x, float y, float size, int color) {
        color=color(color);
        if (!java.util.Set.of("eye", "sliders", "layers", "pin", "droplet", "logout", "search", "glasses", "settings").contains(name)) {
            graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(size / 16, size / 16);
            IridiumUi.icon(graphics, name, 0, 0, 16, color); graphics.pose().popMatrix(); return;
        }
        graphics.pose().pushMatrix(); graphics.pose().translate(x, y);
        graphics.pose().scale(size / ICON_TEXTURE_SIZE, size / ICON_TEXTURE_SIZE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, Darkiridium.id("textures/gui/clickgui/" + name + ".png"),
                0, 0, 0, 0, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE,
                ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, color);
        graphics.pose().popMatrix();
    }
    static void separator(GuiGraphics graphics, ClickGuiLayout layout) {
        int x = Math.round(layout.x()), y = Math.round(layout.headerLineY()), w = Math.max(1, Math.round(layout.panel().width()));
        var mesh = new GuiMesh(graphics, x, y, w, 2);
        mesh.rect(x, y, w, Math.max(1f, layout.p(2)), color(0x28EAE7ED));
        mesh.submit(graphics);
    }
}
