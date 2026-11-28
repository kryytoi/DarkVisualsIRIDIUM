package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.util.models.PumpkinScatter;
import dev.darkvisuals.client.util.renderer.RenderStateGuard;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import net.minecraft.client.multiplayer.ClientLevel;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Random;

/**
 * Функция «Halloween»: оформление мира.
 *
 * <ul>
 *   <li>3D-тыквы с глазами и ртом, расставленные по земле;</li>
 *   <li>паутина в шахтах и пещерах;</li>
 *   <li>оранжевые зачарования (перекраска глинта + ускоренная анимация).</li>
 * </ul>
 */
public class Halloween extends Module {

    // Only CLIENT-purpose heightmaps are sent in chunk packets; NO_LEAVES is server-only.
    private static final Heightmap.Types TERRAIN_HEIGHTMAP = Heightmap.Types.MOTION_BLOCKING;
    private static final int PUMPKIN_RADIUS = 34;
    private static final int WEB_RADIUS = 22;
    private static final int WEB_STEP = 4;

    private final BooleanSetting pumpkins = new BooleanSetting("Тыквы на земле", true);
    private final NumberSetting pumpkinDensity = new NumberSetting("Плотность тыкв", 0.34f, 0.05f, 1.0f, 0.05f);
    private final BooleanSetting cobwebs = new BooleanSetting("Паутина в шахтах", true);
    private final BooleanSetting orangeEnchant = new BooleanSetting("Оранжевые зачарования", true);
    private final List<Pumpkin> pumpkinPositions = new ArrayList<>();
    private final List<Vec3> webPositions = new ArrayList<>();

    private long lastRefreshMs;
    private Vec3 lastRefreshPos;
    private ClientLevel decoratedWorld;
    private long scatterSeed;
    private boolean lastPumpkins, lastCobwebs;
    private float lastDensity = -1f;

    private boolean enchantApplied;
    private boolean enchantWasToggled;

    public Halloween() {
        super("Halloween", Category.Render, "Хэллоуинское оформление мира: тыквы, паутина и зачарования");
        getSettings().add(pumpkins);
        getSettings().add(pumpkinDensity);
        getSettings().add(cobwebs);
        getSettings().add(orangeEnchant);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        lastRefreshMs = 0L;
        lastRefreshPos = null;
        decoratedWorld = null;
        applyEnchantPreset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        pumpkinPositions.clear();
        webPositions.clear();
        decoratedWorld = null;
        lastRefreshPos = null;
        restoreEnchantPreset();
    }

    private void applyEnchantPreset() {
        if (!orangeEnchant.getValue() || enchantApplied) return;
        CustomEnchantColor module = darkvisuals.getInstance().getModuleManager().getModule(CustomEnchantColor.class);
        if (module == null) return;

        enchantWasToggled = module.isToggled();
        module.applyHalloweenPreset();
        if (!module.isToggled()) module.setToggled(true);
        enchantApplied = true;
    }

    private void restoreEnchantPreset() {
        if (!enchantApplied) return;
        enchantApplied = false;
        CustomEnchantColor module = darkvisuals.getInstance().getModuleManager().getModule(CustomEnchantColor.class);
        if (module == null) return;
        module.clearHalloweenPreset();
        if (!enchantWasToggled && module.isToggled()) module.setToggled(false);
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (orangeEnchant.getValue()) applyEnchantPreset(); else restoreEnchantPreset();
        if (mc.player == null || mc.level == null) {
            pumpkinPositions.clear();
            webPositions.clear();
            decoratedWorld = null;
            return;
        }
        refreshPositions();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (mc.player == null || mc.level == null) return;

        PoseStack matrices = event.getMatrices();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();

        if (!pumpkinPositions.isEmpty() || !webPositions.isEmpty()) {
            renderWorldDecor(event.getTickDelta(), matrices, camera);
        }
    }

    // ------------------------------------------------------------------ позиции

    private void refreshPositions() {
        long now = System.currentTimeMillis();
        Vec3 playerPos = mc.player.position();
        boolean worldChanged = decoratedWorld != mc.level;
        if (worldChanged) {
            decoratedWorld = mc.level;
            scatterSeed = new Random().nextLong();
        }
        boolean moved = lastRefreshPos == null || playerPos.distanceToSqr(lastRefreshPos) > 16.0;
        boolean settingsChanged = lastPumpkins != pumpkins.getValue() || lastCobwebs != cobwebs.getValue()
                || Float.compare(lastDensity, pumpkinDensity.getValue()) != 0;
        if (!worldChanged && !settingsChanged && !moved && now - lastRefreshMs < 1500L) return;

        lastRefreshMs = now;
        lastRefreshPos = playerPos;
        lastPumpkins = pumpkins.getValue();
        lastCobwebs = cobwebs.getValue();
        lastDensity = pumpkinDensity.getValue();

        pumpkinPositions.clear();
        webPositions.clear();

        if (pumpkins.getValue()) collectPumpkins();
        if (cobwebs.getValue()) collectWebs();
    }

