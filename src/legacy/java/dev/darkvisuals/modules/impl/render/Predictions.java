package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.managers.ThemeManager;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender2D;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.client.util.renderer.Render2D;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.client.util.renderer.fonts.Fonts;
import dev.darkvisuals.client.util.world.WorldUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Predictions extends Module implements ThemeManager.ThemeChangeListener {

    private record ProjectilePoint(Vec3 pos, int ticks, boolean isLandingPoint, long creationTime, ProjectileType type, boolean isMoving, Entity hitEntity, boolean isPlayerThrown) {}

    private enum ProjectileType {
        PEARL, ARROW, TRIDENT
    }

    private final List<ProjectilePoint> projectilePoints = new ArrayList<>();
    private final List<ProjectilePoint> prevProjectilePoints = new ArrayList<>();
    private final ThemeManager themeManager;
    private Color currentColor;
    private Color currentColorSecondary;

    private final BooleanSetting showPearl = new BooleanSetting("Show Pearl", true, () -> true);
    private final BooleanSetting showBow = new BooleanSetting("Show Bow", true, () -> true);
    private final BooleanSetting showCrossbow = new BooleanSetting("Show Crossbow", true, () -> true);
    private final BooleanSetting showTrident = new BooleanSetting("Show Trident", true, () -> true);
    private final BooleanSetting showWhenHolding = new BooleanSetting("Show When Holding", true, () -> true);
    private final BooleanSetting showLandingInfo = new BooleanSetting("Show Landing Info", true, () -> true);
    private final BooleanSetting highlightPlayers = new BooleanSetting("Highlight Players", true, () -> true);
    private static final double highlightRange = 100f;

    private static final int MAX_TICKS = 240;
    private static final int SUBSTEPS = 8;
    private static final float BASE_LINE_WIDTH = 4.0f;

    private static final double PEARL_SPEED = 1.5;
    private static final double PEARL_SPEED_FACTOR = 1.06;
    private static final double PEARL_GRAVITY = 0.03;

    private static final double ARROW_SPEED = 3.0;
    private static final double ARROW_GRAVITY = 0.05;

    private static final double TRIDENT_SPEED = 2.5;
    private static final double TRIDENT_GRAVITY = 0.03;

    private static final double WATER_DRAG = 0.8;
    private static final double AIR_DRAG = 0.99;

    public Predictions() {
        super("Predictions", Category.Render, I18n.get("module.predictions.description"));
        getSettings().add(showPearl);
        getSettings().add(showBow);
        getSettings().add(showCrossbow);
        getSettings().add(showTrident);
        getSettings().add(showWhenHolding);
        getSettings().add(showLandingInfo);
        getSettings().add(highlightPlayers);
        this.themeManager = ThemeManager.getInstance();
        this.currentColor = themeManager.getThemeColor();
        this.currentColorSecondary = themeManager.getCurrentTheme().getSecondaryBackgroundColor();
        themeManager.addThemeChangeListener(this);
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) {
        this.currentColor = theme.getBackgroundColor();
        this.currentColorSecondary = theme.getSecondaryBackgroundColor();
    }

    @Override
    public void onDisable() {
        themeManager.removeThemeChangeListener(this);
        projectilePoints.clear();
        prevProjectilePoints.clear();
        super.onDisable();
    }

    @EventHandler
    public void onRender2D(EventRender2D e) {
        if (fullNullCheck()) return;

        if (showLandingInfo.getValue() && !projectilePoints.isEmpty()) {
            renderLandingInfo2D(e);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;

        Render3D.setTickDelta(e.getTickDelta());

        prevProjectilePoints.clear();
        prevProjectilePoints.addAll(projectilePoints);
        projectilePoints.clear();

        boolean hasPlayerProjectiles = false;

        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent instanceof ThrownEnderpearl pearl && showPearl.getValue()) {
                boolean isPlayerThrown = pearl.getOwner() != null && pearl.getOwner() == mc.player;
                hasPlayerProjectiles |= isPlayerThrown;
                simulatePearl(pearl, isPlayerThrown);

            } else if (ent instanceof Arrow arrow && (arrow.getOwner() != null) && (showBow.getValue() || showCrossbow.getValue())) {
                boolean isMoving = !arrow.onGround() && !arrow.isInWater() && arrow.getDeltaMovement().lengthSqr() >= 0.01;
                if (isMoving) {
                    hasPlayerProjectiles = true;
                    simulateArrow(arrow);
                }
            } else if (ent instanceof ThrownTrident trident && trident.getOwner() != null && showTrident.getValue()) {
                boolean isMoving = !trident.onGround() && !trident.isInWater() && trident.getDeltaMovement().lengthSqr() >= 0.01;
                if (isMoving) {
                    hasPlayerProjectiles = true;
                    simulateTrident(trident);
                }
            }
        }

        boolean holdingPearl = isHoldingEnderPearl();
        boolean holdingBow = isHoldingBow();
        boolean holdingCrossbow = isHoldingCrossbow();
        boolean holdingTrident = isHoldingTrident();
        boolean isBowDrawn = mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.BOW;
        boolean isCrossbowCharged = mc.player != null && holdingCrossbow && CrossbowItem.isCharged(mc.player.getMainHandItem()) || CrossbowItem.isCharged(mc.player.getOffhandItem());
        boolean isTridentCharging = mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.TRIDENT;

        boolean shouldShowHolding = showWhenHolding.getValue() && (holdingPearl || (holdingBow && isBowDrawn) || (holdingCrossbow && isCrossbowCharged) || (holdingTrident && isTridentCharging));

        if (shouldShowHolding && !hasPlayerProjectiles) {
            if (holdingPearl && showPearl.getValue()) simulatePearlFromHand();
            if (holdingBow && showBow.getValue() && isBowDrawn) simulateBowFromHand();
            if (holdingCrossbow && showCrossbow.getValue() && isCrossbowCharged) simulateCrossbowFromHand();
            if (holdingTrident && showTrident.getValue() && isTridentCharging) simulateTridentFromHand();
        }

        if (!projectilePoints.isEmpty()) {
            renderProjectileTrajectory3D(e, hasPlayerProjectiles);
        }

        if (highlightPlayers.getValue()) {
            for (ProjectilePoint point : projectilePoints) {
                if (point.isLandingPoint() && point.isPlayerThrown()) {
                    for (Entity entity : mc.level.entitiesForRendering()) {
                        if (entity instanceof LivingEntity living &&
                                living != mc.player &&
                                living.isAlive() &&
                                living.getBoundingBox().inflate(0.3).contains(point.pos())) {
                            double distance = mc.player.position().distanceTo(living.position());
                            if (distance <= highlightRange) {
                                renderPlayerHighlight(e, living);
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isHoldingEnderPearl() {
        if (mc.player == null) return false;
        return mc.player.getMainHandItem().getItem() == Items.ENDER_PEARL
                || mc.player.getOffhandItem().getItem() == Items.ENDER_PEARL;
    }

    private boolean isHoldingBow() {
        if (mc.player == null) return false;
        return mc.player.getMainHandItem().getItem() == Items.BOW
                || mc.player.getOffhandItem().getItem() == Items.BOW;
    }

    private boolean isHoldingCrossbow() {
        if (mc.player == null) return false;
        return mc.player.getMainHandItem().getItem() == Items.CROSSBOW
                || mc.player.getOffhandItem().getItem() == Items.CROSSBOW;
    }

    private boolean isHoldingTrident() {
        if (mc.player == null) return false;
        return mc.player.getMainHandItem().getItem() == Items.TRIDENT
                || mc.player.getOffhandItem().getItem() == Items.TRIDENT;
    }

    private void simulatePearlFromHand() {
        if (mc.player == null) return;

        Vec3 startPos = mc.player.getEyePosition();
        float pitch = mc.player.getXRot();
        float yaw = mc.player.getYRot();

        Vec3 initialVelocity = new Vec3(
                -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)),
                -Math.sin(Math.toRadians(pitch)),
                Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))
        ).scale(PEARL_SPEED);

        simulateProjectileLanding(startPos, initialVelocity, ProjectileType.PEARL, false, true);
    }

    private void simulateBowFromHand() {
        if (mc.player == null) return;

        Vec3 startPos = mc.player.getEyePosition();
        float pitch = mc.player.getXRot();
        float yaw = mc.player.getYRot();

        Vec3 initialVelocity = new Vec3(
                -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)),
                -Math.sin(Math.toRadians(pitch)),
                Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))
        ).scale(ARROW_SPEED);

        simulateProjectileLanding(startPos, initialVelocity, ProjectileType.ARROW, false, true);
    }

    private void simulateCrossbowFromHand() {
        if (mc.player == null) return;

        Vec3 startPos = mc.player.getEyePosition();
        float pitch = mc.player.getXRot();
        float yaw = mc.player.getYRot();

        Vec3 initialVelocity = new Vec3(
                -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)),
                -Math.sin(Math.toRadians(pitch)),
                Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))
        ).scale(ARROW_SPEED);

        simulateProjectileLanding(startPos, initialVelocity, ProjectileType.ARROW, false, true);
    }

    private void simulateTridentFromHand() {
        if (mc.player == null) return;

        Vec3 startPos = mc.player.getEyePosition();
        float pitch = mc.player.getXRot();
        float yaw = mc.player.getYRot();

        Vec3 initialVelocity = new Vec3(
                -Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)),
                -Math.sin(Math.toRadians(pitch)),
                Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))
        ).scale(TRIDENT_SPEED);

        simulateProjectileLanding(startPos, initialVelocity, ProjectileType.TRIDENT, false, true);
    }

    private void simulatePearl(ThrownEnderpearl pearl, boolean isPlayerThrown) {
        Vec3 pos = pearl.position();
        Vec3 vel = pearl.getDeltaMovement();
        boolean inWater = pearl.isInWater();

        int ticks = 0;
        outer: for (int t = 0; t < MAX_TICKS; t++) {
            for (int s = 0; s < SUBSTEPS; s++) {
                Vec3 prev = pos;
                inWater = isInWater(pos) || inWater;

                double dragPerSub = Math.pow(inWater ? WATER_DRAG : AIR_DRAG, 1.0 / SUBSTEPS);
                Vec3 step = vel.scale(PEARL_SPEED_FACTOR / SUBSTEPS);
                pos = pos.add(step);

                Entity hitEntity = null;
                if (isPlayerThrown) {
                    for (Entity entity : mc.level.entitiesForRendering()) {
                        if (entity != pearl && entity != mc.player && entity.getBoundingBox().inflate(0.3).contains(pos)) {
                            hitEntity = entity;
                            projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.PEARL, true, hitEntity, isPlayerThrown));
                            break outer;
                        }
                    }
                }

                projectilePoints.add(new ProjectilePoint(pos, ticks, false, System.nanoTime(), ProjectileType.PEARL, true, null, isPlayerThrown));

                ClipContext ctx = new ClipContext(prev, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, pearl);
                HitResult hit = mc.level.clip(ctx);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockHitResult bhr = (BlockHitResult) hit;
                    projectilePoints.add(new ProjectilePoint(bhr.getLocation(), ticks, true, System.nanoTime(), ProjectileType.PEARL, true, null, isPlayerThrown));
                    break outer;
                }

                if (pos.y < -128) {
                    projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.PEARL, true, null, isPlayerThrown));
                    break outer;
                }

                double gravityMultiplier = inWater ? 0.2 : 1.0;
                vel = vel.subtract(0, (PEARL_GRAVITY * PEARL_SPEED_FACTOR * gravityMultiplier) / SUBSTEPS, 0).scale(dragPerSub);
            }
            ticks++;
        }
    }

    private void simulateArrow(Arrow arrow) {
        Vec3 pos = arrow.position();
        Vec3 vel = arrow.getDeltaMovement();
        boolean inWater = arrow.isInWater();

        int ticks = 0;
        outer: for (int t = 0; t < MAX_TICKS; t++) {
            for (int s = 0; s < SUBSTEPS; s++) {
                Vec3 prev = pos;
                inWater = isInWater(pos) || inWater;

                double dragPerSub = Math.pow(inWater ? WATER_DRAG : AIR_DRAG, 1.0 / SUBSTEPS);
                Vec3 step = vel.scale(1.0 / SUBSTEPS);
                pos = pos.add(step);

                Entity hitEntity = null;
                for (Entity entity : mc.level.entitiesForRendering()) {
                    if (entity != arrow && entity != mc.player && entity.getBoundingBox().inflate(0.3).contains(pos)) {
                        hitEntity = entity;
                        projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.ARROW, true, hitEntity, true));
                        break outer;
                    }
                }

                projectilePoints.add(new ProjectilePoint(pos, ticks, false, System.nanoTime(), ProjectileType.ARROW, true, null, true));

                ClipContext ctx = new ClipContext(prev, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, arrow);
                HitResult hit = mc.level.clip(ctx);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockHitResult bhr = (BlockHitResult) hit;
                    projectilePoints.add(new ProjectilePoint(bhr.getLocation(), ticks, true, System.nanoTime(), ProjectileType.ARROW, true, null, true));
                    break outer;
                }

                if (pos.y < -128) {
                    projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.ARROW, true, null, true));
                    break outer;
                }

                double gravityMultiplier = inWater ? 0.2 : 1.0;
                vel = vel.subtract(0, (ARROW_GRAVITY * gravityMultiplier) / SUBSTEPS, 0).scale(dragPerSub);
            }
            ticks++;
        }
    }

    private void simulateTrident(ThrownTrident trident) {
        Vec3 pos = trident.position();
        Vec3 vel = trident.getDeltaMovement();
        boolean inWater = trident.isInWater();

        int ticks = 0;
        outer: for (int t = 0; t < MAX_TICKS; t++) {
            for (int s = 0; s < SUBSTEPS; s++) {
                Vec3 prev = pos;
                inWater = isInWater(pos) || inWater;

                double dragPerSub = Math.pow(inWater ? WATER_DRAG : AIR_DRAG, 1.0 / SUBSTEPS);
                Vec3 step = vel.scale(1.0 / SUBSTEPS);
                pos = pos.add(step);

                Entity hitEntity = null;
                for (Entity entity : mc.level.entitiesForRendering()) {
                    if (entity != trident && entity != mc.player && entity.getBoundingBox().inflate(0.3).contains(pos)) {
                        hitEntity = entity;
                        projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.TRIDENT, true, hitEntity, true));
                        break outer;
                    }
                }

                projectilePoints.add(new ProjectilePoint(pos, ticks, false, System.nanoTime(), ProjectileType.TRIDENT, true, null, true));

                ClipContext ctx = new ClipContext(prev, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, trident);
                HitResult hit = mc.level.clip(ctx);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockHitResult bhr = (BlockHitResult) hit;
                    projectilePoints.add(new ProjectilePoint(bhr.getLocation(), ticks, true, System.nanoTime(), ProjectileType.TRIDENT, true, null, true));
                    break outer;
                }

                if (pos.y < -128) {
                    projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), ProjectileType.TRIDENT, true, null, true));
                    break outer;
                }

                double gravityMultiplier = inWater ? 0.2 : 1.0;
                vel = vel.subtract(0, (TRIDENT_GRAVITY * gravityMultiplier) / SUBSTEPS, 0).scale(dragPerSub);
            }
            ticks++;
        }
    }

    private void simulateProjectileLanding(Vec3 startPos, Vec3 initialVelocity, ProjectileType type, boolean isMoving, boolean isPlayerThrown) {
        Vec3 pos = startPos;
        Vec3 vel = initialVelocity;

        int ticks = 0;
        boolean inWater = false;

        outer: for (int t = 0; t < MAX_TICKS; t++) {
            for (int s = 0; s < SUBSTEPS; s++) {
                Vec3 prev = pos;
                inWater = isInWater(pos) || inWater;

                double dragPerSub = Math.pow(inWater ? WATER_DRAG : AIR_DRAG, 1.0 / SUBSTEPS);
                double speedFactor = type == ProjectileType.PEARL ? PEARL_SPEED_FACTOR : 1.0;
                Vec3 step = vel.scale(speedFactor / SUBSTEPS);
                pos = pos.add(step);

                Entity hitEntity = null;
                if (isPlayerThrown) {
                    for (Entity entity : mc.level.entitiesForRendering()) {
                        if (entity != mc.player && entity.getBoundingBox().inflate(0.3).contains(pos)) {
                            hitEntity = entity;
                            projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), type, isMoving, hitEntity, isPlayerThrown));
                            break outer;
                        }
                    }
                }

                projectilePoints.add(new ProjectilePoint(pos, ticks, false, System.nanoTime(), type, isMoving, null, isPlayerThrown));

                ClipContext ctx = new ClipContext(prev, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mc.player);
                HitResult hit = mc.level.clip(ctx);
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockHitResult bhr = (BlockHitResult) hit;
                    projectilePoints.add(new ProjectilePoint(bhr.getLocation(), ticks, true, System.nanoTime(), type, isMoving, null, isPlayerThrown));
                    break outer;
                }

                if (pos.y < -128) {
                    projectilePoints.add(new ProjectilePoint(pos, ticks, true, System.nanoTime(), type, isMoving, null, isPlayerThrown));
                    break outer;
                }

                double gravity;
                switch (type) {
                    case PEARL:
                        gravity = PEARL_GRAVITY;
                        break;
                    case ARROW:
                        gravity = ARROW_GRAVITY;
                        break;
                    case TRIDENT:
                        gravity = TRIDENT_GRAVITY;
                        break;
                    default:
                        gravity = 0.03;
                }

                double gravityMultiplier = inWater ? 0.2 : 1.0;
                vel = vel.subtract(0, (gravity * speedFactor * gravityMultiplier) / SUBSTEPS, 0).scale(dragPerSub);
            }
            ticks++;
        }
    }

    private boolean isInWater(Vec3 pos) {
        BlockPos blockPos = BlockPos.containing(pos);
        return mc.level.getBlockState(blockPos).getFluidState().isSource();
    }

    private void renderProjectileTrajectory3D(EventRender3D.Game e, boolean hasFlyingProjectiles) {

        List<List<ProjectilePoint>> trajectories = groupTrajectories(projectilePoints);
        List<List<ProjectilePoint>> prevTrajectories = groupTrajectories(prevProjectilePoints);
        float tickDelta = e.getTickDelta();

        Render3D.DEBUG_LINE_WIDTH = BASE_LINE_WIDTH;

        for (int g = 0; g < trajectories.size(); g++) {
            List<ProjectilePoint> trajectory = trajectories.get(g);
            List<ProjectilePoint> prevTrajectory = g < prevTrajectories.size() ? prevTrajectories.get(g) : null;
            if (trajectory.size() < 2) continue;

            Vec3 prevPos = interpolatePoint(prevTrajectory, trajectory, 0, tickDelta);
            for (int i = 1; i < trajectory.size(); i++) {
                Vec3 currPos = interpolatePoint(prevTrajectory, trajectory, i, tickDelta);

                float t = (float) i / (float) trajectory.size();

                int r = (int) (currentColor.getRed() * (1.0f - t) + currentColorSecondary.getRed() * t);
                int gg = (int) (currentColor.getGreen() * (1.0f - t) + currentColorSecondary.getGreen() * t);
                int b = (int) (currentColor.getBlue() * (1.0f - t) + currentColorSecondary.getBlue() * t);
                int a = (int) (255.0f * (1.0f - t));
                a = Math.max(24, Math.min(255, a));
                int argb = new Color(r, gg, b, a).getRGB();

                Render3D.drawLine(prevPos, currPos, argb, BASE_LINE_WIDTH);

                if (trajectory.get(i).isPlayerThrown() && trajectory.get(i).hitEntity() != null && trajectory.get(i).isLandingPoint()) {
                    Entity hitEntity = trajectory.get(i).hitEntity();
                    if (hitEntity instanceof LivingEntity living && living.isAlive()) {
                        AABB box = living.getBoundingBox().inflate(0.1);
                        Color fillColor = new Color(r, gg, b, 80);
                        Color outlineColor = new Color(r, gg, b, 255);
                        Render3D.renderBox(e.getMatrices(), box, fillColor);
                        Render3D.renderBoxOutline(e.getMatrices(), box, outlineColor);
                    }
                }

                prevPos = currPos;
            }
        }
    }

    private List<List<ProjectilePoint>> groupTrajectories(List<ProjectilePoint> points) {
        List<List<ProjectilePoint>> out = new ArrayList<>();
        List<ProjectilePoint> currentTrajectory = null;
        ProjectileType lastType = null;
        boolean lastPlayerThrown = false;
        for (ProjectilePoint point : points) {
            if (lastType != point.type() || lastPlayerThrown != point.isPlayerThrown() || currentTrajectory == null) {
                if (currentTrajectory != null && !currentTrajectory.isEmpty()) out.add(currentTrajectory);
                currentTrajectory = new ArrayList<>();
                lastType = point.type();
                lastPlayerThrown = point.isPlayerThrown();
            }
            currentTrajectory.add(point);
        }
        if (currentTrajectory != null && !currentTrajectory.isEmpty()) out.add(currentTrajectory);
        return out;
    }

    private Vec3 interpolatePoint(List<ProjectilePoint> prev, List<ProjectilePoint> curr, int index, float t) {
        Vec3 c = curr.get(index).pos();
        if (prev == null || prev.isEmpty()) return c;
        int prevIndex = Math.min(index, prev.size() - 1);
        Vec3 p = prev.get(prevIndex).pos();

        float tt = 1.0f - (float) Math.pow(1.0f - Math.min(Math.max(t, 0.0f), 1.0f), 3.0);
        double x = p.x + (c.x - p.x) * tt;
        double y = p.y + (c.y - p.y) * tt;
        double z = p.z + (c.z - p.z) * tt;
        return new Vec3(x, y, z);
    }

    private void renderLandingInfo2D(EventRender2D e) {
        PoseStack ms = dev.darkvisuals.compat.GuiPose.stack(e.getContext());
        for (ProjectilePoint pp : projectilePoints) {
            if (pp.isLandingPoint()) {
                Vec3 pos = pp.pos;
                Vec3 lp = WorldUtils.getPosition(pos);
                if (lp.z > 0 && lp.z < 1) {
                    double timeSec = pp.ticks / 20.0;
                    String timeText = String.format("%.1f s", timeSec);

                    int boxX = (int) lp.x - 20;
                    int boxY = (int) lp.y + 4;
                    int boxW = 40;
                    int boxH = 15;
                    int cornerRadius = 3;
                    float fontSize = 7.5f;

                    Render2D.drawRoundedRect(ms, boxX, boxY, boxW, boxH-1, cornerRadius, new Color(0, 0, 0, 150));

                    ms.pushPose();
                    float scale = 0.6f;
                    int itemSize = 16;
                    int scaledItemSize = (int) (itemSize * scale);
                    int itemX = boxX + (boxW / 2) - (scaledItemSize / 2);
                    int itemY = boxY + (boxH / 2) - (scaledItemSize / 2);
                    ms.translate(itemX, itemY, 0);
                    ms.scale(scale, scale, 1.0f);

                    ItemStack itemStack;
                    switch (pp.type()) {
                        case PEARL -> itemStack = new ItemStack(Items.ENDER_PEARL);
                        case ARROW -> itemStack = new ItemStack(Items.ARROW);
                        case TRIDENT -> itemStack = new ItemStack(Items.TRIDENT);
                        default -> itemStack = new ItemStack(Items.ARROW);
                    }

                    e.getContext().renderItem(itemStack, 0 - 20, 0 - 1);
                    ms.popPose();

                    Render2D.drawFont(
                            ms,
                            Fonts.MEDIUM.getFont(fontSize),
                            timeText,
                            boxX + 18,
                            boxY + boxH / 2f - Fonts.MEDIUM.getHeight(fontSize) / 2f,
                            new Color(255, 255, 255, 255)
                    );
                }
            }
        }
    }

    private void renderPlayerHighlight(EventRender3D.Game e, LivingEntity player) {
        AABB box = player.getBoundingBox().inflate(0.1);
        Render3D.renderBox(e.getMatrices(), box, new Color(currentColor.getRed(), currentColor.getGreen(), currentColor.getBlue(), 80));
        Render3D.renderBoxOutline(e.getMatrices(), box, currentColor);
    }
}
