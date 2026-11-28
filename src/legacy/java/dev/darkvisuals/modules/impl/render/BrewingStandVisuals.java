package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Camera;
import dev.darkvisuals.compat.ShaderProgramKeys;
import net.minecraft.client.gui.Font;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BrewingStandVisuals extends Module {

    private final NumberSetting uiScale       = new NumberSetting("Размер", 1.0f, 0.5f, 2.0f, 0.05f);
    private final NumberSetting uiHeight      = new NumberSetting("Высота", 1.25f, 0.6f, 2.5f, 0.05f);
    private final NumberSetting orbitSpeed    = new NumberSetting("Орбитальная скорость", 1.0f, 0.0f, 3.0f, 0.1f);
    private final NumberSetting levitation    = new NumberSetting("Левитация", 1.0f, 0.0f, 2.0f, 0.1f);
    private final BooleanSetting showText     = new BooleanSetting("Текст прогресса", true);
    private final BooleanSetting showOrbit    = new BooleanSetting("Орбитальные Партиклы", true);
    private final BooleanSetting showIdle     = new BooleanSetting("Показывать при бездействии", true);

    private static final int   MAX_BREW_TIME   = 400;
    private static final float PIXEL           = 0.0125f;

    private static final float RING_R_IN       = 24f;
    private static final float RING_R_OUT      = 28f;
    private static final float SLOT_ORBIT_R    = 47f;
    private static final float SLOT_BG_R       = 12.5f;
    private static final float PARTICLE_R      = 36f;
    private static final float HEART_HALF      = 8f;
    private static final float TEXT_Y          = -82f;

    private static final float ANGLE_INGREDIENT = 0f;
    private static final float[] ANGLE_POTIONS  = { 230f, 180f, 130f };

    private static final Color COL_ACCENT   = new Color(255, 59, 75);
    private static final Color COL_ACCENT_2 = new Color(255, 120, 130);
    private static final Color COL_DISC     = new Color(14, 14, 20, 135);
    private static final Color COL_SLOT_BG  = new Color(14, 14, 20, 160);
    private static final Color COL_TRACK    = new Color(255, 255, 255, 34);
    private static final Color COL_SLOT_RIM = new Color(255, 255, 255, 48);
    private static final Color COL_PARTICLE = new Color(255, 255, 255, 165);

    private static final Identifier HEART_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/sprites/hud/heart/full.png");

    private final Map<BlockPos, BrewSession> sessions = new ConcurrentHashMap<>();

    public BrewingStandVisuals() {
        super("BrewingStandVisuals", Category.Render, "Плавающий анимированный интерфейс варочной стойки");
        getSettings().add(uiScale);
        getSettings().add(uiHeight);
        getSettings().add(orbitSpeed);
        getSettings().add(levitation);
        getSettings().add(showText);
        getSettings().add(showOrbit);
        getSettings().add(showIdle);
    }

    @Override
    public void onDisable() {
        sessions.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (fullNullCheck()) {
            sessions.clear();
            return;
        }

        if (mc.player.containerMenu instanceof BrewingStandMenu handler) {

            BlockPos pos = resolveStandPos();
            if (pos != null) {
                BrewSession s = sessions.computeIfAbsent(pos.immutable(), BrewSession::new);
                boolean wasBrewing = s.brewTime > 0;

                for (int i = 0; i < 3; i++) s.potions[i] = handler.getSlot(i).getItem().copy();
                s.ingredient = handler.getSlot(3).getItem().copy();
                s.brewTime   = handler.getBrewingTicks();
                s.fuel       = handler.getFuel();

                if (wasBrewing && s.brewTime <= 0) s.finishTime = System.currentTimeMillis();
            }
        } else {

            for (BrewSession s : sessions.values()) {
                if (s.brewTime > 0 && !s.ingredient.isEmpty()) {
                    s.brewTime--;
                    if (s.brewTime <= 0) {
                        s.ingredient.shrink(1);
                        s.finishTime = System.currentTimeMillis();
                    }
                }
            }
        }

        sessions.entrySet().removeIf(en ->
                !(mc.level.getBlockState(en.getKey()).getBlock() instanceof BrewingStandBlock)
                        || mc.player.distanceToSqr(Vec3.atCenterOf(en.getKey())) > 64.0 * 64.0);
    }

    private BlockPos resolveStandPos() {
        if (mc.hitResult instanceof BlockHitResult bhr) {
            BlockPos p = bhr.getBlockPos();
            if (mc.level.getBlockState(p).getBlock() instanceof BrewingStandBlock) return p;
        }
        BlockPos best = null;
        double bestDist = 36.0;
        for (BlockPos p : BlockPos.withinManhattan(mc.player.blockPosition(), 5, 4, 5)) {
            if (mc.level.getBlockState(p).getBlock() instanceof BrewingStandBlock) {
                double d = mc.player.distanceToSqr(Vec3.atCenterOf(p));
                if (d < bestDist) {
                    bestDist = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck() || sessions.isEmpty()) return;

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.position();
        long now = System.currentTimeMillis();
        float time = (now % 1_000_000L) / 1000f;

        for (BrewSession s : sessions.values()) {
            boolean brewing = s.brewTime > 0;
            boolean hasItems = !s.ingredient.isEmpty() || !s.potions[0].isEmpty()
                    || !s.potions[1].isEmpty() || !s.potions[2].isEmpty();
            if (!brewing && !(showIdle.getValue() && hasItems)) continue;

            Vec3 base = Vec3.atCenterOf(s.pos);
            if (cam.distanceToSqr(base) > 48.0 * 48.0) continue;

            renderSession(e.getMatrices(), camera, cam, s, time, now);
        }
    }

    private void renderSession(PoseStack matrices, Camera camera, Vec3 cam,
                               BrewSession s, float time, long now) {
        float sc = uiScale.getValue().floatValue();
        float bobAmp = levitation.getValue().floatValue();

        float appear = Mth.clamp((now - s.createdAt) / 300f, 0f, 1f);
        appear = 1f - (1f - appear) * (1f - appear);

        float target = s.brewTime > 0 ? (MAX_BREW_TIME - s.brewTime) / (float) MAX_BREW_TIME : 0f;
        float dt = Mth.clamp((now - s.lastFrame) / 1000f, 0f, 0.1f);
        s.lastFrame = now;
        s.displayProgress += (target - s.displayProgress) * Math.min(1f, dt * 12f);
        if (Math.abs(target - s.displayProgress) < 0.0005f) s.displayProgress = target;

        float phase = (s.pos.getX() * 31 + s.pos.getZ() * 17) % 7;
        float hover = Mth.sin(time * 1.15f + phase) * 0.035f * bobAmp;

        double x = s.pos.getX() + 0.5 - cam.x;
        double y = s.pos.getY() + uiHeight.getValue().floatValue() + hover - cam.y;
        double z = s.pos.getZ() + 0.5 - cam.z;

        matrices.pushPose();
        matrices.translate(x, y, z);
        matrices.mulPose(camera.rotation());
        matrices.scale(PIXEL * sc, -PIXEL * sc, PIXEL * sc);
        matrices.scale(appear, appear, appear);

        setup2D();

        drawDisc(matrices, 0f, 0f, RING_R_OUT + 3f, withAlpha(COL_DISC, appear));
        drawArc(matrices, 0f, 0f, RING_R_IN, RING_R_OUT, 0f, 360f, withAlpha(COL_TRACK, appear));

        float sweep = s.displayProgress * 360f;
        if (sweep > 0.5f) {
            drawArc(matrices, 0f, 0f, RING_R_IN, RING_R_OUT, 0f, sweep, withAlpha(COL_ACCENT, appear));

            float tipRad = (float) Math.toRadians(sweep);
            float midR = (RING_R_IN + RING_R_OUT) * 0.5f;
            float tx = Mth.sin(tipRad) * midR;
            float ty = -Mth.cos(tipRad) * midR;
            drawDisc(matrices, tx, ty, 6.5f, withAlpha(new Color(255, 59, 75, 70), appear));
            drawDisc(matrices, tx, ty, 3.4f, withAlpha(COL_ACCENT_2, appear));
        }

        if (s.finishTime > 0) {
            float ft = (now - s.finishTime) / 600f;
            if (ft < 1f) {
                float fr = RING_R_OUT + 26f * easeOutCirc(ft);
                int fa = (int) (170 * (1f - ft) * appear);
                drawArc(matrices, 0f, 0f, fr - 1.6f, fr + 1.6f, 0f, 360f,
                        new Color(255, 59, 75, Math.max(0, fa)));
            } else {
                s.finishTime = 0;
            }
        }

        if (showOrbit.getValue()) {
            float speed = orbitSpeed.getValue().floatValue();
            for (int i = 0; i < 3; i++) {
                float a = (float) Math.toRadians(time * 80f * speed + i * 120f);
                drawDisc(matrices, Mth.sin(a) * PARTICLE_R, -Mth.cos(a) * PARTICLE_R,
                        2.1f, withAlpha(COL_PARTICLE, appear));
            }
            for (int i = 0; i < 3; i++) {
                float a = (float) Math.toRadians(-time * 55f * speed + 60f + i * 120f);
                drawDisc(matrices, Mth.sin(a) * (PARTICLE_R - 4.5f), -Mth.cos(a) * (PARTICLE_R - 4.5f),
                        1.5f, withAlpha(new Color(255, 59, 75, 150), appear));
            }
        }

        float pulse = s.brewTime > 0 ? 1f + 0.09f * Mth.sin(time * 6.5f) : 1f;
        drawTexturedQuad(matrices, HEART_TEXTURE, 0f, 0f, HEART_HALF * pulse,
                withAlpha(new Color(255, 255, 255, 255), appear));

        float[] slotX = new float[4];
        float[] slotY = new float[4];
        float bobFreq = 2.35f;

        computeSlot(slotX, slotY, 0, ANGLE_INGREDIENT,
                Mth.sin(time * bobFreq) * 2.6f * bobAmp);

        for (int i = 0; i < 3; i++) {
            computeSlot(slotX, slotY, i + 1, ANGLE_POTIONS[i],
                    Mth.sin(time * bobFreq + 1.7f * (i + 1)) * 2.6f * bobAmp);
        }
        for (int i = 0; i < 4; i++) {
            drawDisc(matrices, slotX[i], slotY[i], SLOT_BG_R, withAlpha(COL_SLOT_BG, appear));
            boolean highlight = s.brewTime > 0 && (i == 0 ? !s.ingredient.isEmpty() : !s.potions[i - 1].isEmpty());
            Color rim = highlight ? new Color(255, 59, 75, 130) : COL_SLOT_RIM;
            drawArc(matrices, slotX[i], slotY[i], SLOT_BG_R - 1.1f, SLOT_BG_R, 0f, 360f, withAlpha(rim, appear));
        }

        cleanup2D();

        drawSlotItem(matrices, s.ingredient, slotX[0], slotY[0]);
        for (int i = 0; i < 3; i++) {
            drawSlotItem(matrices, s.potions[i], slotX[i + 1], slotY[i + 1]);
        }

        if (showText.getValue() && s.brewTime > 0) {
            int pct = Math.round(s.displayProgress * 100f);
            float secondsLeft = s.brewTime / 20f;
            String text = String.format("%d%% - %.1fс", pct, secondsLeft).replace('.', ',');
            drawCenteredText(matrices, text, TEXT_Y, appear);
        }

        matrices.popPose();
    }

    private void computeSlot(float[] xs, float[] ys, int idx, float angleDeg, float bob) {
        float rad = (float) Math.toRadians(angleDeg);
        xs[idx] = Mth.sin(rad) * SLOT_ORBIT_R;
        ys[idx] = -Mth.cos(rad) * SLOT_ORBIT_R + bob;
    }

    private void setup2D() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO);
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
    }

    private void cleanup2D() {
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private void drawArc(PoseStack matrices, float cx, float cy,
                         float rIn, float rOut, float startDeg, float sweepDeg, Color color) {
        if (sweepDeg <= 0f || color.getAlpha() <= 0) return;
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        Matrix4f m = matrices.last().pose();
        int segs = Math.max(6, (int) (sweepDeg / 4f));
        float r = color.getRed() / 255f, g = color.getGreen() / 255f,
                b = color.getBlue() / 255f, a = color.getAlpha() / 255f;

        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= segs; i++) {
            float ang = (float) Math.toRadians(startDeg + sweepDeg * i / segs);
            float sx = Mth.sin(ang), sy = -Mth.cos(ang);
            buf.addVertex(m, cx + sx * rIn, cy + sy * rIn, 0f).setColor(r, g, b, a);
            buf.addVertex(m, cx + sx * rOut, cy + sy * rOut, 0f).setColor(r, g, b, a);
        }
        BufferRenderer.drawWithGlobalProgram(buf.build());
    }

    private void drawDisc(PoseStack matrices, float cx, float cy, float radius, Color color) {
        if (color.getAlpha() <= 0) return;
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        Matrix4f m = matrices.last().pose();
        int segs = Math.max(10, (int) (radius * 2.2f));
        float r = color.getRed() / 255f, g = color.getGreen() / 255f,
                b = color.getBlue() / 255f, a = color.getAlpha() / 255f;

        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        buf.addVertex(m, cx, cy, 0f).setColor(r, g, b, a);
        for (int i = 0; i <= segs; i++) {
            float ang = (float) (Math.PI * 2.0 * i / segs);
            buf.addVertex(m, cx + Mth.sin(ang) * radius, cy - Mth.cos(ang) * radius, 0f)
                    .setColor(r, g, b, a);
        }
        BufferRenderer.drawWithGlobalProgram(buf.build());
    }

    private void drawTexturedQuad(PoseStack matrices, Identifier texture,
                                  float cx, float cy, float half, Color color) {
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.setShaderTexture(0, texture);
        Matrix4f m = matrices.last().pose();
        float r = color.getRed() / 255f, g = color.getGreen() / 255f,
                b = color.getBlue() / 255f, a = color.getAlpha() / 255f;

        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buf.addVertex(m, cx - half, cy - half, 0.5f).setUv(0f, 0f).setColor(r, g, b, a);
        buf.addVertex(m, cx - half, cy + half, 0.5f).setUv(0f, 1f).setColor(r, g, b, a);
        buf.addVertex(m, cx + half, cy + half, 0.5f).setUv(1f, 1f).setColor(r, g, b, a);
        buf.addVertex(m, cx + half, cy - half, 0.5f).setUv(1f, 0f).setColor(r, g, b, a);
        BufferRenderer.drawWithGlobalProgram(buf.build());
    }

    private void drawSlotItem(PoseStack matrices, ItemStack stack, float px, float py) {
        if (stack.isEmpty()) return;
        matrices.pushPose();
        matrices.translate(px, py, 3f);
        matrices.scale(16f, -16f, 16f);

        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
        dev.darkvisuals.compat.LegacyEntities.item(
                stack, ItemDisplayContext.GUI,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                matrices, immediate, mc.level, 0);
        immediate.endBatch();

        matrices.popPose();
    }

    private void drawCenteredText(PoseStack matrices, String text, float yPx, float appear) {
        Font tr = mc.font;
        float width = tr.width(text);

        matrices.pushPose();
        matrices.translate(0f, yPx, 4f);
        Matrix4f m = matrices.last().pose();

        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
        int alpha = (int) (255 * appear);
        int color = (Math.max(4, alpha) << 24) | 0xFFFFFF;
        int bg = ((int) (70 * appear)) << 24;
        tr.drawInBatch(text, -width / 2f, 0f, color, false, m, immediate,
                Font.DisplayMode.SEE_THROUGH, bg, LightTexture.FULL_BRIGHT);
        immediate.endBatch();

        matrices.popPose();
    }

    private static Color withAlpha(Color c, float mul) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Mth.clamp((int) (c.getAlpha() * mul), 0, 255));
    }

    private static float easeOutCirc(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return (float) Math.sqrt(1.0 - (t - 1.0) * (t - 1.0));
    }

    private static final class BrewSession {
        final BlockPos pos;
        final long createdAt = System.currentTimeMillis();

        ItemStack ingredient = ItemStack.EMPTY;
        final ItemStack[] potions = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };

        int brewTime = 0;
        int fuel = 0;

        float displayProgress = 0f;
        long lastFrame = System.currentTimeMillis();
        long finishTime = 0;

        BrewSession(BlockPos pos) {
            this.pos = pos;
        }
    }
}
