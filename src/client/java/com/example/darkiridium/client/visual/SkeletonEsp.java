package com.example.darkiridium.client.visual;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.client.util.renderer.Render3D.Vertex;
import dev.darkvisuals.client.util.renderer.Render3D.VertexCollection;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Renders an animated 3D bone skeleton overlay on nearby players and humanoid entities. */
public final class SkeletonEsp extends BaseFeature {
    private static final SkeletonEsp INSTANCE = new SkeletonEsp();
    private static final Matrix4f IDENTITY = new Matrix4f();

    private final FeatureSetting range = setting(FeatureSetting.number("range", "darkiridium.skeleton.range", 48, 8, 96, 1));
    private final FeatureSetting thickness = setting(FeatureSetting.number("thickness", "darkiridium.skeleton.thickness", 2.0, 1.0, 4.0, 0.5));
    private final FeatureSetting throughWalls = setting(FeatureSetting.bool("through_walls", "darkiridium.skeleton.through_walls", true));
    private final FeatureSetting showSelf = setting(FeatureSetting.bool("show_self", "darkiridium.skeleton.show_self", false));
    private final FeatureSetting playersOnly = setting(FeatureSetting.bool("players_only", "darkiridium.skeleton.players_only", true));
    private final FeatureSetting color = setting(FeatureSetting.color("color", "darkiridium.skeleton.color", 0xFFB397F5));

    private SkeletonEsp() {
        super("skeleton-esp", Category.VISUALS, false);
    }

    public static void register() {
        ClickGuiManager.get().register(INSTANCE);
    }

    public static void drawWorld(DeltaTracker ticks) {
        Minecraft mc = Minecraft.getInstance();
        boolean moduleOn = INSTANCE.isEnabled();
        boolean friendsOn = FriendsFeature.skeletonOnFriends();
        if ((!moduleOn && !friendsOn) || mc.level == null || mc.player == null) return;

        float partial = ticks.getGameTimeDeltaPartialTick(true);
        double maxRange = INSTANCE.range.number();
        double maxDistSq = maxRange * maxRange;
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 selfPos = mc.player.position();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        int baseColor = INSTANCE.color.color() | 0xFF000000;
        int friendColor = 0xFF9AC5A7;
        List<VertexCollection> bones = new ArrayList<>();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            boolean friend = friendsOn && FriendsFeature.isFriend(living);
            if (!friend && !moduleOn) continue;
            if (entity == mc.player && (!INSTANCE.showSelf.bool() || firstPerson)) continue;
            if (!friend && INSTANCE.playersOnly.bool() && !(living instanceof Player)) continue;
            if (!friend && !INSTANCE.playersOnly.bool() && !(living instanceof Player) && (living.getBbHeight() < 1.45f || living.getBbWidth() > 0.95f)) continue;

            double distSq = living.position().distanceToSqr(selfPos);
            if (distSq > maxDistSq) continue;

            float fade = 1f - (float) (Math.sqrt(distSq) / Math.max(1.0, maxRange)) * 0.45f;
            int argb = ((Math.clamp(Math.round(235 * fade), 40, 255)) << 24)
                    | ((friend ? friendColor : baseColor) & 0xFFFFFF);
            appendSkeleton(bones, living, partial, cam, argb);
        }

