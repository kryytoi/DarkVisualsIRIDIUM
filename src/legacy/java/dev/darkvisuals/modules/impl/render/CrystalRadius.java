package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;
import java.awt.Color;

public class CrystalRadius extends Module {

    private final NumberSetting range =
            new NumberSetting("Дистанция", 32f, 8f, 96f, 1f);
    private final NumberSetting radius =
            new NumberSetting("Радиус взрыва", 6f, 1f, 12f, 0.5f);
    private final NumberSetting lineWidth =
            new NumberSetting("Толщина линии", 2f, 0.5f, 5f, 0.5f);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(255, 70, 70, 190).getRGB());

    public CrystalRadius() {
        super("CrystalRadius", Category.Render, "Круг радиуса взрыва кристаллов");
        getSettings().add(range);
        getSettings().add(radius);
        getSettings().add(lineWidth);
        getSettings().add(color);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        float maxRange = range.getValue();
        float r = radius.getValue();
        Color base = color.getColor();
        Vec3 playerPos = mc.player.position();
        long now = System.currentTimeMillis();

        float pulse = 0.8f + 0.2f * (float) Math.sin(now / 300.0);
        Render3D.DEBUG_LINE_WIDTH = lineWidth.getValue();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof EndCrystal)) continue;

            double dist = entity.position().distanceTo(playerPos);
            if (dist > maxRange) continue;

            float fade = 1f - (float) (dist / maxRange) * 0.5f;
            int alpha = (int) (base.getAlpha() * fade * pulse);
            alpha = Math.max(25, Math.min(255, alpha));
            Color c = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);

            drawCircle(entity.getX(), entity.getY(), entity.getZ(), r, c);
        }
    }

    private void drawCircle(double x, double y, double z, double radius, Color color) {
        int segments = 40;
        int rgba = color.getRGB();
        for (int i = 0; i < segments; i++) {
            double a1 = (i / (double) segments) * Math.PI * 2;
            double a2 = ((i + 1) / (double) segments) * Math.PI * 2;
            Vec3 p1 = new Vec3(x + Math.cos(a1) * radius, y, z + Math.sin(a1) * radius);
            Vec3 p2 = new Vec3(x + Math.cos(a2) * radius, y, z + Math.sin(a2) * radius);
            Render3D.drawLine(p1, p2, rgba, lineWidth.getValue());
        }
    }
}
