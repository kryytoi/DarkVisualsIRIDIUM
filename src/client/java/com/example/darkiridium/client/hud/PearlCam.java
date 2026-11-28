package com.example.darkiridium.client.hud;

import com.example.darkiridium.client.ui.IridiumUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A local prediction. It never throws the pearl or changes the player's position. */
final class PearlCam {
    private static final int MAP_WIDTH = 13, MAP_HEIGHT = 9;
    private record Trace(List<Vec3> points, boolean landed, int[] ground) {}
    private static Trace trace;
    private static int sampledTick = Integer.MIN_VALUE;
    private static Object sampledLevel;

    static boolean available(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            trace = null;
            sampledLevel = null;
            return false;
        }
        if (sampledLevel == mc.level && sampledTick == mc.player.tickCount) return trace != null;
        sampledLevel = mc.level;
        sampledTick = mc.player.tickCount;
        var pearl = mc.level.getEntitiesOfClass(ThrownEnderpearl.class, mc.player.getBoundingBox().inflate(96),
                entity -> entity.getOwner() == mc.player).stream().findFirst().orElse(null);
        if (pearl != null) trace = predict(mc, pearl.position(), pearl.getDeltaMovement(), pearl);
        else if (mc.player.getMainHandItem().is(Items.ENDER_PEARL) || mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
            Vec3 motion = mc.player.getDeltaMovement();
            if (mc.player.onGround()) motion = new Vec3(motion.x, 0, motion.z);
            trace = predict(mc, mc.player.getEyePosition().add(0, -.1, 0),
                    mc.player.getLookAngle().scale(1.5).add(motion), null);
        } else trace = null;
        return trace != null;
    }

    private static Trace predict(Minecraft mc, Vec3 point, Vec3 velocity, ThrownEnderpearl pearl) {
        var points = new ArrayList<Vec3>();
        points.add(point);
        boolean landed = false;
        for (int tick = 0; tick < 100; tick++) {
            Vec3 next = point.add(velocity);
            if (!mc.level.hasChunkAt(BlockPos.containing(next))) break;
            var source = pearl == null ? mc.player : pearl;
            HitResult hit = mc.level.clip(new ClipContext(point, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
            Vec3 clipped = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
            var entity = ProjectileUtil.getEntityHitResult(mc.level, source, point, clipped,
                    new AABB(point, clipped).inflate(.4),
                    e -> e != mc.player && !e.isSpectator() && e.canBeHitByProjectile(), .15f);
            if (entity != null) hit = entity;
            point = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
            points.add(point);
            if (hit.getType() != HitResult.Type.MISS) {
                landed = true;
                break;
            }
            double drag = mc.level.getFluidState(BlockPos.containing(point)).is(FluidTags.WATER) ? .8 : .99;
            velocity = velocity.scale(drag).add(0, -.03, 0);
        }
        return new Trace(List.copyOf(points), landed, landed ? terrain(mc, BlockPos.containing(point)) : null);
    }

    private static int[] terrain(Minecraft mc, BlockPos center) {
        int[] colors = new int[MAP_WIDTH * MAP_HEIGHT];
        for (int z = 0; z < MAP_HEIGHT; z++) {
            for (int x = 0; x < MAP_WIDTH; x++) {
                int bx = center.getX() + x - MAP_WIDTH / 2, bz = center.getZ() + z - MAP_HEIGHT / 2;
                var column = new BlockPos(bx, center.getY(), bz);
                if (!mc.level.hasChunkAt(column)) continue;
                int y = mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                var top = new BlockPos(bx, y, bz);
                int color = mc.level.getBlockState(top).getMapColor(mc.level, top).col;
                if (color == 0) continue;
                double shade = Math.clamp(.78 + (y - center.getY()) * .054, .47, 1);
                colors[z * MAP_WIDTH + x] = 0xFF000000 | (int) (((color >>> 16) & 255) * shade) << 16
                        | (int) (((color >>> 8) & 255) * shade) << 8 | (int) ((color & 255) * shade);
            }
        }
        return colors;
    }

    static void draw(GuiGraphics g, int accent, int muted) {
        if (trace == null || trace.points().size() < 2) {
            IridiumUi.label(g, IridiumUi.tr("darkiridium.pearl.empty"), 11, 47, .83f, muted);
            return;
        }
        Vec3 start = trace.points().getFirst(), end = trace.points().getLast();
        double distance = Math.hypot(end.x - start.x, end.z - start.z);
        double highest = trace.points().stream().mapToDouble(p -> p.y).max().orElse(start.y);
        double lowest = trace.points().stream().mapToDouble(p -> p.y).min().orElse(start.y);
        double vertical = Math.max(1, highest - lowest);
        int lastX = 10, lastY = 72 - (int) Math.round(34 * (start.y - lowest) / vertical);
        int chartWidth = trace.ground() == null ? 154 : 91;
        g.fill(10, 73, 10 + chartWidth, 74, 0x35FFFFFF);
        int i = 0;
        for (Vec3 p : trace.points()) {
            int x = 10 + (int) Math.round((double) chartWidth * i++ / (trace.points().size() - 1));
            int y = 72 - (int) Math.round(34 * (p.y - lowest) / vertical);
            segment(g, lastX, lastY, x, y, accent);
            lastX = x;
            lastY = y;
        }
        g.fill(lastX - 2, lastY - 2, lastX + 2, lastY + 2, accent);
        if (trace.ground() != null) {
            int left = 113, top = 37, size = 4;
            g.fill(left - 1, top - 1, left + MAP_WIDTH * size + 1, top + MAP_HEIGHT * size + 1, 0x41131922);
            for (int z = 0; z < MAP_HEIGHT; z++) {
                for (int x = 0; x < MAP_WIDTH; x++) {
                    int px = left + x * size, py = top + z * size;
                    int color = trace.ground()[z * MAP_WIDTH + x];
                    if (color != 0) g.fill(px, py, px + size, py + size, color);
                }
            }
            int mx = left + (MAP_WIDTH / 2) * size + 2, my = top + (MAP_HEIGHT / 2) * size + 2;
            g.fill(mx - 4, my - 1, mx + 4, my + 1, accent);
            g.fill(mx - 1, my - 4, mx + 1, my + 4, accent);
        }
        String value = trace.landed() ? String.format(Locale.ROOT, "%.0f m   ·   %d  %d  %d", distance,
                (int) Math.floor(end.x), (int) Math.floor(end.y), (int) Math.floor(end.z))
                : IridiumUi.tr("darkiridium.pearl.unknown").getString();
        IridiumUi.label(g, IridiumUi.text(value), 10, 81, .79f, muted);
    }

    private static void segment(GuiGraphics g, int x, int y, int endX, int endY, int color) {
        int steps = Math.max(Math.abs(endX - x), Math.abs(endY - y));
        for (int i = 1; i <= steps; i++) {
            int px = x + (endX - x) * i / steps, py = y + (endY - y) * i / steps;
            g.fill(px, py, px + 1, py + 1, color);
        }
    }
}