        if (bones.isEmpty()) return;
        float lineWidth = (float) INSTANCE.thickness.number();
        if (INSTANCE.throughWalls.bool()) Render3D.drawLines(bones, lineWidth);
        else Render3D.drawLinesWithDepth(bones, lineWidth);
    }

    private static void appendSkeleton(List<VertexCollection> out, LivingEntity entity, float partial, Vec3 cam, int color) {
        Vec3 pos = entity.getPosition(partial);
        float scale = entity.getScale();
        boolean crouching = entity.isCrouching();

        float bodyYaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot);
        float headPitch = Mth.lerp(partial, entity.xRotO, entity.getXRot());

        double bodyRad = Math.toRadians(bodyYaw);
        Vec3 bodyFwd = new Vec3(-Math.sin(bodyRad), 0, Math.cos(bodyRad));
        Vec3 bodyRight = new Vec3(-Math.cos(bodyRad), 0, -Math.sin(bodyRad));
        Vec3 up = new Vec3(0, 1, 0);

        Vec3 crouchLean = crouching ? bodyFwd.scale(0.18 * scale) : Vec3.ZERO;
        Vec3 pelvis = pos.add(0, (crouching ? 0.63 : 0.72) * scale, 0);
        Vec3 neck = pos.add(0, (crouching ? 1.24 : 1.42) * scale, 0).add(crouchLean);
        Vec3 headBase = neck.add(0, 0.06 * scale, 0);

        double headYawRad = Math.toRadians(headYaw);
        double headPitchRad = Math.toRadians(headPitch);
        Vec3 look = new Vec3(-Math.sin(headYawRad) * Math.cos(headPitchRad),
                -Math.sin(headPitchRad),
                Math.cos(headYawRad) * Math.cos(headPitchRad));
        Vec3 headUp = new Vec3(-Math.sin(headYawRad) * Math.sin(headPitchRad),
                Math.cos(headPitchRad),
                Math.cos(headYawRad) * Math.sin(headPitchRad));
        Vec3 headCrown = headBase.add(headUp.scale(0.32 * scale));
        Vec3 headGaze = headBase.add(headUp.scale(0.18 * scale)).add(look.scale(0.18 * scale));

        Vec3 leftShoulder = neck.subtract(bodyRight.scale(0.24 * scale));
        Vec3 rightShoulder = neck.add(bodyRight.scale(0.24 * scale));
        Vec3 leftHip = pelvis.subtract(bodyRight.scale(0.12 * scale));
        Vec3 rightHip = pelvis.add(bodyRight.scale(0.12 * scale));

        float limbPos = entity.walkAnimation.position(partial);
        float limbSpeed = Math.min(1f, entity.walkAnimation.speed(partial));
        float attack = entity.getAttackAnim(partial);

        double legSwing = Math.cos(limbPos * 0.6662) * 1.1 * limbSpeed;
        double armSwing = Math.cos(limbPos * 0.6662 + Math.PI) * 0.95 * limbSpeed;
        double attackSwing = attack > 0 ? -Math.sin(attack * Math.PI) * 1.35 : 0;

        // Spine, shoulders, hips and head gaze indicator.
        bone(out, cam, pelvis, neck, color);
        bone(out, cam, neck, headBase, color);
        bone(out, cam, headBase, headCrown, color);
        bone(out, cam, headBase.add(headUp.scale(0.18 * scale)), headGaze, color);
        bone(out, cam, leftShoulder, rightShoulder, color);
        bone(out, cam, leftHip, rightHip, color);

        // Arms (upper + forearm).
        double rightArmAngle = armSwing + attackSwing;
        double leftArmAngle = -armSwing;
        Vec3 rightElbow = limbEnd(rightShoulder, bodyFwd, up, rightArmAngle - 0.12, 0.29 * scale);
        Vec3 rightHand = limbEnd(rightElbow, bodyFwd, up, rightArmAngle + 0.16, 0.29 * scale);
        Vec3 leftElbow = limbEnd(leftShoulder, bodyFwd, up, leftArmAngle - 0.12, 0.29 * scale);
        Vec3 leftHand = limbEnd(leftElbow, bodyFwd, up, leftArmAngle + 0.16, 0.29 * scale);
        bone(out, cam, rightShoulder, rightElbow, color);
        bone(out, cam, rightElbow, rightHand, color);
        bone(out, cam, leftShoulder, leftElbow, color);
        bone(out, cam, leftElbow, leftHand, color);

        // Legs (thigh + shin).
        double crouchKnee = crouching ? 0.35 : 0.0;
        double rightLegAngle = legSwing + crouchKnee;
        double leftLegAngle = -legSwing + crouchKnee;
        Vec3 rightKnee = limbEnd(rightHip, bodyFwd, up, rightLegAngle, 0.36 * scale);
        Vec3 rightFoot = limbEnd(rightKnee, bodyFwd, up, rightLegAngle - crouchKnee * 1.7, 0.36 * scale);
        Vec3 leftKnee = limbEnd(leftHip, bodyFwd, up, leftLegAngle, 0.36 * scale);
        Vec3 leftFoot = limbEnd(leftKnee, bodyFwd, up, leftLegAngle - crouchKnee * 1.7, 0.36 * scale);
        bone(out, cam, rightHip, rightKnee, color);
        bone(out, cam, rightKnee, rightFoot, color);
        bone(out, cam, leftHip, leftKnee, color);
        bone(out, cam, leftKnee, leftFoot, color);
    }

    private static Vec3 limbEnd(Vec3 origin, Vec3 forward, Vec3 up, double forwardAngle, double length) {
        Vec3 dir = forward.scale(Math.sin(forwardAngle)).add(up.scale(-Math.cos(forwardAngle)));
        return origin.add(dir.scale(length));
    }

    private static void bone(List<VertexCollection> out, Vec3 cam, Vec3 start, Vec3 end, int color) {
        Vec3 s = start.subtract(cam);
        Vec3 e = end.subtract(cam);
        out.add(new VertexCollection(
                new Vertex(IDENTITY, (float) s.x, (float) s.y, (float) s.z, color),
                new Vertex(IDENTITY, (float) e.x, (float) e.y, (float) e.z, color)
        ));
    }
}
