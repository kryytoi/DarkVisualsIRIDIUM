package com.example.darkiridium.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Paints the selected workbench and furnace skins over vanilla blocks near the player.
 * Positions are rescanned on a timer so the per-frame cost stays a handful of draw calls.
 */
public final class BlockCosmeticRenderer {
    private static final int REFRESH_TICKS = 40;
    private static final int RADIUS = 2;
    private static final int MAX_BLOCKS = 48;

    private record Spot(BlockPos pos, boolean furnace, Direction facing) {}

    private static List<Spot> spots = List.of();
    private static Object scannedLevel;
    private static int scannedTick = Integer.MIN_VALUE;

    private BlockCosmeticRenderer() {}

    public static void drawWorld(PoseStack pose) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        BlockCosmetics.Variant workbench = BlockCosmetics.workbench();
        BlockCosmetics.Variant furnace = BlockCosmetics.furnace();
        if (workbench == null && furnace == null) {
            spots = List.of();
            return;
        }
        int tick = client.player.tickCount;
        if (scannedLevel != client.level || tick < scannedTick || tick - scannedTick >= REFRESH_TICKS) {
            spots = scan(client);
            scannedLevel = client.level;
            scannedTick = tick;
        }
        for (Spot spot : spots) {
            BlockCosmetics.Variant variant = spot.furnace() ? furnace : workbench;
            if (variant == null) continue;
            var mesh = BlockCosmeticModels.mesh(variant.id(), spot.furnace());
            pose.pushPose();
            try {
                pose.translate(spot.pos().getX(), spot.pos().getY(), spot.pos().getZ());
                if (spot.facing() != null) {
                    pose.translate(.5, 0, .5);
                    pose.mulPose(Axis.YP.rotationDegrees(yaw(spot.facing())));
                    pose.translate(-.5, 0, -.5);
                }
                mesh.drawWorld(pose, true);
            } finally {
                pose.popPose();
            }
        }
    }

    /** The exported front face points north, so the yaw turns it to the furnace's own facing. */
    private static float yaw(Direction facing) {
        return switch (facing) {
            case NORTH -> 0;
            case WEST -> 90;
            case SOUTH -> 180;
            case EAST -> 270;
            default -> 0;
        };
    }

    private static List<Spot> scan(Minecraft client) {
        var level = client.level;
        BlockPos origin = client.player.blockPosition();
        List<Spot> found = new ArrayList<>();
        int chunkRadius = RADIUS;
        int centerX = origin.getX() >> 4, centerZ = origin.getZ() >> 4;
        int minSection = level.getMinSectionY();
        for (int cx = centerX - chunkRadius; cx <= centerX + chunkRadius; cx++) {
            for (int cz = centerZ - chunkRadius; cz <= centerZ + chunkRadius; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int index = 0; index < sections.length; index++) {
                    LevelChunkSection section = sections[index];
                    if (section == null || section.hasOnlyAir() || !section.maybeHas(BlockCosmeticRenderer::skinned)) continue;
                    int baseY = (minSection + index) << 4;
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState state = section.getBlockState(x, y, z);
                                if (!skinned(state)) continue;
                                BlockPos pos = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
                                if (pos.distSqr(origin) > (double) (RADIUS << 4) * (RADIUS << 4)) continue;
                                found.add(new Spot(pos, !state.is(Blocks.CRAFTING_TABLE), facing(state)));
                            }
                        }
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(spot -> spot.pos().distSqr(origin)));
        return found.size() > MAX_BLOCKS ? List.copyOf(found.subList(0, MAX_BLOCKS)) : List.copyOf(found);
    }

    private static boolean skinned(BlockState state) {
        return state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.FURNACE)
                || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER);
    }

    private static Direction facing(BlockState state) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
    }
}
