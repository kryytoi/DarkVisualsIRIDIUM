package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.FriendsManager;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;

public class ChinaHat extends Module implements ThemeManager.ThemeChangeListener {

    private final NumberSetting brimRadius = new NumberSetting("setting.brimRadius", 0.7f, 0.3f, 1.4f, 0.05f);
    private final BooleanSetting showFriends = new BooleanSetting("setting.showFriends", true);
    private final NumberSetting opacity = new NumberSetting("setting.opacity", 0.65f, 0.0f, 1.0f, 0.01f);

    private static final int FIXED_SEGMENTS = 96;
    private final ThemeManager themeManager;
    private Color currentColor;

    public ChinaHat() {
        super("ChinaHat", Category.Render, net.minecraft.client.resources.language.I18n.get("module.chinahat.description"));
        getSettings().add(brimRadius);
        getSettings().add(showFriends);
        getSettings().add(opacity);
        this.themeManager = ThemeManager.getInstance();
        this.currentColor = themeManager.getThemeColor();
        themeManager.addThemeChangeListener(this);
    }

    public BooleanSetting getShowFriends() {
        return showFriends;
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) {
        this.currentColor = theme.getBackgroundColor();
    }

    @EventHandler
    public void onThemeChanged(dev.darkvisuals.client.events.impl.EventThemeChanged event) {
        this.currentColor = event.getTheme().getBackgroundColor();
    }

    @Override
    public void onDisable() {
        themeManager.removeThemeChangeListener(this);
        super.onDisable();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;
        float tickDelta = e.getTickDelta();

        PoseStack matrices = e.getMatrices();
        for (Player p : mc.level.players()) {

            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;

            if (p == mc.player) {
                renderHatForPlayer(matrices, p, tickDelta);
                continue;
            }

            if (FriendsManager.checkFriend(p.getGameProfile().name()) && showFriends.getValue()) {
                renderHatForPlayer(matrices, p, tickDelta);
            }
        }
    }

    private void renderHatForPlayer(PoseStack matrices, Player player, float tickDelta) {
        Vec3 pos = player.getPosition(tickDelta);

        matrices.pushPose();

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float eyeHeight = player.getEyeHeight(player.getPose());
        matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);

        float bodyYaw = Mth.lerp(tickDelta, player.yBodyRotO, player.yBodyRot);
        matrices.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-bodyYaw));
        float basePivotY = eyeHeight - 0.15f;
        matrices.translate(0.0, basePivotY, 0.0);
        float headYawAbs = Mth.lerp(tickDelta, player.yHeadRotO, player.yHeadRot);
        float netHeadYaw = headYawAbs - bodyYaw;
        float headPitch = Mth.lerp(tickDelta, player.xRotO, player.getXRot());

        matrices.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-netHeadYaw));
        matrices.mulPose(com.mojang.math.Axis.XP.rotationDegrees(headPitch));
        float baseToCrown = player.isCrouching() ? 0.305f : 0.265f;
        float pitchRad = (float) Math.toRadians(Mth.clamp(headPitch, -90.0f, 90.0f));
        float cosPitch = Mth.clamp((float) Math.cos(pitchRad), 0.0f, 1.0f);
        float tiltFactor = 1.0f - cosPitch;
        float upMul = headPitch < 0.0f ? 1.6f : 1.0f;

        float clearance = 0.03f * cosPitch + (headPitch < 0.0f ? 0.008f * tiltFactor : 0.0f);
        float dynamicOffset = -0.05f + 0.04f + 0.08f * tiltFactor * upMul;
        float forwardOffset = -0.06f * tiltFactor * Math.signum(headPitch) * upMul;
        matrices.translate(0.0, (baseToCrown + clearance) + dynamicOffset, forwardOffset);

        renderConeHatHollow(matrices,
                brimRadius.getValue().floatValue(),
                0.35f,
                ThemeManager.getInstance().getCurrentTheme().getBackgroundColor(),
                FIXED_SEGMENTS);

        matrices.popPose();
    }

    private void renderConeHatHollow(PoseStack matrices, float radius, float height, Color color, int segs) {
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glDisable(GL11.GL_CULL_FACE);

        Matrix4f m = matrices.last().pose();
        Tesselator tess = Tesselator.getInstance();

        float r = color.getRed() / 255f;
        float g = color.getGreen() / 255f;
        float b = color.getBlue() / 255f;

        float tipY = height;
        BufferBuilder coneStrip = tess.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        float tipAlpha = Mth.clamp(opacity.getValue().floatValue(), 0.0f, 1.0f);
        float baseAlpha = Mth.clamp(tipAlpha * 0.7f, 0.0f, 1.0f);
        for (int i = 0; i <= segs; i++) {
            double a = (i / (double) segs) * Math.PI * 2.0;
            float x = (float) (Math.cos(a) * radius);
            float z = (float) (Math.sin(a) * radius);
            coneStrip.addVertex(m, x, 0f, z).setColor(r, g, b, baseAlpha);
            coneStrip.addVertex(m, 0f, tipY, 0f).setColor(r, g, b, tipAlpha);
        }
        BufferRenderer.drawWithGlobalProgram(coneStrip.build());

        GL11.glEnable(GL11.GL_CULL_FACE);
    }
}
