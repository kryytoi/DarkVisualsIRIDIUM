package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.darkvisuals.client.ChatUtils;
import dev.darkvisuals.client.events.impl.EventKey;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.compat.BufferRenderer;
import dev.darkvisuals.compat.RenderSystem;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.api.Bind;
import dev.darkvisuals.modules.settings.impl.BindSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.Random;

/**
 * 3D-хрумки (пачка хрустящих снеков) с анимациями поедания и крошками.
 */
public class Hrumki extends Module {

    private final BindSetting crunchBind = new BindSetting("Хрумкнуть", new Bind(-1, false));
    private final BindSetting dropBind = new BindSetting("Выкинуть", new Bind(-1, false));
    private final ColorSetting bagColor = new ColorSetting("Цвет пачки", 0xFFF5A623);

    private enum State {
        HOLDING,
        CRUNCHING,
        DROPPED
    }

    private State state = State.HOLDING;
    private long actionStartMs = 0L;
    private boolean secondCrunchPlayed;
    private Vec3 dropStartPos;
    private Vec3 dropVelocity;
    private double groundY;
    private final Random random = new Random();

    public Hrumki() {
        super("Hrumki", Category.Render, "3D Хрумки: пачка снеков с анимацией хруста и крошками");
        getSettings().add(crunchBind);
        getSettings().add(dropBind);
        getSettings().add(bagColor);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        state = State.HOLDING;
        actionStartMs = System.currentTimeMillis();
    }

    @Override
    public void onDisable() {
        state = State.HOLDING;
        dropStartPos = null;
        dropVelocity = null;
        super.onDisable();
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (!isToggled() || fullNullCheck() || mc.screen != null) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        int key = event.getKey();
        if (matches(crunchBind.getValue(), key)) {
            startCrunch();
        } else if (matches(dropBind.getValue(), key)) {
            dropBag();
        }
    }

    private static boolean matches(Bind bind, int key) {
        return bind != null && !bind.isEmpty() && !bind.isMouse() && bind.getKey() == key;
    }

