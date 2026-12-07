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
 * 3D-газява (газировка) с анимациями встряхивания, питья и пузырьками.
 */
public class Gazjava extends Module {

    private final BindSetting drinkBind = new BindSetting("Попить", new Bind(-1, false));
    private final BindSetting shakeBind = new BindSetting("Встряхнуть", new Bind(-1, false));
    private final BindSetting dropBind = new BindSetting("Выкинуть", new Bind(-1, false));
    private final ColorSetting sodaColor = new ColorSetting("Цвет газявы", 0xFF39D98A);

    private enum State {
        HOLDING,
        SHAKING,
        DRINKING,
        DROPPED
    }

    private State state = State.HOLDING;
    private long actionStartMs = 0L;
    private Vec3 dropStartPos;
    private Vec3 dropVelocity;
    private double groundY;
    private boolean fizzBurstDone;
    private final Random random = new Random();

    public Gazjava() {
        super("Gazjava", Category.Render, "3D Газява с пузырьками, встряхиванием и анимацией питья");
        getSettings().add(drinkBind);
        getSettings().add(shakeBind);
        getSettings().add(dropBind);
        getSettings().add(sodaColor);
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
        if (matches(drinkBind.getValue(), key)) {
            startDrinking();
        } else if (matches(shakeBind.getValue(), key)) {
            startShaking();
        } else if (matches(dropBind.getValue(), key)) {
            dropBottle();
        }
    }

    private static boolean matches(Bind bind, int key) {
        return bind != null && !bind.isEmpty() && !bind.isMouse() && bind.getKey() == key;
    }

