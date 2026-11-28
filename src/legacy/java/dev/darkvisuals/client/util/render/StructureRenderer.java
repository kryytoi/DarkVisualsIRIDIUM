package dev.darkvisuals.client.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.darkvisuals.client.ui.structureeditor.StructureData;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class StructureRenderer {

    private static final Identifier BLOCK_ATLAS = Identifier.withDefaultNamespace("textures/atlas/blocks.png");

    private static final Map<String, BlockState> STATE_CACHE = new ConcurrentHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private StructureRenderer() {}

    public static BlockState resolveState(String blockId) {
        if (blockId == null || blockId.isEmpty()) return null;
        BlockState cached = STATE_CACHE.get(blockId);
        if (cached != null) return cached;

        BlockState result = null;
        try {
            Identifier id = Identifier.tryParse(blockId);
            if (id != null) {
                Block block;
                try {
                    block = BuiltInRegistries.BLOCK.getValue(id);
                } catch (Throwable t) {
                    return null;
                }
                if (block != null && block != Blocks.AIR) {
                    result = block.defaultBlockState();
                }
            }
        } catch (Throwable ignored) {
        }
        if (result != null) STATE_CACHE.put(blockId, result);
        return result;
    }

    public static void renderBlocks(PoseStack ms, Iterable<StructureData.PlacedBlock> blocks,
                                    BlockPos origin, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        alpha = Math.max(0.15f, Math.min(1f, alpha));

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
        VertexConsumer vc = new ForcedAlphaVertexConsumer(
                immediate.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(BLOCK_ATLAS)),
                (int) (alpha * 255));

        BlockRenderDispatcher brm = mc.getBlockRenderer();
        for (StructureData.PlacedBlock pb : blocks) {
            BlockState state = resolveState(pb.blockId());
            if (state == null) continue;

            BlockPos worldPos = origin.offset(pb.x(), pb.y(), pb.z());
            BlockStateModel model = brm.getBlockModel(state);

            ms.pushPose();
            ms.translate(worldPos.getX() - cam.x, worldPos.getY() - cam.y, worldPos.getZ() - cam.z);
            brm.getModelRenderer().tesselateBlock(mc.level, model.collectParts(RANDOM), state, worldPos, ms, vc, false, OverlayTexture.NO_OVERLAY);
            ms.popPose();
        }
        immediate.endBatch();
    }
}
