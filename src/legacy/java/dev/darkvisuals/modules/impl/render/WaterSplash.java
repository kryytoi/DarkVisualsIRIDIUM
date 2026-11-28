package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.util.animations.Easing;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class WaterSplash extends Module {

    private final NumberSetting range =
            new NumberSetting("Дистанция", 24f, 4f, 64f, 1f);
    private final NumberSetting ringSize =
            new NumberSetting("Размер кольца", 1.0f, 0.4f, 2.5f, 0.1f);
    private final NumberSetting droplets =
            new NumberSetting("Брызги", 8f, 0f, 20f, 1f);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(140, 200, 255, 255).getRGB());

    private final Map<Entity, Boolean> wasInWater = new HashMap<>();
    private final List<Splash> splashes = new ArrayList<>();
    private final List<Droplet> dropletsList = new ArrayList<>();
    private final Random rnd = new Random();

    private static final long SPLASH_TTL_MS = 700L;

    public WaterSplash() {
        super("WaterSplash", Category.Render, "Кольца и брызги, когда сущности входят в воду");
        getSettings().add(range);
        getSettings().add(ringSize);
        getSettings().add(droplets);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        wasInWater.clear();
        splashes.clear();
        dropletsList.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        float maxRange = range.getValue();

        Map<Entity, Boolean> current = new HashMap<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity.position().distanceTo(mc.player.position()) > maxRange) continue;
            boolean inWater = entity.isInWater();
            current.put(entity, inWater);

            Boolean before = wasInWater.get(entity);
            if (inWater && (before == null || !before)) {
                spawnSplash(entity);
            }
        }
        wasInWater.clear();
        wasInWater.putAll(current);

        Iterator<Droplet> dit = dropletsList.iterator();
        while (dit.hasNext()) {
            Droplet d = dit.next();
            long age = System.currentTimeMillis() - d.birth;
            if (age >= d.life) {
                dit.remove();
                continue;
            }
            d.prevPos = d.pos;
            d.vel = d.vel.add(0, -0.03, 0);
            d.pos = d.pos.add(d.vel);
        }

        long now = System.currentTimeMillis();
        splashes.removeIf(s -> now - s.birth >= SPLASH_TTL_MS);
    }

    private void spawnSplash(Entity entity) {

        double surfaceY = entity.getY() + 0.4;
        Vec3 center = new Vec3(entity.getX(), surfaceY, entity.getZ());
        splashes.add(new Splash(center, (float) Mth.clamp(entity.getBbWidth(), 0.4f, 1.5f)));

        int count = (int) (float) droplets.getValue();
        for (int i = 0; i < count; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double sp = 0.06 + rnd.nextDouble() * 0.12;
            dropletsList.add(new Droplet(center,
                    new Vec3(Math.cos(ang) * sp, 0.15 + rnd.nextDouble() * 0.2, Math.sin(ang) * sp)));
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (splashes.isEmpty() && dropletsList.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        Color c = color.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Splash splash : splashes) {
            float t = (now - splash.birth) / (float) SPLASH_TTL_MS;
            float radius = (float) Easing.OUT_QUAD.apply(t) * ringSize.getValue() * splash.width;
            float fade = 1f - t;
            int alpha = (int) (180 * fade);
            if (alpha <= 3 || radius <= 0.01f) continue;

            matrices.pushPose();
            matrices.translate((float) (splash.pos.x - cam.x), (float) (splash.pos.y - cam.y), (float) (splash.pos.z - cam.z));
            Matrix4f matrix = matrices.last().pose();

            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= 32; i++) {
                float angle = (float) (i * (Math.PI * 2.0) / 32);
                float cos = Mth.cos(angle);
                float sin = Mth.sin(angle);
                buffer.addVertex(matrix, cos * radius * 0.5f, 0, sin * radius * 0.5f).setColor(c.getRed(), c.getGreen(), c.getBlue(), 0);
                buffer.addVertex(matrix, cos * radius, 0, sin * radius).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            }
            BufferRenderer.drawWithGlobalProgram(buffer.build());
            matrices.popPose();
        }

        for (Droplet d : dropletsList) {
            float progress = (now - d.birth) / (float) d.life;
            int alpha = (int) (200 * (1f - progress));
            if (alpha <= 3) continue;

            matrices.pushPose();
            matrices.translate((float) (d.pos.x - cam.x), (float) (d.pos.y - cam.y), (float) (d.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));
            Matrix4f matrix = matrices.last().pose();

            float half = 0.03f;
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, -half, half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            BufferRenderer.drawWithGlobalProgram(buffer.build());
            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static final class Splash {
        final Vec3 pos;
        final float width;
        final long birth = System.currentTimeMillis();

        Splash(Vec3 pos, float width) {
            this.pos = pos;
            this.width = width;
        }
    }

    private static final class Droplet {
        Vec3 pos, prevPos, vel;
        final long birth = System.currentTimeMillis();
        final long life = 500 + new Random().nextInt(300);

        Droplet(Vec3 pos, Vec3 vel) {
            this.pos = pos;
            this.prevPos = pos;
            this.vel = vel;
        }
    }
}