    private void startCrunch() {
        state = State.CRUNCHING;
        actionStartMs = System.currentTimeMillis();
        secondCrunchPlayed = false;
        if (mc.player != null && mc.level != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.9f, 1.15f);
            ChatUtils.sendMessage("§6[Hrumki] §fХрум-хрум!");
        }
    }

    private void dropBag() {
        state = State.DROPPED;
        actionStartMs = System.currentTimeMillis();
        if (mc.player != null && mc.level != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            dropStartPos = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.25));
            dropVelocity = mc.player.getLookAngle().scale(2.1).add(0.0, 1.0, 0.0);
            groundY = mc.player.getY();
            mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7f, 1.3f);
            ChatUtils.sendMessage("§6[Hrumki] §fПачка хрумок выброшена!");
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck() || mc.player == null || mc.level == null) return;
        long elapsed = System.currentTimeMillis() - actionStartMs;

        if (state == State.CRUNCHING) {
            if (elapsed >= 350 && !secondCrunchPlayed) {
                secondCrunchPlayed = true;
                mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.85f, 1.35f);
                Vec3 mouth = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.26)).add(0, -0.1, 0);
                for (int i = 0; i < 8; i++) {
                    mc.level.addParticle(ParticleTypes.CRIT,
                            mouth.x, mouth.y, mouth.z,
                            (random.nextDouble() - 0.5) * 0.14, -0.02 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.14);
                }
            }
            if (elapsed >= 1200) state = State.HOLDING;
        } else if (state == State.DROPPED && elapsed >= 2300) {
            state = State.HOLDING;
            dropStartPos = null;
            dropVelocity = null;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck() || mc.player == null) return;
        PoseStack matrices = event.getMatrices();
        Vec3 camPos = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        if (state == State.DROPPED && dropStartPos != null && dropVelocity != null) {
            float t = (now - actionStartMs) / 1000f;
            double x = dropStartPos.x + dropVelocity.x * t;
            double y = Math.max(groundY + 0.03, dropStartPos.y + dropVelocity.y * t - 0.5 * 8.0 * t * t);
            double z = dropStartPos.z + dropVelocity.z * t;

            matrices.pushPose();
            matrices.translate(x - camPos.x, y - camPos.y, z - camPos.z);
            if (y > groundY + 0.04) {
                matrices.mulPose(Axis.YP.rotationDegrees(t * 420f));
                matrices.mulPose(Axis.XP.rotationDegrees(t * 580f));
            } else {
                matrices.mulPose(Axis.XP.rotationDegrees(85f));
            }
            renderSnackBag(matrices);
            matrices.popPose();
            return;
        }

        if (firstPerson) {
            float camYaw = mc.gameRenderer.getMainCamera().yRot();
            float camPitch = mc.gameRenderer.getMainCamera().xRot();

            matrices.pushPose();
            matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
            matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

            float bob = (float) Math.sin(now / 420.0) * 0.004f;
            matrices.pushPose();
            matrices.translate(-0.24f, -0.22f + bob, -0.39f);
            matrices.mulPose(Axis.YP.rotationDegrees(18f));
            matrices.mulPose(Axis.ZP.rotationDegrees(8f));
            renderSnackBag(matrices);
            matrices.popPose();

            if (state == State.CRUNCHING) {
                float p = Mth.clamp((now - actionStartMs) / 1200f, 0f, 1f);
                float lift = (float) Math.sin(p * Math.PI);
                matrices.pushPose();
                matrices.translate(Mth.lerp(lift, 0.20f, 0.04f), Mth.lerp(lift, -0.18f, -0.07f), Mth.lerp(lift, -0.35f, -0.26f));
                matrices.mulPose(Axis.YP.rotationDegrees(p * 180f));
                renderCrunchyChip(matrices);
                matrices.popPose();
            }

            matrices.popPose();
        } else {
            Vec3 hand = mc.player.getEyePosition().add(0, -0.42, 0).add(mc.player.getLookAngle().scale(0.32));
            matrices.pushPose();
            matrices.translate(hand.x - camPos.x, hand.y - camPos.y, hand.z - camPos.z);
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.player.getYRot()));
            renderSnackBag(matrices);
            matrices.popPose();
        }
    }

    private void renderSnackBag(PoseStack matrices) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f m = matrices.last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        Color c = bagColor.getColor();
        int r = c.getRed();
        int g = c.getGreen();
        int b = c.getBlue();

        // Main snack pouch
        drawBox(buf, m, -0.046f, -0.062f, -0.018f, 0.046f, 0.062f, 0.018f, r, g, b, 255);
        // Top & bottom crimp seals
        drawBox(buf, m, -0.048f, 0.062f, -0.006f, 0.048f, 0.074f, 0.006f, 235, 225, 200, 255);
        drawBox(buf, m, -0.048f, -0.074f, -0.006f, 0.048f, -0.062f, 0.006f, 235, 225, 200, 255);
        // Bold label emblem on front
        drawBox(buf, m, -0.032f, -0.022f, -0.020f, 0.032f, 0.026f, 0.020f, 28, 24, 38, 255);
        drawBox(buf, m, -0.024f, -0.012f, -0.021f, 0.024f, 0.014f, 0.021f, 245, 205, 80, 255);

        BufferRenderer.drawWithGlobalProgram(buf.build());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void renderCrunchyChip(PoseStack matrices) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f m = matrices.last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        drawBox(buf, m, -0.022f, -0.014f, -0.004f, 0.022f, 0.014f, 0.004f, 246, 198, 72, 255);
        BufferRenderer.drawWithGlobalProgram(buf.build());

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void drawBox(BufferBuilder buf, Matrix4f m, float x1, float y1, float z1,
                                float x2, float y2, float z2, int r, int g, int b, int a) {
        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);

        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);

        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);

        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);

        buf.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z1).setColor(r, g, b, a);
        buf.addVertex(m, x1, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x1, y1, z2).setColor(r, g, b, a);

        buf.addVertex(m, x2, y1, z1).setColor(r, g, b, a);
        buf.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buf.addVertex(m, x2, y2, z1).setColor(r, g, b, a);
    }
}
