package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import dev.darkvisuals.modules.settings.impl.ListSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import java.util.concurrent.ThreadLocalRandom;

public class DamageParticles extends Module implements ThemeManager.ThemeChangeListener {

    private final NumberSetting dmgCount      = new NumberSetting("setting.amount", 30f, 10f, 50f, 1f);
    private final NumberSetting dmgSize       = new NumberSetting("setting.size", 30f, 10f, 50f, 1f);
    private final NumberSetting scatterStrength = new NumberSetting("setting.scatter", 0.07f, 0.01f, 0.2f, 0.01f);
    private final NumberSetting animSpeed     = new NumberSetting("setting.speed", 1.0f, 0.25f, 3.0f, 0.05f);
    private final NumberSetting lifeTimeSec   = new NumberSetting(I18n.get("setting.lifetime"), 10f, 1f, 20f, 1f);
    private final ListSetting mode            = new ListSetting(I18n.get("setting.animationMode"), true,
            new BooleanSetting("mode.bouncy", true),
            new BooleanSetting("mode.legacy", false)
    );

    private final ListSetting textures = new ListSetting(
            "setting.textures",
            false,
            new BooleanSetting("setting.star", true),
            new BooleanSetting("setting.heart", false),
            new BooleanSetting("setting.dollar", false),
            new BooleanSetting("setting.circle", false),
            new BooleanSetting("setting.amongus", false)
    );

    private static final Identifier STAR    = darkvisuals.id("hud/star.png");
    private static final Identifier HEART   = darkvisuals.id("hud/heart.png");
    private static final Identifier DOLLAR  = darkvisuals.id("hud/dollar.png");
    private static final Identifier CIRCLE  = darkvisuals.id("hud/circle.png");
    private static final Identifier AMONGUS = darkvisuals.id("hud/amongus.png");

    private static int maxParticles = 500;
    private static final double HOVER_HEIGHT = 0.03;
    private static final double CAMERA_BIAS = 0.02;
    private static final double MICRO_BOUNCE_EPS = 0.02;
    private final ThemeManager themeManager;
    private Color currentColor;
    private final java.util.ArrayList<Particle> particles = new java.util.ArrayList<>();
    private final java.util.ArrayList<PendingSpawn> pending = new java.util.ArrayList<>();

    public DamageParticles() {
        super("DamageParticles", Category.Render, I18n.get("module.damageparticles.description"));
        getSettings().add(dmgCount);
        getSettings().add(dmgSize);
        getSettings().add(scatterStrength);
        getSettings().add(animSpeed);
        getSettings().add(lifeTimeSec);
        getSettings().add(mode);
        getSettings().add(textures);
        this.themeManager = ThemeManager.getInstance();
        this.currentColor = themeManager.getThemeColor();
        themeManager.addThemeChangeListener(this);

        maxParticles = 500;
    }

    @EventHandler
    private void onAttackEntity(EventAttackEntity e) {
        if (fullNullCheck()) return;
        if (e.getTarget() == mc.player) return;
        if (!(e.getTarget() instanceof LivingEntity entity)) return;
        if (!entity.isAlive()) return;
        if (!e.isEffectsAllowed()) return;

        if (!e.canProcess()) return;

        List<Identifier> textures = getSelectedTextures();
        if (textures.isEmpty()) return;

        boolean legacyMode = mode.getName("mode.legacy") != null && mode.getName("mode.legacy").getValue();

        int spawnCount = Math.round(dmgCount.getValue());
        if (legacyMode) {
            Vec3 base = entity.position().add(0, entity.getBbHeight() / 2f, 0);
            for (int i = 0; i < spawnCount; i++) {
                ensureSpace();
                Identifier tex = textures.get(ThreadLocalRandom.current().nextInt(textures.size()));
                long lifeMs = (long) (lifeTimeSec.getValue() * 1000L);
                Particle p = Particle.createLegacy(this, base, tex, lifeMs, scatterStrength.getValue());
                particles.add(p);
            }
            return;
        }

        Vec3 base;
        HitResult ch = mc.hitResult;
        if (ch != null && ch.getType() == HitResult.Type.ENTITY) {
            EntityHitResult ehr = (EntityHitResult) ch;
            if (ehr.getEntity() == e.getTarget()) {
                base = ehr.getLocation();
            } else {
                base = computeHitOnEntityAABB(entity);
            }
        } else {
            base = computeHitOnEntityAABB(entity);
        }
        if (base == null) {
            base = entity.position().add(0, entity.getBbHeight() / 2f, 0);
        }

        Vec3 attackerEye = e.getPlayer() != null ? e.getPlayer().getEyePosition() : mc.player.getEyePosition();
        Vec3 preferredDir = base.subtract(attackerEye);
        if (preferredDir.lengthSqr() == 0) preferredDir = mc.player.getViewVector(1.0f);
        preferredDir = preferredDir.normalize();
        for (int i = 0; i < spawnCount; i++) {
            ensureSpace();
            Identifier tex = textures.get(ThreadLocalRandom.current().nextInt(textures.size()));
            long lifeMs = (long) (lifeTimeSec.getValue() * 1000L);
            Particle p = Particle.createDamage(this, base, tex, lifeMs, scatterStrength.getValue(), preferredDir);
            particles.add(p);
        }
    }

