package dev.darkvisuals.client.util.renderer;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.ui.browser.BrowserCapture;
import dev.darkvisuals.client.util.Wrapper;
import dev.darkvisuals.compat.ShaderProgramKeys;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public class Browser3DRenderer implements Wrapper {

    private static final double MOVING_THRESHOLD_SQ = 0.03 * 0.03;
    private static final double SNAP_DISTANCE_SQ    = 64.0 * 64.0;

    private static final float PX_PER_BLOCK  = 100.0f;
    private static final float FALLBACK_ASPECT = 0.625f;
    private static final float TITLE_BAR     = 26f;

    private static final int PANEL_COLOR      = 0xF20F1116;
    private static final int TITLE_BAR_COLOR  = 0xF21A1D24;
    private static final int BORDER_COLOR     = 0x40FFFFFF;
    private static final int TRAFFIC_RED      = 0xE6FF5F56;
    private static final int TRAFFIC_YELLOW   = 0xE6FFBD2E;
    private static final int TRAFFIC_GREEN    = 0xE627C93F;

    private Vec3 targetPos;
    private Vec3 prevPos;
    private float yaw;
    private float prevYaw;
    private boolean standing;

    public boolean isStanding() { return standing; }

    public void reset() {
        targetPos = null;
        prevPos   = null;
        yaw = 0f; prevYaw = 0f;
        standing  = false;
    }

    public void update(LocalPlayer player, float distance, float followSpeed) {
        boolean moving  = player.getDeltaMovement().lengthSqr() > MOVING_THRESHOLD_SQ;
        Vec3   desired = desiredScreenPos(player, distance, !moving);

        if (targetPos == null
                || targetPos.distanceToSqr(player.getX(), player.getY(), player.getZ()) > SNAP_DISTANCE_SQ) {
            targetPos = desired;
            prevPos   = desired;
            yaw       = facingYaw(desired, player);
            prevYaw   = yaw;
            standing  = !moving;
            return;
        }

        prevPos  = targetPos;
        prevYaw  = yaw;
        standing = !moving;

        float speed = standing ? Math.min(0.8f, followSpeed * 2.0f) : followSpeed;
        targetPos = targetPos.lerp(desired, speed);

        float targetYaw = facingYaw(targetPos, player);
        yaw += Mth.wrapDegrees(targetYaw - yaw) * 0.45f;
    }

    public void render(PoseStack matrices, float tickDelta, BrowserCapture capture, float widthBlocks) {
        if (targetPos == null || mc.player == null || mc.level == null) return;

        Vec3 cam       = mc.gameRenderer.getMainCamera().position();
        Vec3 renderPos = prevPos.lerp(targetPos, tickDelta);
        float renderYaw = Mth.lerp(tickDelta, prevYaw, yaw);

        float pw     = widthBlocks * PX_PER_BLOCK;
        float aspect = FALLBACK_ASPECT;
        if (capture != null && capture.isAvailable() && capture.getHeight() > 0) {
            aspect = (float) capture.getHeight() / capture.getWidth();
        }
        float ph = pw * aspect + TITLE_BAR;

        matrices.pushPose();
        matrices.translate(renderPos.x - cam.x, renderPos.y - cam.y, renderPos.z - cam.z);
        matrices.mulPose(Axis.YP.rotationDegrees(renderYaw));
        matrices.scale(0.01f, -0.01f, 0.01f);

        Color accent = ThemeManager.getInstance().getThemeColor();
        drawChrome(matrices, pw, ph, accent);

        if (capture != null && capture.isAvailable()) {

            int glId = capture.getGlId();
            if (glId > 0) {
                drawCapture(matrices, 1.5f, TITLE_BAR + 1.5f, pw - 3f, ph - TITLE_BAR - 3f, glId);
            }
            drawTitleText(matrices, pw, capture.getWindowTitle());
        } else {
            drawTitleText(matrices, pw, "Браузер не найден");
            drawPlaceholder(matrices, pw, ph, capture);
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        matrices.popPose();
    }

    private Vec3 desiredScreenPos(LocalPlayer player, double distance, boolean front) {
        float yawRad = (float) Math.toRadians(player.yHeadRot);
        Vec3 look   = new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad));
        Vec3 anchor = new Vec3(player.getX(), player.getEyeY() - 0.35, player.getZ());
        if (front) {
            double fd = Math.min(distance * 0.7, 1.75);
            return anchor.add(look.scale(fd));
        }
        return anchor.subtract(look.scale(distance));
    }

    private float facingYaw(Vec3 screenPos, LocalPlayer player) {
        double dx = player.getX() - screenPos.x;
        double dz = player.getZ() - screenPos.z;
        return (float) Math.toDegrees(Math.atan2(dx, dz));
    }

    private void drawChrome(PoseStack matrices, float pw, float ph, Color accent) {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SrcFactor.ONE,       GlStateManager.DstFactor.ZERO);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f m      = matrices.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        quad(bb, m, 0,     0,           pw, ph,            0f,  PANEL_COLOR);
        quad(bb, m, 0,     0,           pw, TITLE_BAR,     0.3f, TITLE_BAR_COLOR);
        quad(bb, m, 0,     TITLE_BAR,   pw, TITLE_BAR + 1.5f, 0.3f, withAlpha(accent, 150));
        quad(bb, m, 11f,   9f,          19f, 17f,           0.4f, TRAFFIC_RED);
        quad(bb, m, 24f,   9f,          32f, 17f,           0.4f, TRAFFIC_YELLOW);
        quad(bb, m, 37f,   9f,          45f, 17f,           0.4f, TRAFFIC_GREEN);
        quad(bb, m, 0,     0,           pw,  1.5f,          0.4f, BORDER_COLOR);
        quad(bb, m, 0,     ph - 1.5f,  pw,  ph,             0.4f, BORDER_COLOR);
        quad(bb, m, 0,     0,           1.5f, ph,            0.4f, BORDER_COLOR);
        quad(bb, m, pw - 1.5f, 0,      pw,  ph,             0.4f, BORDER_COLOR);

        BufferRenderer.drawWithGlobalProgram(bb.build());
    }

    private void drawCapture(PoseStack matrices, float x, float y, float w, float h, int glId) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX);
        RenderSystem.setShaderTexture(0, glId);

        Matrix4f      m  = matrices.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x,     y,     0.2f).setUv(0f, 0f);
        bb.addVertex(m, x + w, y,     0.2f).setUv(1f, 0f);
        bb.addVertex(m, x + w, y + h, 0.2f).setUv(1f, 1f);
        bb.addVertex(m, x,     y + h, 0.2f).setUv(0f, 1f);
        BufferRenderer.drawWithGlobalProgram(bb.build());

        RenderSystem.setShaderTexture(0, 0);
    }

    private void drawTitleText(PoseStack matrices, float pw, String title) {
        matrices.pushPose();
        matrices.translate(0f, 0f, 1f);
        Font                  tr  = mc.font;
        MultiBufferSource.BufferSource vcp = mc.renderBuffers().bufferSource();
        Matrix4f m = matrices.last().pose();
        String   t = tr.plainSubstrByWidth(title, (int)(pw - 70f));
        tr.drawInBatch(t, 54f, 9f, 0xFFC8CDD7, false, m, vcp,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        vcp.endBatch();
        matrices.popPose();
    }

    private void drawPlaceholder(PoseStack matrices, float pw, float ph, BrowserCapture capture) {
        matrices.pushPose();
        matrices.translate(0f, 0f, 1f);
        Font                  tr  = mc.font;
        MultiBufferSource.BufferSource vcp = mc.renderBuffers().bufferSource();
        Matrix4f m     = matrices.last().pose();
        int      light = LightTexture.FULL_BRIGHT;
        Font.DisplayMode layer = Font.DisplayMode.NORMAL;

        String status = capture == null ? null : capture.getSearchStatus();
        String first  = (status == null || status.isBlank()) ? "Браузер не найден" : status;
        first = tr.plainSubstrByWidth(first, (int)(pw - 20f));
        String[] lines = {first, "", "Откройте окно выбранного браузера —",
                "его экран появится здесь автоматически.", "",
                "Браузер выбирается настройкой \"Браузер\" в модуле."};

        float y = TITLE_BAR + (ph - TITLE_BAR) / 2f - lines.length * 6f;
        for (String line : lines) {
            float lw = tr.width(line);
            tr.drawInBatch(line, pw / 2f - lw / 2f, y, 0xFFA9AFB9, false, m, vcp, layer, 0, light);
            y += 12f;
        }
        vcp.endBatch();
        matrices.popPose();
    }

    private static int withAlpha(Color color, int alpha) {
        return (color.getRGB() & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static void quad(BufferBuilder bb, Matrix4f m,
                              float x1, float y1, float x2, float y2, float z, int rgba) {
        bb.addVertex(m, x1, y1, z).setColor(rgba);
        bb.addVertex(m, x2, y1, z).setColor(rgba);
        bb.addVertex(m, x2, y2, z).setColor(rgba);
        bb.addVertex(m, x1, y2, z).setColor(rgba);
    }
}