    private void collectPumpkins() {
        int px = (int) Math.floor(mc.player.getX());
        int pz = (int) Math.floor(mc.player.getZ());
        for (PumpkinScatter.Candidate candidate : PumpkinScatter.sample(px, pz, PUMPKIN_RADIUS,
                pumpkinDensity.getValue(), scatterSeed)) {
            int x = candidate.x(), z = candidate.z();
            if (!mc.level.hasChunk(Math.floorDiv(x, 16), Math.floorDiv(z, 16))) continue;
            int top = mc.level.getHeight(TERRAIN_HEIGHTMAP, x, z);
            BlockPos ground = new BlockPos(x, top - 1, z);
            BlockState state = mc.level.getBlockState(ground);
            if (state.is(BlockTags.LEAVES)) {
                // Find the ground below a canopy without relying on a missing client heightmap.
                for (int down = 0; down < 16 && (state.is(BlockTags.LEAVES) || state.isAir()); down++) {
                    ground = ground.below();
                    state = mc.level.getBlockState(ground);
                }
            }
            VoxelShape shape = state.getCollisionShape(mc.level, ground);
            if (state.isAir() || state.is(BlockTags.LEAVES) || !state.getFluidState().isEmpty() || shape.isEmpty()) continue;
            if (!mc.level.getBlockState(ground.above()).isAir()) continue;
            if (shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X) < 0.9
                    || shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z) < 0.9) continue;
            double surface = ground.getY() + shape.max(Direction.Axis.Y);
            pumpkinPositions.add(new Pumpkin(new Vec3(x + 0.5, surface + 0.005, z + 0.5), candidate));
        }
    }

    private void collectWebs() {
        if (mc.player.getY() > 64.0) return;

        int px = (int) Math.floor(mc.player.getX());
        int pz = (int) Math.floor(mc.player.getZ());
        int py = (int) Math.floor(mc.player.getY());

        for (int dx = -WEB_RADIUS; dx <= WEB_RADIUS; dx += WEB_STEP) {
            for (int dz = -WEB_RADIUS; dz <= WEB_RADIUS; dz += WEB_STEP) {
                int x = px + dx;
                int z = pz + dz;
                if (!mc.level.hasChunk(Math.floorDiv(x, 16), Math.floorDiv(z, 16))) continue;
                if (hash(x, z, 29) > 0.24f) continue;

                int y = py + (int) (hash(x, z, 31) * 14f) - 7;
                BlockPos pos = new BlockPos(x, y, z);

                try {
                    if (!mc.level.getBlockState(pos).isAir()) continue;
                    if (mc.level.getBrightness(LightLayer.SKY, pos) > 5) continue;

                    boolean attached =
                            mc.level.getBlockState(pos.below()).isRedstoneConductor(mc.level, pos.below())
                                    || mc.level.getBlockState(pos.north()).isRedstoneConductor(mc.level, pos.north())
                                    || mc.level.getBlockState(pos.south()).isRedstoneConductor(mc.level, pos.south())
                                    || mc.level.getBlockState(pos.east()).isRedstoneConductor(mc.level, pos.east())
                                    || mc.level.getBlockState(pos.west()).isRedstoneConductor(mc.level, pos.west());
                    if (!attached) continue;

                    webPositions.add(new Vec3(x + 0.5, y + 0.5, z + 0.5));
                } catch (Throwable ignored) {
                }
            }
        }
    }

    // ------------------------------------------------------------------ рендер

    private void renderWorldDecor(float tickDelta, PoseStack matrices, Vec3 camera) {
        try (RenderStateGuard ignored = new RenderStateGuard()) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            if (pumpkins.getValue() && !pumpkinPositions.isEmpty()) {
                MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
                for (Pumpkin pumpkin : pumpkinPositions) {
                    Vec3 pos = pumpkin.pos();
                    PumpkinScatter.Candidate variation = pumpkin.variation();
                    matrices.pushPose();
                    try {
                        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
                        matrices.mulPose(Axis.YP.rotationDegrees(variation.yaw()));
                        matrices.scale(variation.scale(), variation.scale(), variation.scale());
                        matrices.translate(-0.5, 0, -0.5);
                        BlockPos lightPos = BlockPos.containing(pos);
                        int blockLight = variation.lantern() ? 14 : mc.level.getBrightness(LightLayer.BLOCK, lightPos);
                        int light = LightTexture.pack(blockLight, mc.level.getBrightness(LightLayer.SKY, lightPos));
                        BlockState pumpkinState = (variation.lantern() ? Blocks.JACK_O_LANTERN : Blocks.CARVED_PUMPKIN).defaultBlockState();
                        mc.getBlockRenderer().renderSingleBlock(pumpkinState, matrices, immediate, light, OverlayTexture.NO_OVERLAY);
                    } finally {
                        matrices.popPose();
                    }
                }
                immediate.endBatch();
            }

            if (cobwebs.getValue() && !webPositions.isEmpty()) {
                // Only the cobweb pass is translucent; pumpkins always write depth.
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableCull();
                RenderSystem.depthMask(false);
                RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
                webPositions.sort(Comparator.comparingDouble((Vec3 p) -> p.distanceToSqr(camera)).reversed());
                BufferBuilder buffer = Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

                for (Vec3 pos : webPositions) {
                    matrices.pushPose();
                    matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
                    Matrix4f matrix = matrices.last().pose();
                    drawWeb(buffer, matrix, (int) (pos.x * 13 + pos.z * 7));
                    matrices.popPose();
                }

                BufferRenderer.drawWithGlobalProgram(buffer.build());
            }
        }
    }

    private void drawWeb(BufferBuilder buffer, Matrix4f matrix, int seed) {
        int color = argb(120, 236, 236, 240);
        float size = 0.55f;
        int strands = 6;
        float offset = (seed % 360) * 0.01745f;

        Matrix4f m = new Matrix4f(matrix);
        matricesRotateX(m, (seed & 7) * 11f);
        matricesRotateY(m, offset * 57.3f);

        for (int i = 0; i < strands; i++) {
            float a = (float) (i * Math.PI * 2.0 / strands);
            float x = Mth.cos(a) * size;
            float y = Mth.sin(a) * size;
            webStrand(buffer, m, 0f, 0f, x, y, color);
        }

        for (int ring = 1; ring <= 2; ring++) {
            float r = size * (ring == 1 ? 0.45f : 0.85f);
            for (int i = 0; i < strands; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / strands);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / strands);
                webStrand(buffer, m,
                        Mth.cos(a0) * r, Mth.sin(a0) * r,
                        Mth.cos(a1) * r, Mth.sin(a1) * r,
                        color);
            }
        }
    }

    // ------------------------------------------------------------------ утилиты

    private static float hash(int x, int z, int seed) {
        long h = x * 341873128712L + z * 132897987541L + seed * 42317861L;
        h ^= h >>> 13;
        h *= 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFFL) / 65535f;
    }

    private static void matricesRotateY(Matrix4f m, float degrees) {
        m.rotateY((float) Math.toRadians(degrees));
    }

    private static void matricesRotateX(Matrix4f m, float degrees) {
        m.rotateX((float) Math.toRadians(degrees));
    }

    private static void quad3(BufferBuilder buffer, Matrix4f matrix,
                              float x0, float y0, float z0,
                              float x1, float y1, float z1,
                              float x2, float y2, float z2,
                              float x3, float y3, float z3, int color) {
        vertex(buffer, matrix, x0, y0, z0, color);
        vertex(buffer, matrix, x1, y1, z1, color);
        vertex(buffer, matrix, x2, y2, z2, color);
        vertex(buffer, matrix, x3, y3, z3, color);
    }

    private static void webStrand(BufferBuilder buffer, Matrix4f matrix,
                                  float x0, float y0, float x1, float y1, int color) {
        float length = (float) Math.hypot(x1 - x0, y1 - y0);
        if (length < 0.001f) return;
        float ox = -(y1 - y0) / length * 0.008f;
        float oy = (x1 - x0) / length * 0.008f;
        quad3(buffer, matrix, x0 - ox, y0 - oy, 0, x0 + ox, y0 + oy, 0,
                x1 + ox, y1 + oy, 0, x1 - ox, y1 - oy, 0, color);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, float z, int color) {
        buffer.addVertex(matrix, x, y, z).setColor(
                (color >> 16) & 0xFF,
                (color >> 8) & 0xFF,
                color & 0xFF,
                (color >>> 24) & 0xFF);
    }

    private static int argb(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private record Pumpkin(Vec3 pos, PumpkinScatter.Candidate variation) {}
}
