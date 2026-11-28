package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.FriendsManager;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.util.perf.Perf;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;

public class FriendGlow extends Module {

    private static final int RING_SEGMENTS = 48;

    private final BooleanSetting showRing = new BooleanSetting("Кольцо", true);
    private final BooleanSetting showOutline = new BooleanSetting("Контур хитбокса", true);
    private final BooleanSetting spin = new BooleanSetting("Вращение", true);
    private final NumberSetting ringRadius = new NumberSetting("Радиус кольца", 0.55f, 0.3f, 1.2f, 0.05f);
    private final NumberSetting range = new NumberSetting("Дистанция", 64f, 8f, 128f, 1f);
    private final ColorSetting friendColor =
            new ColorSetting("Цвет друзей", new Color(90, 255, 150, 190).getRGB());
    private final BooleanSetting themeColor = new BooleanSetting("Цвет темы", false);

    public FriendGlow() {
        super("FriendGlow", Category.Render, "Свечение и аура для друзей отдельным цветом");
        getSettings().add(showRing);
        getSettings().add(showOutline);
        getSettings().add(spin);
        getSettings().add(ringRadius);
        getSettings().add(range);
        getSettings().add(themeColor);
        getSettings().add(friendColor);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;
        try (var __ = Perf.scopeCpu("FriendGlow.onRender3D")) {

            Color base = themeColor.getValue()
                    ? ThemeManager.getInstance().getCurrentTheme().getAccentColor()
                    : friendColor.getColor();

            Vec3 cam = mc.gameRenderer.getMainCamera().position();
            float tickDelta = event.getTickDelta();
            long now = System.currentTimeMillis();
            float time = now / 1000f;
            float maxRange = range.getValue();

            PoseStack matrices = event.getMatrices();

            boolean any = false;
            for (Player p : mc.level.players()) {
                if (p == mc.player) continue;
                if (!FriendsManager.checkFriend(p.getGameProfile().name())) continue;

                Vec3 pos = p.getPosition(tickDelta);
                double dist = pos.distanceTo(cam);
                if (dist > maxRange) continue;

                float fade = 1f - Mth.clamp((float) (dist / maxRange), 0f, 1f) * 0.55f;
                Color c = new Color(base.getRed(), base.getGreen(), base.getBlue(),
                        Math.max(20, (int) (base.getAlpha() * fade)));

                if (showRing.getValue()) {
                    drawRing(matrices, cam, pos, c, time);
                    any = true;
                }
                if (showOutline.getValue()) {
                    drawOutline(matrices, cam, p.getBoundingBox(), c);
                    any = true;
                }
            }
        }
    }

    private void drawRing(PoseStack matrices, Vec3 cam, Vec3 pos, Color color, float time) {
        float r = ringRadius.getValue();
        float rot = spin.getValue() ? time * 50f : 0f;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        matrices.pushPose();
        matrices.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y + 0.02), (float) (pos.z - cam.z));

        Matrix4f matrix = matrices.last().pose();
        float inner = r * 0.72f;
        float outer = r;
        float a = color.getAlpha() / 255f;
        float cr = color.getRed() / 255f;
        float cg = color.getGreen() / 255f;
        float cb = color.getBlue() / 255f;

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            float angle = rot * ((float) Math.PI / 180f) + (i / (float) RING_SEGMENTS) * (float) (Math.PI * 2);
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);

            buffer.addVertex(matrix, outer * cos, 0f, outer * sin).setColor(cr, cg, cb, a * 0.15f);
            buffer.addVertex(matrix, inner * cos, 0f, inner * sin).setColor(cr, cg, cb, a * 0.85f);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.build());

        matrices.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawOutline(PoseStack matrices, Vec3 cam, net.minecraft.world.phys.AABB box, Color color) {
        Matrix4f matrix = matrices.last().pose();

        float minX = (float) (box.minX - cam.x);
        float minY = (float) (box.minY - cam.y);
        float minZ = (float) (box.minZ - cam.z);
        float maxX = (float) (box.maxX - cam.x);
        float maxY = (float) (box.maxY - cam.y);
        float maxZ = (float) (box.maxZ - cam.z);

        float r = color.getRed() / 255f;
        float g = color.getGreen() / 255f;
        float b = color.getBlue() / 255f;
        float a = color.getAlpha() / 255f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(buffer.build());

        RenderSystem.depthMask(true);
    }
}
