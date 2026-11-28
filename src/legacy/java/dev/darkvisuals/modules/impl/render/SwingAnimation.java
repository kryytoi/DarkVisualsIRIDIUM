package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ListSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public class SwingAnimation extends Module {

    private static final SwingAnimation INSTANCE = new SwingAnimation();

    private final BooleanSetting modeNormal = new BooleanSetting("mode.normal", true, () -> false);
    private final BooleanSetting modeFirst = new BooleanSetting("mode.first", false, () -> false);
    private final BooleanSetting modeSecond = new BooleanSetting("mode.second", false, () -> false);
    private final BooleanSetting modeThird = new BooleanSetting("mode.third", false, () -> false);
    private final BooleanSetting modeFourth = new BooleanSetting("mode.fourth", false, () -> false);
    private final BooleanSetting modeSixth = new BooleanSetting("mode.sixth", false, () -> false);
    private final BooleanSetting modeSeventh = new BooleanSetting("mode.seventh", false, () -> false);
    private final BooleanSetting modeCustom = new BooleanSetting("mode.custom", false, () -> false);

    private final ListSetting animationMode = new ListSetting(
            I18n.get("setting.animationMode"), true,
            modeNormal, modeFirst, modeSecond, modeThird, modeFourth,
            modeSixth, modeSeventh, modeCustom
    );

    private final NumberSetting swingPower = new NumberSetting("setting.swingPower", 5.0f, 1.0f, 10.0f, 0.05f);
    private static final float scale = 0.5f;

    private final NumberSetting customTranslateX = new NumberSetting(
            "custom.translateX", 0.0f, -2.0f, 2.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customTranslateY = new NumberSetting(
            "custom.translateY", 0.0f, -2.0f, 2.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customTranslateZ = new NumberSetting(
            "custom.translateZ", 0.0f, -2.0f, 2.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customRotateX = new NumberSetting(
            "custom.rotateX", 0.0f, -360.0f, 360.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customRotateY = new NumberSetting(
            "custom.rotateY", 0.0f, -360.0f, 360.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customRotateZ = new NumberSetting(
            "custom.rotateZ", 0.0f, -360.0f, 360.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customScaleX = new NumberSetting(
            "custom.scaleX", 1.0f, 0.1f, 3.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customScaleY = new NumberSetting(
            "custom.scaleY", 1.0f, 0.1f, 3.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customScaleZ = new NumberSetting(
            "custom.scaleZ", 1.0f, 0.1f, 3.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );

    private final NumberSetting customBaseYaw = new NumberSetting(
            "custom.baseYaw", 0.0f, -180.0f, 180.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customBasePitch = new NumberSetting(
            "custom.basePitch", 0.0f, -180.0f, 180.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customBaseRoll = new NumberSetting(
            "custom.baseRoll", 0.0f, -180.0f, 180.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final BooleanSetting customIdleRotate = new BooleanSetting(
            "custom.idleRotate", false,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue()
    );
    private final NumberSetting customIdleRotateSpeedX = new NumberSetting(
            "custom.idleRotateSpeedX", 0.0f, -720.0f, 720.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue() && customIdleRotate.getValue()
    );
    private final NumberSetting customIdleRotateSpeedY = new NumberSetting(
            "custom.idleRotateSpeedY", 90.0f, -720.0f, 720.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue() && customIdleRotate.getValue()
    );
    private final NumberSetting customIdleRotateSpeedZ = new NumberSetting(
            "custom.idleRotateSpeedZ", 0.0f, -720.0f, 720.0f, 0.01f,
            () -> animationMode.getName("mode.custom") != null && animationMode.getName("mode.custom").getValue() && customIdleRotate.getValue()
    );

    public SwingAnimation() {
        super("SwingAnimation", Category.Render, I18n.get("module.swinganimation.description"));
        getSettings().add(swingPower);
        getSettings().add(customTranslateX);
        getSettings().add(customTranslateY);
        getSettings().add(customTranslateZ);
        getSettings().add(customRotateX);
        getSettings().add(customRotateY);
        getSettings().add(customRotateZ);
        getSettings().add(customScaleX);
        getSettings().add(customScaleY);
        getSettings().add(customScaleZ);
        getSettings().add(customBaseYaw);
        getSettings().add(customBasePitch);
        getSettings().add(customBaseRoll);
        getSettings().add(customIdleRotate);
        getSettings().add(customIdleRotateSpeedX);
        getSettings().add(customIdleRotateSpeedY);
        getSettings().add(customIdleRotateSpeedZ);
    }

    public void renderSwordAnimation(PoseStack matrices, float swingProgress, float equipProgress, HumanoidArm arm) {

        BooleanSetting activeMode = animationMode.getToggled().stream().findFirst().orElse(modeNormal);
        if (animationMode.getToggled().size() > 1) {

            BooleanSetting finalActiveMode = activeMode;
            animationMode.getValue().forEach(setting -> {
                if (setting != finalActiveMode) {
                    setting.setValue(false);
                }
            });
        } else if (animationMode.getToggled().isEmpty()) {

            modeNormal.setValue(true);
            activeMode = modeNormal;
        }

        float power = swingPower.getValue().floatValue();
        float anim = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
        float scaleValue = scale;

        switch (activeMode.getName()) {
            case "mode.normal" -> {
                matrices.translate(0.56F, -0.52F, -0.72F);
                float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                matrices.mulPose(Axis.XP.rotationDegrees(g * -60.0F * power / 5.0f));
                matrices.mulPose(Axis.YP.rotationDegrees(g * -30.0F * power / 5.0f));
            }
            case "mode.first" -> {
                if (swingProgress > 0) {
                    float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                    matrices.translate(0.56F, equipProgress * -0.2f - 0.5F, -0.7F);
                    matrices.mulPose(Axis.YP.rotationDegrees(45));
                    matrices.mulPose(Axis.XP.rotationDegrees(g * -85.0F * power / 5.0f));
                    matrices.translate(-0.1F, 0.28F, 0.2F);
                    matrices.mulPose(Axis.XP.rotationDegrees(-85.0F));
                } else {
                    float n = -0.4f * Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                    float m = 0.2f * Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI * 2);
                    float f1 = -0.2f * Mth.sin(swingProgress * (float) Math.PI);
                    matrices.translate(n, m, f1);
                    applyEquipOffset(matrices, arm, equipProgress);
                    applySwingOffset(matrices, arm, swingProgress);
                }
            }
            case "mode.second" -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                applyEquipOffset(matrices, arm, 0);
                matrices.mulPose(Axis.XP.rotationDegrees(50f));
                matrices.mulPose(Axis.YP.rotationDegrees(-60f));
                matrices.mulPose(Axis.ZP.rotationDegrees(110f + 20f * g * power / 5.0f));
            }
            case "mode.third" -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                applyEquipOffset(matrices, arm, 0);
                matrices.mulPose(Axis.XP.rotationDegrees(50f));
                matrices.mulPose(Axis.YP.rotationDegrees(-30f * (1f - g) - 30f ));
                matrices.mulPose(Axis.ZP.rotationDegrees(110f));
            }
            case "mode.fourth" -> {
                float g = Mth.sin(swingProgress * (float) Math.PI);
                applyEquipOffset(matrices, arm, 0);
                matrices.translate(0.1F, -0.2F, -0.3F);
                matrices.mulPose(Axis.XP.rotationDegrees(-30f * g * power / 5.0f - 36f));
                matrices.mulPose(Axis.YP.rotationDegrees(25f * g * power / 5.0f));
                matrices.mulPose(Axis.ZP.rotationDegrees(12f));
            }
            case "mode.sixth" -> {
                matrices.scale(scaleValue, scaleValue, scaleValue);
                applyEquipOffset(matrices, arm, 0);
                matrices.mulPose(Axis.YP.rotationDegrees(15 * anim));
                matrices.mulPose(Axis.ZP.rotationDegrees(0 * anim));
                matrices.mulPose(Axis.XP.rotationDegrees(-(power * 10) * anim));
            }
            case "mode.seventh" -> {
                matrices.scale(scaleValue+0.1f, scaleValue, scaleValue-0.1f);
                applyEquipOffset(matrices, arm, 0);
                matrices.translate(0.2f * anim, 0, -0.5f);
                matrices.mulPose(Axis.YP.rotationDegrees(90 * anim * power / 5.0f));
                matrices.mulPose(Axis.XP.rotationDegrees(-140 * anim * power / 5.0f));
            }
            case "mode.custom" -> {

                applyEquipOffset(matrices, arm, equipProgress);

                float curve = anim * 1.0f;

                if (customBasePitch.getValue() != 0.0f) matrices.mulPose(Axis.XP.rotationDegrees(customBasePitch.getValue()));
                if (customBaseYaw.getValue()   != 0.0f) matrices.mulPose(Axis.YP.rotationDegrees(customBaseYaw.getValue()));
                if (customBaseRoll.getValue()  != 0.0f) matrices.mulPose(Axis.ZP.rotationDegrees(customBaseRoll.getValue()));
                matrices.translate(
                        customTranslateX.getValue() * curve,
                        customTranslateY.getValue() * curve,
                        customTranslateZ.getValue() * curve
                );

                if (customIdleRotate.getValue()) {
                    float time = (System.currentTimeMillis() % 100000L) / 1000.0f;
                    matrices.mulPose(Axis.XP.rotationDegrees(time * customIdleRotateSpeedX.getValue()));
                    matrices.mulPose(Axis.YP.rotationDegrees(time * customIdleRotateSpeedY.getValue()));
                    matrices.mulPose(Axis.ZP.rotationDegrees(time * customIdleRotateSpeedZ.getValue()));
                }

                matrices.mulPose(Axis.XP.rotationDegrees(customRotateX.getValue() * curve));
                matrices.mulPose(Axis.YP.rotationDegrees(customRotateY.getValue() * curve));
                matrices.mulPose(Axis.ZP.rotationDegrees(customRotateZ.getValue() * curve));

                matrices.scale(
                        customScaleX.getValue(),
                        customScaleY.getValue(),
                        customScaleZ.getValue()
                );
            }
        }
    }

    private void applyEquipOffset(PoseStack matrices, HumanoidArm arm, float equipProgress) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        matrices.translate((float) i * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
    }

    private void applySwingOffset(PoseStack matrices, HumanoidArm arm, float swingProgress) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        float f = Mth.sin(swingProgress * swingProgress * (float) Math.PI);
        matrices.mulPose(Axis.YP.rotationDegrees((float) i * (45.0F + f * -20.0F)));
        float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
        matrices.mulPose(Axis.ZP.rotationDegrees((float) i * g * -20.0F));
        matrices.mulPose(Axis.XP.rotationDegrees(g * -80.0F));
        matrices.mulPose(Axis.YP.rotationDegrees((float) i * -45.0F));
    }

    public static SwingAnimation getInstance() {
        return INSTANCE;
    }
}
