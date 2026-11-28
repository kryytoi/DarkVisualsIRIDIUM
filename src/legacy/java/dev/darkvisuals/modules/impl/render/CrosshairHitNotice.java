package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender2D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.awt.Color;

public class CrosshairHitNotice extends Module {

    private static final long FADE_MS = 1200L;

    private final NumberSetting radius    = new NumberSetting("Радиус",     40f,  20f, 100f, 2f);
    private final NumberSetting arcWidth  = new NumberSetting("Ширина арки", 8f,   3f,  25f, 1f);
    private final NumberSetting thickness = new NumberSetting("Толщина",     3f,   1f,   8f, 0.5f);
    private final BooleanSetting arrow    = new BooleanSetting("Стрелка",   true);
    private final ColorSetting colorSetting = new ColorSetting("Цвет", new Color(255, 40, 40, 255).getRGB());

    private boolean  hadDamage    = false;
    private float    lastHealth   = -1f;
    private float    damageAngle  = 0f;
    private long     damageMsTime = -99_999L;

    public CrosshairHitNotice() {
        super("CrosshairHitNotice", Category.Render, "Направленный индикатор откуда прилетел урон");
        getSettings().add(radius);
        getSettings().add(arcWidth);
        getSettings().add(thickness);
        getSettings().add(arrow);
        getSettings().add(colorSetting);
    }

    @Override
    public void onDisable() {
        lastHealth = -1f;
        hadDamage  = false;
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (fullNullCheck()) return;

        float hp = mc.player.getHealth();

        if (lastHealth > 0f && hp < lastHealth - 0.01f) {

            Entity attacker = findClosestAttacker();
            if (attacker != null) {
                Vec3 toAttacker = attacker.position().subtract(mc.player.position());

                float yawRad = (float) Math.toRadians(mc.player.getYRot());
                float dx = (float) toAttacker.x;
                float dz = (float) toAttacker.z;

                float worldAngle = (float) Math.toDegrees(Math.atan2(dx, -dz));

                damageAngle  = worldAngle - mc.player.getYRot();
            } else {

                damageAngle = 0f;
            }
            damageMsTime = System.currentTimeMillis();
            hadDamage    = true;
        }
        lastHealth = hp;
    }

    @EventHandler
    public void onRender2D(EventRender2D event) {
        if (!hadDamage) return;
        long age = System.currentTimeMillis() - damageMsTime;
        if (age < 0 || age > FADE_MS) return;

        float t     = age / (float) FADE_MS;
        float fadeI = Mth.clamp(age / 100f, 0f, 1f);
        float fadeO = Mth.clamp((1f - t) / 0.3f, 0f, 1f);
        float alpha = fadeI * fadeO * fadeI;
        if (alpha <= 0.01f) return;

        PoseStack ms = dev.darkvisuals.compat.GuiPose.stack(event.getContext());
        int cx  = event.getContext().guiWidth()  / 2;
        int cy  = event.getContext().guiHeight() / 2;
        float r = radius.getValue();
        float aw = arcWidth.getValue();
        float lw = thickness.getValue();

        Color base = colorSetting.getColor();

        Color col  = new Color(base.getRed(), base.getGreen(), base.getBlue(),
                (int)(255 * alpha));

        drawDirectionalArc(ms, cx, cy, r, aw, lw, damageAngle, col, alpha);
    }

    private void drawDirectionalArc(PoseStack ms, int cx, int cy,
                                    float radius, float arcDeg, float lineW,
                                    float centerAngleDeg, Color col, float alpha) {
        float startDeg = centerAngleDeg - arcDeg / 2f;
        float endDeg   = centerAngleDeg + arcDeg / 2f;
        int   segments = Math.max(6, (int)(arcDeg / 4));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(dev.darkvisuals.compat.ShaderProgramKeys.POSITION_COLOR);

        int r = col.getRed(), g = col.getGreen(), b = col.getBlue(), a = col.getAlpha();

        float innerR = radius;
        float outerR = radius + lineW;

        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (int i = 0; i < segments; i++) {
            float t0 = i / (float) segments;
            float t1 = (i + 1) / (float) segments;
            float ang0 = (float) Math.toRadians(startDeg + (endDeg - startDeg) * t0);
            float ang1 = (float) Math.toRadians(startDeg + (endDeg - startDeg) * t1);

            int a0 = (int)(a * (t0 < 0.15f ? t0 / 0.15f : t0 > 0.85f ? (1f - t0) / 0.15f : 1f));
            int a1 = (int)(a * (t1 < 0.15f ? t1 / 0.15f : t1 > 0.85f ? (1f - t1) / 0.15f : 1f));

            float ix0 = cx + Mth.sin(ang0) * innerR;
            float iy0 = cy - Mth.cos(ang0) * innerR;
            float ox0 = cx + Mth.sin(ang0) * outerR;
            float oy0 = cy - Mth.cos(ang0) * outerR;
            float ix1 = cx + Mth.sin(ang1) * innerR;
            float iy1 = cy - Mth.cos(ang1) * innerR;
            float ox1 = cx + Mth.sin(ang1) * outerR;
            float oy1 = cy - Mth.cos(ang1) * outerR;

            ms.pushPose();
            org.joml.Matrix4f m4 = ms.last().pose();
            buf.addVertex(m4, ix0, iy0, 0f).setColor(r, g, b, a0);
            buf.addVertex(m4, ox0, oy0, 0f).setColor(r, g, b, a0);
            buf.addVertex(m4, ox1, oy1, 0f).setColor(r, g, b, a1);
            buf.addVertex(m4, ix1, iy1, 0f).setColor(r, g, b, a1);
            ms.popPose();
        }
        BufferRenderer.drawWithGlobalProgram(buf.build());

        if (arrow.getValue()) {
            float midAngle = (float) Math.toRadians(centerAngleDeg);
            float tipR   = outerR + lineW * 2.5f;
            float baseR  = innerR - lineW;
            float sideHalf = lineW * 1.5f;

            float tipX  = cx + Mth.sin(midAngle) * tipR;
            float tipY  = cy - Mth.cos(midAngle) * tipR;

            float perpX = Mth.cos(midAngle) * sideHalf;
            float perpY = Mth.sin(midAngle) * sideHalf;

            float baseX = cx + Mth.sin(midAngle) * baseR;
            float baseY = cy - Mth.cos(midAngle) * baseR;

            BufferBuilder tri = Tesselator.getInstance()
                    .begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            org.joml.Matrix4f m4 = ms.last().pose();
            tri.addVertex(m4, tipX,           tipY,           0f).setColor(r, g, b, a);
            tri.addVertex(m4, baseX + perpX,  baseY + perpY,  0f).setColor(r, g, b, 0);
            tri.addVertex(m4, baseX - perpX,  baseY - perpY,  0f).setColor(r, g, b, 0);
            BufferRenderer.drawWithGlobalProgram(tri.build());
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private Entity findClosestAttacker() {
        Entity closest = null;
        double minDist = 20.0;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent == mc.player) continue;
            if (!(ent instanceof LivingEntity)) continue;
            double d = ent.position().distanceTo(mc.player.position());
            if (d < minDist) { minDist = d; closest = ent; }
        }
        return closest;
    }
}
