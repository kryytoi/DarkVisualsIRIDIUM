package dev.darkvisuals.client.managers;

import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.ui.structureeditor.StructureData;
import dev.darkvisuals.client.util.Wrapper;
import dev.darkvisuals.client.util.notify.Notify;
import dev.darkvisuals.client.util.notify.NotifyIcons;
import dev.darkvisuals.client.util.render.StructureRenderer;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.StructureVisualer;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;

public class BuildSpaceManager implements Wrapper {

    private static BuildSpaceManager instance;

    public static BuildSpaceManager getInstance() {
        if (instance == null) instance = new BuildSpaceManager();
        return instance;
    }

    private static final int PLATFORM_SIZE = 32;
    private static final double BUILD_Y = 260.0;
    private static final double REACH = 7.0;
    private static final double STEP = 0.05;

    private boolean active;
    private boolean subscribed;

    private final StructureData data = new StructureData();
    private BlockPos origin = BlockPos.ZERO;
    private StructureVisualer module;

    private double savedX, savedY, savedZ;
    private boolean savedAllowFlying, savedFlying, savedInvulnerable, savedCreative, savedNoClip;
    private int savedSlot;

    public boolean isActive() {
        return active;
    }

    public void enter() {
        if (active) return;
        if (mc.player == null || mc.level == null) {
            darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.failIcon,
                    "Нужно быть в игре, чтобы строить дом.", 2500));
            return;
        }

        module = darkvisuals.getInstance().getModuleManager().getModule(StructureVisualer.class);
        if (module == null) return;

        if (!subscribed) {
            darkvisuals.getInstance().getEventHandler().subscribe(this);
            subscribed = true;
        }

        module.getStructure().copyInto(data);

        LocalPlayer p = mc.player;
        savedX = p.getX();
        savedY = p.getY();
        savedZ = p.getZ();
        Abilities ab = p.getAbilities();
        savedAllowFlying = ab.mayfly;
        savedFlying = ab.flying;
        savedInvulnerable = ab.invulnerable;
        savedCreative = ab.instabuild;
        savedNoClip = p.noPhysics;
        savedSlot = p.getInventory().getSelectedSlot();

        active = true;

        ab.mayfly = true;
        ab.flying = true;
        ab.invulnerable = true;
        ab.instabuild = true;
        p.noPhysics = true;
        p.fallDistance = 0f;

        mc.setScreen(new CreativeModeInventoryScreen(p, mc.level.enabledFeatures(), true));

        origin = BlockPos.containing(p.getX() - PLATFORM_SIZE / 2.0, BUILD_Y, p.getZ() - PLATFORM_SIZE / 2.0);
        teleportClient(p, origin.getX() + PLATFORM_SIZE / 2.0 + 0.5, BUILD_Y + 2.0,
                origin.getZ() + PLATFORM_SIZE / 2.0 + 0.5);

        darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                "Режим стройки: возьмите блок в руку — ПКМ поставить, ЛКМ убрать, ESC — сохранить и выйти.", 5000));
    }

    public void exit(boolean save) {
        if (!active) return;
        LocalPlayer p = mc.player;

        if (p != null) {
            restoreAbilities(p);
            teleportClient(p, savedX, savedY, savedZ);
        }

        active = false;

        if (save && module != null) {
            saveData();
            darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.successIcon,
                    "Дом сохранён! Нажмите «Сохранить и перенести», чтобы поставить его к прицелу.", 4000));
            if (mc.player != null) {
                module.openEditor();
            }
        }
    }

    private void saveData() {
        if (module == null) return;
        module.getStructure().copyFrom(data);
        module.getStructure().clearAnchor();
        module.saveStructure();
    }

    private void restoreAbilities(LocalPlayer p) {
        Abilities ab = p.getAbilities();
        ab.mayfly = savedAllowFlying;
        ab.flying = savedFlying;
        ab.invulnerable = savedInvulnerable;
        ab.instabuild = savedCreative;
        p.noPhysics = savedNoClip;
        p.getInventory().setSelectedSlot(savedSlot);
    }

    private void teleportClient(LocalPlayer p, double x, double y, double z) {
        p.xo = x;
        p.yo = y;
        p.zo = z;
        p.xOld = x;
        p.yOld = y;
        p.zOld = z;
        p.setPos(x, y, z);
        p.fallDistance = 0f;
    }

    public void onMouseButton(int button, int action) {
        if (!active || mc.player == null || mc.level == null) return;
        if (action != GLFW.GLFW_PRESS) return;

        RayHit hit = raycast();
        if (hit == null) return;

        if (button == 0) {

            if (hit.breakPos() != null) {
                int rx = hit.breakPos().getX() - origin.getX();
                int ry = hit.breakPos().getY() - origin.getY();
                int rz = hit.breakPos().getZ() - origin.getZ();
                if (data.remove(rx, ry, rz)) {
                    mc.player.swing(InteractionHand.MAIN_HAND);
                }
            }
        } else if (button == 1) {

            if (hit.placePos() == null) return;
            String blockId = heldBlockId();
            if (blockId == null) {
                darkvisuals.getInstance().getNotifyManager().add(new Notify(NotifyIcons.failIcon,
                        "Возьмите блок в руку, чтобы ставить его.", 1500));
                return;
            }
            int rx = hit.placePos().getX() - origin.getX();
            int ry = hit.placePos().getY() - origin.getY();
            int rz = hit.placePos().getZ() - origin.getZ();
            if (!inBounds(rx, ry, rz) || data.contains(rx, ry, rz)) return;
            data.set(rx, ry, rz, blockId);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private String heldBlockId() {
        ItemStack stack = mc.player.getMainHandItem();
        if (stack.getItem() instanceof BlockItem blockItem) {
            Block block = blockItem.getBlock();
            if (block != Blocks.AIR) return BuiltInRegistries.BLOCK.getKey(block).toString();
        }
        return null;
    }

    private boolean inBounds(int relX, int relY, int relZ) {
        return relX >= 0 && relX < PLATFORM_SIZE
                && relZ >= 0 && relZ < PLATFORM_SIZE
                && relY >= 0 && relY < StructureData.MAX_HEIGHT;
    }

    public record RayHit(BlockPos breakPos, BlockPos placePos) {}

    public RayHit raycast() {
        if (mc.player == null) return null;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = mc.player.getViewVector(1.0f);

        int steps = (int) (REACH / STEP);
        int pcx = Mth.floor(eye.x), pcy = Mth.floor(eye.y), pcz = Mth.floor(eye.z);
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();

        for (int i = 1; i <= steps; i++) {
            double t = i * STEP;
            int cx = Mth.floor(eye.x + dir.x * t);
            int cy = Mth.floor(eye.y + dir.y * t);
            int cz = Mth.floor(eye.z + dir.z * t);
            if (cx == pcx && cy == pcy && cz == pcz) continue;

            Direction side = sideFromDir(dir);

            if (data.contains(cx - ox, cy - oy, cz - oz)) {
                BlockPos abs = new BlockPos(cx, cy, cz);
                return new RayHit(abs, abs.relative(side));
            }

            if (cy == oy && inBounds(cx - ox, 0, cz - oz) && !data.contains(cx - ox, 0, cz - oz)) {
                return new RayHit(null, new BlockPos(cx, cy, cz));
            }

            pcx = cx;
            pcy = cy;
            pcz = cz;
        }
        return null;
    }

    private Direction sideFromDir(Vec3 dir) {
        double ax = Math.abs(dir.x), ay = Math.abs(dir.y), az = Math.abs(dir.z);
        if (ax >= ay && ax >= az) return dir.x > 0 ? Direction.WEST : Direction.EAST;
        if (ay >= ax && ay >= az) return dir.y > 0 ? Direction.DOWN : Direction.UP;
        return dir.z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!active) return;

        if (mc.player == null || mc.level == null) {
            active = false;
            saveData();
            return;
        }

        Abilities ab = mc.player.getAbilities();
        ab.instabuild = true;
        ab.mayfly = true;
        ab.flying = true;
        ab.invulnerable = true;

        if (mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0f) {
            restoreAbilities(mc.player);
            active = false;
            saveData();
            mc.player.respawn();
            return;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (!active || mc.player == null || mc.level == null) return;

        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();

        AABB floor = new AABB(ox, oy, oz,
                ox + PLATFORM_SIZE, oy + 0.08, oz + PLATFORM_SIZE);
        Render3D.renderBox(e.getMatrices(), floor, new Color(120, 170, 255, 55));
        Render3D.renderBoxOutline(e.getMatrices(), floor, new Color(120, 170, 255, 190));
        for (int i = 4; i < PLATFORM_SIZE; i += 4) {
            Render3D.drawLine(
                    new Vec3(ox + i, oy + 0.02, oz),
                    new Vec3(ox + i, oy + 0.02, oz + PLATFORM_SIZE),
                    new Color(255, 255, 255, 45).getRGB(), 1f);
            Render3D.drawLine(
                    new Vec3(ox, oy + 0.02, oz + i),
                    new Vec3(ox + PLATFORM_SIZE, oy + 0.02, oz + i),
                    new Color(255, 255, 255, 45).getRGB(), 1f);
        }

        StructureRenderer.renderBlocks(e.getMatrices(), data.getBlocks(), origin, 1.0f);

        RayHit hit = raycast();
        if (hit != null) {
            if (hit.breakPos() != null) {
                Render3D.renderBoxOutline(e.getMatrices(),
                        new AABB(hit.breakPos()).deflate(0.002), new Color(255, 90, 90, 220));
            } else if (hit.placePos() != null) {
                Render3D.renderBoxOutline(e.getMatrices(),
                        new AABB(hit.placePos()).deflate(0.002), new Color(255, 255, 255, 170));
            }
        }
    }
}