    private Vec3 computeHitOnEntityAABB(LivingEntity entity) {
        Vec3 start = mc.player.getEyePosition();
        Vec3 dir = mc.player.getViewVector(1.0f);
        Vec3 end = start.add(dir.scale(6.0));
        AABB bb = entity.getBoundingBox();
        Optional<Vec3> res = bb.clip(start, end);
        return res.orElse(null);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();

        boolean bouncyMode = mode.getName("mode.bouncy") != null && mode.getName("mode.bouncy").getValue();
        if (bouncyMode) {
            if (!pending.isEmpty()) {
                for (int i = pending.size() - 1; i >= 0; i--) {
                    PendingSpawn ps = pending.get(i);
                    if (ps.entity == null || !ps.entity.isAlive()) {
                        pending.remove(i);
                        continue;
                    }
                    if (ps.entity.hurtTime > 0) {
                        List<Identifier> textures = getSelectedTextures();
                        if (!textures.isEmpty()) {
                            for (int j = 0; j < dmgCount.getValue(); j++) {
                                ensureSpace();
                                Identifier tex = textures.get(ThreadLocalRandom.current().nextInt(textures.size()));
                                long lifeMs = (long) (lifeTimeSec.getValue() * 1000L);
                                Vec3 attackerEye2 = mc.player != null ? mc.player.getEyePosition() : ps.impactPoint;
                                Vec3 preferredDir2 = ps.impactPoint.subtract(attackerEye2);
                                if (preferredDir2.lengthSqr() == 0) preferredDir2 = new Vec3(0, 1, 0);
                                preferredDir2 = preferredDir2.normalize();
                                Particle p = Particle.createDamage(this, ps.impactPoint, tex, lifeMs, scatterStrength.getValue(), preferredDir2);
                                particles.add(p);
                            }
                        }
                        pending.remove(i);
                    } else if (now - ps.createdAt > 250L) {
                        pending.remove(i);
                    }
                }
            }
        } else {
            pending.clear();
        }

        maxParticles = 500;

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            if ((now - p.spawnTime > p.lifeTime) || (mc.player.position().distanceTo(p.pos) > 100)) {
                particles.remove(i);
            }
        }

        Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
        for (int i = 0, size = particles.size(); i < size; i++) {
            Particle p = particles.get(i);

            p.updatePhysics();

            float f = Math.max(0f, 1 - ((now - p.spawnTime) / (float) p.lifeTime));
            int alpha = (int) (255 * 0.8f * f);
            if (alpha <= 0) continue;

            float worldSize = dmgSize.getValue() * 0.04f * 0.3f * f;

            Color themeColor = themeManager.getCurrentTheme().getBackgroundColor();
            Color color = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), alpha);
            Vec3 toCam = cameraPos.subtract(p.pos);
            Vec3 renderPos = toCam.lengthSqr() > 0 ? p.pos.add(toCam.normalize().scale(CAMERA_BIAS)) : p.pos;
            Render3D.drawBillboardTexture(e.getMatrices(), renderPos, worldSize, p.tex, color);
        }
    }

    private void ensureSpace() {
        int size = particles.size();
        if (size >= maxParticles) {
            int toRemove = size - maxParticles + 1;
            if (toRemove > 0) particles.subList(0, toRemove).clear();
        }
    }

    private boolean isInView(Vec3 pos) {
        return dev.darkvisuals.compat.LegacyWorldHooks.visible(new AABB(pos.add(-0.2, -0.2, -0.2), pos.add(0.2, 0.2, 0.2)));
    }

    private boolean isVisible(Vec3 pos) {
        Vec3 start = mc.player.getEyePosition();
        net.minecraft.world.level.ClipContext ctx = new net.minecraft.world.level.ClipContext(
                start, pos,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                mc.player
        );
        HitResult hr = mc.level.clip(ctx);
        return hr.getType() == HitResult.Type.MISS || hr.getLocation().distanceTo(pos) < 0.1;
    }

    private boolean isSolidAt(BlockPos pos) {
        if (mc.level == null) return false;
        var state = mc.level.getBlockState(pos);

        return !state.getCollisionShape(mc.level, pos).isEmpty();
    }

    private double groundDistance(Vec3 pos) {
        if (mc.level == null) return -1;
        BlockPos base = new BlockPos((int)Math.floor(pos.x), (int)Math.floor(pos.y), (int)Math.floor(pos.z));
        double best = Double.MAX_VALUE;

        for (int dy = 0; dy <= 1; dy++) {
            BlockPos check = base.below(dy);
            var state = mc.level.getBlockState(check);
            var shape = state.getCollisionShape(mc.level, check);
            if (shape.isEmpty()) continue;

            net.minecraft.world.phys.AABB bb = shape.bounds();
            double topY = check.getY() + bb.maxY;
            if (pos.y >= topY) {
                double dist = pos.y - topY;
                if (dist < best) best = dist;
            }
        }

        return best == Double.MAX_VALUE ? -1 : best;
    }

    private double groundTopY(Vec3 pos) {
        if (mc.level == null) return Double.NaN;
        BlockPos base = new BlockPos((int)Math.floor(pos.x), (int)Math.floor(pos.y), (int)Math.floor(pos.z));
        double top = -Double.MAX_VALUE;
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos check = base.below(dy);
            var state = mc.level.getBlockState(check);
            var shape = state.getCollisionShape(mc.level, check);
            if (shape.isEmpty()) continue;
            net.minecraft.world.phys.AABB bb = shape.bounds();
            double ty = check.getY() + bb.maxY;
            if (pos.y >= ty && ty > top) top = ty;
        }
        return top == -Double.MAX_VALUE ? Double.NaN : top;
    }

    private List<Identifier> getSelectedTextures() {
        List<Identifier> list = new ArrayList<>();
        for (BooleanSetting b : textures.getToggled()) {
            String n = b.getName();
            if ("setting.star".equals(n)) list.add(STAR);
            else if ("setting.heart".equals(n)) list.add(HEART);
            else if ("setting.dollar".equals(n)) list.add(DOLLAR);
            else if ("setting.circle".equals(n)) list.add(CIRCLE);
            else if ("setting.amongus".equals(n)) list.add(AMONGUS);
        }
        return list;
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) {
        this.currentColor = theme.getBackgroundColor();
    }

    private static class PendingSpawn {
        final LivingEntity entity;
        final Vec3 impactPoint;
        final long createdAt;
        PendingSpawn(LivingEntity entity, Vec3 impactPoint, long createdAt) {
            this.entity = entity;
            this.impactPoint = impactPoint;
            this.createdAt = createdAt;
        }
    }

    private static class Particle {
        Vec3 pos;
        Vec3 velocityPhysics;
        Identifier tex;
        long spawnTime;
        long lifeTime;
        long collisionTime = -1;
        float alpha = 0.8f;
        int bounces = 0;
        final DamageParticles owner;
        final boolean legacy;

        Particle(DamageParticles owner, boolean legacy, Vec3 pos, Vec3 vel, Identifier tex, long lifeTime){
            this.owner = owner;
            this.legacy = legacy;
            this.pos = pos;
            this.velocityPhysics = vel;
            this.tex = tex;
            this.spawnTime = System.currentTimeMillis() - 30L;
            this.lifeTime = lifeTime;
        }

        static Particle createDamage(DamageParticles owner, Vec3 pos, Identifier tex, long lifeTime, float scatter, Vec3 preferredDir) {
            double speedJitter = ThreadLocalRandom.current().nextDouble(0.2, 0.4);

            double jx = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            double jy = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            double jz = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            Vec3 spawnPos = pos.add(jx, jy, jz);

            double theta = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2.0);
            double u = ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
            double r = Math.sqrt(1 - u * u);
            double sx = r * Math.cos(theta);
            double sy = u;
            double sz = r * Math.sin(theta);

            Vec3 dir = new Vec3(sx, -Math.abs(sy), sz).normalize();

            double baseline = 0.07;
            double speedScale = Math.max(0.4, Math.min(2.5, scatter / baseline));
            double baseSpeed = ThreadLocalRandom.current().nextDouble(0.02, 0.25) * speedScale;
            Vec3 velocity = dir.scale(baseSpeed * speedJitter);

            return new Particle(owner, false, spawnPos, velocity, tex, lifeTime);
        }

        static Particle createLegacy(DamageParticles owner, Vec3 pos, Identifier tex, long lifeTime, float scatter) {
            double speedJitter = ThreadLocalRandom.current().nextDouble(0.2, 0.4);

            double jx = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            double jy = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            double jz = ThreadLocalRandom.current().nextDouble(-scatter, scatter);
            Vec3 spawnPos = pos.add(jx, jy, jz);

            double theta = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2.0);
            double u = ThreadLocalRandom.current().nextDouble(-1.0, 1.0);
            double r = Math.sqrt(1 - u * u);
            double sx = r * Math.cos(theta);
            double sy = u;
            double sz = r * Math.sin(theta);

            Vec3 dir = new Vec3(sx, -Math.abs(sy), sz).normalize();

            double baseline = 0.07;
            double speedScale = Math.max(0.4, Math.min(2.5, scatter / baseline));
            double baseSpeed = ThreadLocalRandom.current().nextDouble(0.04, 0.12) * speedScale;
            Vec3 velocity = dir.scale(baseSpeed * speedJitter);

            return new Particle(owner, true, spawnPos, velocity, tex, lifeTime);
        }

        void updatePhysics() {

            double s = owner.animSpeed.getValue();
            double gravity = 0.00006;
            velocityPhysics = velocityPhysics.subtract(0, gravity * s, 0);
            if (velocityPhysics.y < -0.08) {
                velocityPhysics = new Vec3(velocityPhysics.x, -0.08, velocityPhysics.z);
            }

            Vec3 prevPos = pos;
            Vec3 step = velocityPhysics.scale(s);
            Vec3 nextPos = pos.add(step);

            if (owner.mc.level != null) {
                net.minecraft.world.level.ClipContext ctx = new net.minecraft.world.level.ClipContext(
                        prevPos,
                        nextPos,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        owner.mc.player
                );
                net.minecraft.world.phys.HitResult hit = owner.mc.level.clip(ctx);
                if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                    net.minecraft.world.phys.BlockHitResult bhr = (net.minecraft.world.phys.BlockHitResult) hit;

                    final double eps = 0.002;
                    switch (bhr.getDirection().getAxis()) {
                        case X -> {
                            boolean positive = (bhr.getDirection() == net.minecraft.core.Direction.EAST);
                            double nx = hit.getLocation().x + (positive ? eps : -eps);
                            nextPos = new Vec3(nx, hit.getLocation().y, hit.getLocation().z);
                            velocityPhysics = new Vec3(-velocityPhysics.x * 0.4, velocityPhysics.y, velocityPhysics.z * 0.88);
                        }
                        case Z -> {
                            boolean positive = (bhr.getDirection() == net.minecraft.core.Direction.SOUTH);
                            double nz = hit.getLocation().z + (positive ? eps : -eps);
                            nextPos = new Vec3(hit.getLocation().x, hit.getLocation().y, nz);
                            velocityPhysics = new Vec3(velocityPhysics.x * 0.88, velocityPhysics.y, -velocityPhysics.z * 0.4);
                        }
                        case Y -> {

                            boolean up = (bhr.getDirection() == net.minecraft.core.Direction.UP);
                            double ny = hit.getLocation().y + (up ? HOVER_HEIGHT : -eps);
                            nextPos = new Vec3(hit.getLocation().x, ny, hit.getLocation().z);
                            if (!up) {

                                velocityPhysics = new Vec3(velocityPhysics.x * 0.9, -velocityPhysics.y * 0.3, velocityPhysics.z * 0.9);
                            }
                        }
                    }
                }
            }

            double groundY = owner.groundTopY(nextPos);
            if (!Double.isNaN(groundY) && nextPos.y <= groundY + HOVER_HEIGHT) {

                pos = new Vec3(nextPos.x, groundY + HOVER_HEIGHT, nextPos.z);

                if (velocityPhysics.y <= 0.0) {
                    if (bounces < 3) {
                        double restitution = 0.18 * Math.pow(0.6, Math.max(0, bounces));
                        double newVy = -velocityPhysics.y * restitution;
                        newVy = Math.min(newVy, 0.04);
                        newVy = Math.max(newVy, 0.01);
                        bounces++;
                        velocityPhysics = new Vec3(velocityPhysics.x * 0.88, newVy, velocityPhysics.z * 0.88);
                    } else {
                        velocityPhysics = new Vec3(velocityPhysics.x * 0.85, 0.0, velocityPhysics.z * 0.85);
                    }
                }
            } else {
                pos = nextPos;
            }
            double drag = Math.pow(0.998, s);
            velocityPhysics = velocityPhysics.scale(drag);
        }

        float getLifeProgress(long now) {
            return (float)(now - spawnTime) / lifeTime;
        }
    }

    private void resolveEntityClipping(Particle p) {
        if (mc.level == null) return;
        AABB query = new AABB(p.pos.add(-0.2, -0.2, -0.2), p.pos.add(0.2, 0.2, 0.2));
        java.util.List<Entity> entities = mc.level.getEntities(null, query);
        for (Entity ent : entities) {
            AABB bb = ent.getBoundingBox();
            if (bb.contains(p.pos)) {
                double dxMin = p.pos.x - bb.minX;
                double dxMax = bb.maxX - p.pos.x;
                double dzMin = p.pos.z - bb.minZ;
                double dzMax = bb.maxZ - p.pos.z;
                double dyMin = p.pos.y - bb.minY;
                double dyMax = bb.maxY - p.pos.y;
                double minPen = dxMin;
                int axis = 0;
                boolean positive = false;
                if (dxMax < minPen) { minPen = dxMax; axis = 0; positive = true; }
                if (dzMin < minPen) { minPen = dzMin; axis = 2; positive = false; }
                if (dzMax < minPen) { minPen = dzMax; axis = 2; positive = true; }
                if (dyMin < minPen) { minPen = dyMin; axis = 1; positive = false; }
                if (dyMax < minPen) { minPen = dyMax; axis = 1; positive = true; }

                if (axis == 0) {
                    double nx = positive ? (bb.maxX + 0.01) : (bb.minX - 0.01);
                    p.pos = new Vec3(nx, p.pos.y, p.pos.z);
                    p.velocityPhysics = new Vec3(p.velocityPhysics.x * -0.4, p.velocityPhysics.y, p.velocityPhysics.z);
                } else if (axis == 2) {
                    double nz = positive ? (bb.maxZ + 0.01) : (bb.minZ - 0.01);
                    p.pos = new Vec3(p.pos.x, p.pos.y, nz);
                    p.velocityPhysics = new Vec3(p.velocityPhysics.x, p.velocityPhysics.y, p.velocityPhysics.z * -0.4);
                } else {
                    double ny = positive ? (bb.maxY + HOVER_HEIGHT) : (bb.minY - 0.01);
                    p.pos = new Vec3(p.pos.x, ny, p.pos.z);
                    p.velocityPhysics = new Vec3(p.velocityPhysics.x, -p.velocityPhysics.y * 0.3, p.velocityPhysics.z);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        particles.clear();
        pending.clear();
        themeManager.removeThemeChangeListener(this);
        super.onDisable();
    }

}
