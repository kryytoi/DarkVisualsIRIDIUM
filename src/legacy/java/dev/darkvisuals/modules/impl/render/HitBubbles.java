package dev.darkvisuals.modules.impl.render;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.util.animations.Animation;
import dev.darkvisuals.client.util.animations.Easing;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.*;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import java.util.Optional;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class HitBubbles extends Module implements ThemeManager.ThemeChangeListener {

    private final NumberSetting size = new NumberSetting("setting.size", 0.5f, 0.2f, 2.0f, 0.05f);
    private final NumberSetting lifeTime = new NumberSetting("setting.lifeTime", 0.8f, 0.2f, 2.0f, 0.05f);

    private static final long GROW_MS = 400L;

    private final Identifier bubbleTex = darkvisuals.id("textures/bubble.png");

    private final List<HitCircle> hitCircles = new CopyOnWriteArrayList<>();
    private final ThemeManager themeManager;
    private Color currentColor;

    public HitBubbles() {
        super("HitBubbles", Category.Render, "module.hitbubbles.description");
        getSettings().add(size);
        getSettings().add(lifeTime);
        this.themeManager = ThemeManager.getInstance();
        this.currentColor = themeManager.getThemeColor();
        themeManager.addThemeChangeListener(this);
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) {
        this.currentColor = theme.getBackgroundColor();
    }

    @Override
    public void onDisable() {
        themeManager.removeThemeChangeListener(this);
        hitCircles.clear();
        super.onDisable();
    }

    @EventHandler
    private void onAttackEntity(EventAttackEntity e) {
        if (fullNullCheck()) return;
        if (e.getTarget() == mc.player) return;
        if (!(e.getTarget() instanceof LivingEntity entity)) return;
        if (!entity.isAlive()) return;
        if (!e.isEffectsAllowed()) return;

        if (!e.canProcess()) return;

        Vec3 hitPos;
        HitResult ch = mc.hitResult;
        if (ch != null && ch.getType() == HitResult.Type.ENTITY) {
            EntityHitResult ehr = (EntityHitResult) ch;
            if (ehr.getEntity() == e.getTarget()) {
                hitPos = ehr.getLocation();
            } else {
                hitPos = computeHitOnEntityAABB(entity);
            }
        } else {
            hitPos = computeHitOnEntityAABB(entity);
        }
        if (hitPos == null) {
            hitPos = entity.position().add(0, entity.getBbHeight() / 2f, 0);
        }

        Vec3 cameraPos = mc.getEntityRenderDispatcher().camera.position();
        Vec3 toCamera = cameraPos.subtract(hitPos).normalize();

        float yaw = (float) Math.toDegrees(Math.atan2(toCamera.z, toCamera.x));

        float pitch = (float) Math.toDegrees(Math.atan2(-toCamera.y, Math.sqrt(toCamera.x * toCamera.x + toCamera.z * toCamera.z)));

        hitCircles.add(new HitCircle(hitPos, (long) (lifeTime.getValue() * 1000), yaw, pitch));
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();

        hitCircles.removeIf(c -> (now - c.spawnTime) > c.ttl);

        for (HitCircle c : hitCircles) {
            long age = now - c.spawnTime;

            c.grow.update(true);
            float growVal = c.grow.getValue();

            float timeFade = (float) Math.pow(1.0 - (age / (float) c.ttl), 0.8);
            float alphaK = Math.max(0f, Math.min(1f, growVal * timeFade));
            int alpha = (int) (255 * alphaK);
            if (alpha <= 2) continue;

            float r = size.getValue() * (0.6f + 0.4f * growVal);

            Color bg = themeManager.getCurrentTheme().getBackgroundColor();
            Color ac = themeManager.getCurrentTheme().getAccentColor();
            float blend = alphaK * 0.9f;
            Color drawColor = new Color(
                    (int) (bg.getRed() + (ac.getRed() - bg.getRed()) * blend),
                    (int) (bg.getGreen() + (ac.getGreen() - bg.getGreen()) * blend),
                    (int) (bg.getBlue() + (ac.getBlue() - bg.getBlue()) * blend),
                    alpha);

            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0, bubbleTex);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ZERO
            );
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(false);

            Vec3 cameraPos = mc.getEntityRenderDispatcher().camera.position();

            double yawRadians = Math.toRadians(c.rotationYaw);
            double pitchRadians = Math.toRadians(c.rotationPitch);

            double cosYaw = Math.cos(yawRadians);
            double sinYaw = Math.sin(yawRadians);
            double cosPitch = Math.cos(pitchRadians);
            double sinPitch = Math.sin(pitchRadians);

            Vec3 forward = new Vec3(
                cosYaw * cosPitch,
                -sinPitch,
                sinYaw * cosPitch
            ).normalize();

            Vec3 worldUp = new Vec3(0, 1, 0);
            Vec3 right = worldUp.cross(forward).normalize();

            Vec3 up = forward.cross(right).normalize();

            Vec3 scaledRight = right.scale(r);
            Vec3 scaledUp = up.scale(r);

            Vec3 topLeft = c.origin.add(scaledUp).subtract(scaledRight);
            Vec3 topRight = c.origin.add(scaledUp).add(scaledRight);
            Vec3 bottomLeft = c.origin.subtract(scaledUp).subtract(scaledRight);
            Vec3 bottomRight = c.origin.subtract(scaledUp).add(scaledRight);

            topLeft = topLeft.subtract(cameraPos);
            topRight = topRight.subtract(cameraPos);
            bottomLeft = bottomLeft.subtract(cameraPos);
            bottomRight = bottomRight.subtract(cameraPos);

            Matrix4f matrix = e.getMatrices().last().pose();
            Tesselator tessellator = Tesselator.getInstance();
            BufferBuilder buffer = tessellator.begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            float red = drawColor.getRed() / 255.0f;
            float green = drawColor.getGreen() / 255.0f;
            float blue = drawColor.getBlue() / 255.0f;
            float alphaValue = drawColor.getAlpha() / 255.0f;

            buffer.addVertex(matrix, (float) bottomLeft.x, (float) bottomLeft.y, (float) bottomLeft.z)
                    .setUv(0.0f, 1.0f).setColor(red, green, blue, alphaValue);
            buffer.addVertex(matrix, (float) bottomRight.x, (float) bottomRight.y, (float) bottomRight.z)
                    .setUv(1.0f, 1.0f).setColor(red, green, blue, alphaValue);
            buffer.addVertex(matrix, (float) topRight.x, (float) topRight.y, (float) topRight.z)
                    .setUv(1.0f, 0.0f).setColor(red, green, blue, alphaValue);
            buffer.addVertex(matrix, (float) topLeft.x, (float) topLeft.y, (float) topLeft.z)
                    .setUv(0.0f, 0.0f).setColor(red, green, blue, alphaValue);

            BufferRenderer.drawWithGlobalProgram(buffer.build());

            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    private Vec3 computeHitOnEntityAABB(LivingEntity entity) {
        Vec3 start = mc.player.getEyePosition();
        Vec3 dir = mc.player.getViewVector(1.0f);
        Vec3 end = start.add(dir.scale(6.0));
        AABB bb = entity.getBoundingBox();
        Optional<Vec3> res = bb.clip(start, end);
        return res.orElse(null);
    }

    private static class HitCircle {
        final Vec3 origin;
        final long spawnTime;
        final long ttl;
        final Animation grow;
        final float rotationYaw;
        final float rotationPitch;

        HitCircle(Vec3 origin, long ttl, float rotationYaw, float rotationPitch) {
            this.origin = origin;
            this.spawnTime = System.currentTimeMillis();
            this.ttl = ttl;
            this.grow = new Animation((int) GROW_MS, 1f, true, Easing.BOTH_SINE);
            this.rotationYaw = rotationYaw;
            this.rotationPitch = rotationPitch;
        }
    }
}
