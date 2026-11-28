package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ListSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import java.awt.Color;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Blink extends Module {

    private final BooleanSetting onWalk = new BooleanSetting("При ходьбе", true);
    private final BooleanSetting onJump = new BooleanSetting("При прыжке", true);
    private final ListSetting trigger = new ListSetting("Триггер", false, onWalk, onJump);

    private final NumberSetting duration = new NumberSetting("Длительность призрака", 2.0f, 0.5f, 6.0f, 0.5f);
    private final NumberSetting ghostAlpha = new NumberSetting("Прозрачность заливки призрака", 0.5f, 0.05f, 1.0f, 0.05f);

    private final List<GhostSnapshot> snapshots = new CopyOnWriteArrayList<>();
    private Vec3 lastSpawnPos = null;
    private boolean wasInAir = false;

    public Blink() {
        super("Blink", Category.Render, "Показывает призрачную модель игрока при ходьбе или прыжке");
        getSettings().add(trigger);
        getSettings().add(duration);
        getSettings().add(ghostAlpha);
    }

    @Override
    public void onDisable() {
        snapshots.clear();
        lastSpawnPos = null;
        wasInAir = false;
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck() || mc.player == null) return;

        long now = System.currentTimeMillis();
        long maxLifeMs = (long) (duration.getValue() * 1000L);
        snapshots.removeIf(s -> now - s.timestamp > maxLifeMs);

        Vec3 currentPos = mc.player.position();
        boolean isMoving = mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.002 ||
                (mc.player.input != null && (mc.player.input.keyPresses.forward() || mc.player.input.keyPresses.backward() || mc.player.input.keyPresses.left() || mc.player.input.keyPresses.right()));

        boolean isJumping = !mc.player.onGround() && mc.player.getDeltaMovement().y > 0.08;

        boolean shouldSpawn = false;

        if (onJump.getValue() && isJumping && !wasInAir) {
            shouldSpawn = true;
        }

        if (onWalk.getValue() && isMoving && mc.player.onGround()) {
            if (lastSpawnPos == null || currentPos.distanceTo(lastSpawnPos) >= 1.2) {
                shouldSpawn = true;
            }
        }

        wasInAir = !mc.player.onGround();

        if (shouldSpawn) {
            lastSpawnPos = currentPos;
            snapshots.add(new GhostSnapshot(
                    currentPos,
                    mc.player.getYRot(),
                    mc.player.getXRot(),
                    mc.player.yBodyRot,
                    now
            ));

            if (snapshots.size() > 16) {
                snapshots.remove(0);
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck() || mc.player == null || mc.level == null || snapshots.isEmpty()) return;

        long now = System.currentTimeMillis();
        long maxLifeMs = (long) (duration.getValue() * 1000L);
        float baseAlpha = ghostAlpha.getValue().floatValue();

        ThemeManager tm = ThemeManager.getInstance();
        Color themeColor = tm != null && tm.getCurrentTheme() != null ? tm.getCurrentTheme().getAccentColor() : new Color(180, 100, 255);
        float r = themeColor.getRed() / 255f;
        float g = themeColor.getGreen() / 255f;
        float b = themeColor.getBlue() / 255f;

        Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
        PoseStack matrices = event.getMatrices();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();

        for (GhostSnapshot snapshot : snapshots) {
            long age = now - snapshot.timestamp;
            if (age >= maxLifeMs) continue;

            float lifeRatio = 1.0f - ((float) age / (float) maxLifeMs);
            float currentAlpha = Math.max(0.01f, Math.min(1.0f, baseAlpha * lifeRatio));

            matrices.pushPose();
            matrices.translate(snapshot.pos.x - cameraPos.x, snapshot.pos.y - cameraPos.y, snapshot.pos.z - cameraPos.z);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(r, g, b, currentAlpha);

            BlockPos lightPos = BlockPos.containing(snapshot.pos.x, snapshot.pos.y, snapshot.pos.z);
            int light = LightTexture.pack(
                    mc.level.getBrightness(LightLayer.BLOCK, lightPos),
                    mc.level.getBrightness(LightLayer.SKY, lightPos)
            );

            float prevYaw = mc.player.getYRot();
            float prevPitch = mc.player.getXRot();
            float prevBodyYaw = mc.player.yBodyRot;
            float prevPrevBodyYaw = mc.player.yBodyRotO;
            float prevHeadYaw = mc.player.yHeadRot;
            float prevPrevHeadYaw = mc.player.yHeadRotO;

            mc.player.setYRot(snapshot.yaw);
            mc.player.setXRot(snapshot.pitch);
            mc.player.yBodyRot = snapshot.bodyYaw;
            mc.player.yBodyRotO = snapshot.bodyYaw;
            mc.player.yHeadRot = snapshot.yaw;
            mc.player.yHeadRotO = snapshot.yaw;

            try {
                dev.darkvisuals.compat.LegacyEntities.render(dispatcher, mc.player, 0.0, 0.0, 0.0, 1.0f, matrices, immediate, light);
                immediate.endBatch();
            } catch (Throwable ignored) {
            } finally {
                mc.player.setYRot(prevYaw);
                mc.player.setXRot(prevPitch);
                mc.player.yBodyRot = prevBodyYaw;
                mc.player.yBodyRotO = prevPrevBodyYaw;
                mc.player.yHeadRot = prevHeadYaw;
                mc.player.yHeadRotO = prevPrevHeadYaw;
            }

            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            matrices.popPose();
        }
    }

    private static final class GhostSnapshot {
        final Vec3 pos;
        final float yaw;
        final float pitch;
        final float bodyYaw;
        final long timestamp;

        GhostSnapshot(Vec3 pos, float yaw, float pitch, float bodyYaw, long timestamp) {
            this.pos = pos;
            this.yaw = yaw;
            this.pitch = pitch;
            this.bodyYaw = bodyYaw;
            this.timestamp = timestamp;
        }
    }
}
