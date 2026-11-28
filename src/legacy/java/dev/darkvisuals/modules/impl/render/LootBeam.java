package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.Set;

public class LootBeam extends Module {

    private static final int BEAM_SEGMENTS = 16;

    private final NumberSetting range      = new NumberSetting("Дальность",    32f, 4f, 96f, 2f);
    private final NumberSetting beamHeight = new NumberSetting("Высота луча",  12f, 3f, 40f, 1f);
    private final NumberSetting beamWidth  = new NumberSetting("Ширина",        0.12f, 0.03f, 0.5f, 0.01f);
    private final BooleanSetting glow      = new BooleanSetting("Ореол снизу", true);
    private final BooleanSetting onlyRare  = new BooleanSetting("Только редкие", false);

    private static final Set<net.minecraft.world.item.Item> LEGENDARY = Set.of(
            Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE,
            Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS,
            Items.NETHERITE_INGOT, Items.NETHERITE_SCRAP,
            Items.TOTEM_OF_UNDYING, Items.ELYTRA,
            Items.TRIDENT, Items.MACE
    );

    private static final Set<net.minecraft.world.item.Item> RARE = Set.of(
            Items.DIAMOND, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE,
            Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE,
            Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
            Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
            Items.ENCHANTED_GOLDEN_APPLE, Items.ENDER_CHEST,
            Items.BEACON, Items.SHULKER_BOX,
            Items.NETHER_STAR, Items.EMERALD
    );

    private static final Set<net.minecraft.world.item.Item> UNCOMMON = Set.of(
            Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_AXE,
            Items.GOLDEN_APPLE, Items.AMETHYST_SHARD,
            Items.ECHO_SHARD, Items.HEART_OF_THE_SEA,
            Items.MUSIC_DISC_11, Items.MUSIC_DISC_13
    );

    public LootBeam() {
        super("LootBeam", Category.Render, "Лучи над ценным лутом как в Diablo / Borderlands");
        getSettings().add(range);
        getSettings().add(beamHeight);
        getSettings().add(beamWidth);
        getSettings().add(glow);
        getSettings().add(onlyRare);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam  = mc.gameRenderer.getMainCamera().position();
        float maxR = range.getValue();
        long  now  = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (net.minecraft.world.entity.Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof ItemEntity ie)) continue;
            ItemStack stack = ie.getItem();
            if (stack.isEmpty()) continue;

            double dist = ent.position().distanceTo(mc.player.position());
            if (dist > maxR) continue;

            Color beamColor = getBeamColor(stack);
            if (beamColor == null) {
                if (onlyRare.getValue()) continue;
                beamColor = new Color(200, 200, 200, 200);
            }

            float flicker = 0.85f + 0.15f * Mth.sin(now / 300f + ent.getId() * 2.3f);
            int alpha = (int)(beamColor.getAlpha() * flicker
                    * Math.min(1f, (float)((maxR - dist) / 5f))
                    * Math.min(1f, ent.tickCount / 10f));
            if (alpha <= 4) continue;

            Vec3 pos = ie.getPosition(event.getTickDelta());
            float height = beamHeight.getValue();
            float w = beamWidth.getValue();
            float spin = (now / 800f) % (float)(Math.PI * 2);

            matrices.pushPose();
            matrices.translate(
                    (float)(pos.x - cam.x),
                    (float)(pos.y - cam.y),
                    (float)(pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(spin)));

            drawBeamCylinder(matrices.last().pose(),
                    beamColor, alpha, w, height);

            if (glow.getValue()) {
                drawBaseDisc(matrices.last().pose(),
                        beamColor, (int)(alpha * 0.4f), w * 4f);
            }

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private Color getBeamColor(ItemStack stack) {

        if (stack.isEnchanted()) {
            return new Color(120, 60, 255, 220);
        }
        if (LEGENDARY.contains(stack.getItem())) {
            return new Color(255, 200, 30, 220);
        }
        if (RARE.contains(stack.getItem())) {
            return new Color(60, 180, 255, 200);
        }
        if (UNCOMMON.contains(stack.getItem())) {
            return new Color(180, 60, 255, 190);
        }
        return null;
    }

    private void drawBeamCylinder(Matrix4f m, Color c, int alpha, float radius, float height) {
        int r = c.getRed(), g = c.getGreen(), b = c.getBlue();
        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= BEAM_SEGMENTS; i++) {
            float ang = (float)(i * Math.PI * 2 / BEAM_SEGMENTS);
            float x = Mth.cos(ang) * radius;
            float z = Mth.sin(ang) * radius;
            buf.addVertex(m, x, 0f,     z).setColor(r, g, b, alpha);
            buf.addVertex(m, x, height, z).setColor(r, g, b, 0);
        }
        BufferRenderer.drawWithGlobalProgram(buf.build());
    }

    private void drawBaseDisc(Matrix4f m, Color c, int alpha, float radius) {
        int r = c.getRed(), g = c.getGreen(), b = c.getBlue();
        BufferBuilder buf = Tesselator.getInstance()
                .begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        buf.addVertex(m, 0f, 0.01f, 0f).setColor(r, g, b, alpha);
        for (int i = 0; i <= BEAM_SEGMENTS; i++) {
            float ang = (float)(i * Math.PI * 2 / BEAM_SEGMENTS);
            buf.addVertex(m, Mth.cos(ang) * radius, 0.01f, Mth.sin(ang) * radius)
               .setColor(r, g, b, 0);
        }
        BufferRenderer.drawWithGlobalProgram(buf.build());
    }
}