    private void startDrinking() {
        state = State.DRINKING;
        actionStartMs = System.currentTimeMillis();
        if (mc.player != null && mc.level != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.9f, 1.05f);
            ChatUtils.sendMessage("§b[Gazjava] §fПшш... освежающая газява!");
        }
    }

    private void startShaking() {
        state = State.SHAKING;
        actionStartMs = System.currentTimeMillis();
        fizzBurstDone = false;
        if (mc.player != null && mc.level != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.8f, 1.3f);
            ChatUtils.sendMessage("§b[Gazjava] §fВстряхиваем газяву...");
        }
    }

    private void dropBottle() {
        state = State.DROPPED;
        actionStartMs = System.currentTimeMillis();
        if (mc.player != null && mc.level != null) {
            mc.player.swing(InteractionHand.MAIN_HAND);
            dropStartPos = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.25));
            dropVelocity = mc.player.getLookAngle().scale(2.4).add(0.0, 1.1, 0.0);
            groundY = mc.player.getY();
            mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7f, 1.2f);
            ChatUtils.sendMessage("§b[Gazjava] §fБутылка газявы улетела!");
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck() || mc.player == null || mc.level == null) return;
        long elapsed = System.currentTimeMillis() - actionStartMs;

        if (state == State.SHAKING) {
            Vec3 hand = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.45)).add(0, -0.2, 0);
            for (int i = 0; i < 3; i++) {
                mc.level.addParticle(ParticleTypes.BUBBLE_POP,
                        hand.x + (random.nextDouble() - 0.5) * 0.18,
                        hand.y + (random.nextDouble() - 0.5) * 0.18,
                        hand.z + (random.nextDouble() - 0.5) * 0.18,
                        (random.nextDouble() - 0.5) * 0.05, 0.06 + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.05);
            }
            if (elapsed > 900 && !fizzBurstDone) {
                fizzBurstDone = true;
                mc.level.playSound(mc.player, mc.player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.5f, 1.8f);
                for (int i = 0; i < 14; i++) {
                    mc.level.addParticle(ParticleTypes.SPLASH,
                            hand.x, hand.y + 0.1, hand.z,
                            (random.nextDouble() - 0.5) * 0.15, 0.18 + random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.15);
                }
            }
            if (elapsed >= 1600) state = State.HOLDING;
        } else if (state == State.DRINKING) {
            if (elapsed % 300 < 60) {
                Vec3 mouth = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.25)).add(0, -0.1, 0);
                mc.level.addParticle(ParticleTypes.BUBBLE_POP, mouth.x, mouth.y, mouth.z,
                        (random.nextDouble() - 0.5) * 0.04, 0.05, (random.nextDouble() - 0.5) * 0.04);
            }
            if (elapsed >= 1800) state = State.HOLDING;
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
            double y = Math.max(groundY + 0.04, dropStartPos.y + dropVelocity.y * t - 0.5 * 8.0 * t * t);
            double z = dropStartPos.z + dropVelocity.z * t;

            matrices.pushPose();
            matrices.translate(x - camPos.x, y - camPos.y, z - camPos.z);
            if (y > groundY + 0.05) {
                matrices.mulPose(Axis.YP.rotationDegrees(t * 480f));
                matrices.mulPose(Axis.XP.rotationDegrees(t * 640f));
            } else {
                matrices.mulPose(Axis.ZP.rotationDegrees(88f));
            }
            renderBottle(matrices);
            matrices.popPose();
            return;
        }

        if (firstPerson) {
            float camYaw = mc.gameRenderer.getMainCamera().yRot();
            float camPitch = mc.gameRenderer.getMainCamera().xRot();

            matrices.pushPose();
            matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
            matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

            float bx = 0.24f;
            float by = -0.22f + (float) Math.sin(now / 420.0) * 0.005f;
            float bz = -0.40f;
            float rotX = 8f;
            float rotZ = -10f;

            if (state == State.SHAKING) {
                float shake = (float) Math.sin((now - actionStartMs) / 32.0);
                by += shake * 0.045f;
                bx += (float) Math.cos((now - actionStartMs) / 45.0) * 0.018f;
                rotX += shake * 22f;
            } else if (state == State.DRINKING) {
                float p = Mth.clamp((now - actionStartMs) / 1800f, 0f, 1f);
                float lift = (float) Math.sin(p * Math.PI);
                bx = Mth.lerp(lift, 0.24f, 0.06f);
                by = Mth.lerp(lift, -0.22f, -0.06f);
                bz = Mth.lerp(lift, -0.40f, -0.28f);
                rotX = Mth.lerp(lift, 8f, -52f);
                rotZ = Mth.lerp(lift, -10f, 16f);
            }

            matrices.pushPose();
            matrices.translate(bx, by, bz);
            matrices.mulPose(Axis.XP.rotationDegrees(rotX));
            matrices.mulPose(Axis.ZP.rotationDegrees(rotZ));
            renderBottle(matrices);
            matrices.popPose();

            matrices.popPose();
        } else {
            Vec3 hand = mc.player.getEyePosition().add(0, -0.42, 0).add(mc.player.getLookAngle().scale(0.32));
            matrices.pushPose();
            matrices.translate(hand.x - camPos.x, hand.y - camPos.y, hand.z - camPos.z);
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.player.getYRot()));
            if (state == State.DRINKING) matrices.mulPose(Axis.XP.rotationDegrees(-48f));
            renderBottle(matrices);
            matrices.popPose();
        }
    }

    private void renderBottle(PoseStack matrices) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f m = matrices.last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        Color c = sodaColor.getColor();
        int r = c.getRed();
        int g = c.getGreen();
        int b = c.getBlue();

        // Main fizzy bottle body
        drawBox(buf, m, -0.032f, -0.065f, -0.032f, 0.032f, 0.055f, 0.032f, r, g, b, 230);
        // Label band
        drawBox(buf, m, -0.034f, -0.025f, -0.034f, 0.034f, 0.015f, 0.034f, 242, 238, 250, 245);
        // Accent stripe on label
        drawBox(buf, m, -0.035f, -0.008f, -0.035f, 0.035f, 0.002f, 0.035f, 28, 24, 38, 255);
        // Bottle neck
        drawBox(buf, m, -0.016f, 0.055f, -0.016f, 0.016f, 0.088f, 0.016f, Math.min(255, r + 25), Math.min(255, g + 25), Math.min(255, b + 25), 215);
        // Bottle cap
        drawBox(buf, m, -0.019f, 0.088f, -0.019f, 0.019f, 0.102f, 0.019f, 245, 245, 250, 255);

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
