package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import dev.darkvisuals.modules.settings.impl.ListSetting;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.client.managers.ThemeManager;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.resources.Identifier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class WorldParticles extends Module implements ThemeManager.ThemeChangeListener {

    private final NumberSetting particleSize = new NumberSetting("Размер", 0.15f, 0.05f, 0.20f, 0.01f);
    private final NumberSetting maxParticles = new NumberSetting("Количество", 150f, 20f, 500f, 5f);
    private final NumberSetting spawnInterval = new NumberSetting("Интервал спавна", 60f, 10f, 200f, 10f);
    private final float spawnRadius = 10f;

    private final ListSetting mode = new ListSetting(
            "Режим",
            true,
            new BooleanSetting("Простой", true),
            new BooleanSetting("Взлет", false)
    );

    private final BooleanSetting randomColor = new BooleanSetting("Рандомный цвет", false);
    private final BooleanSetting glossy = new BooleanSetting("Глянцевые", false);

    private static final Identifier GLOW = darkvisuals.id("hud/glow.png");

    private final ThemeManager themeManager;
    private Color currentColor;
    private final List<Particle> particles = new ArrayList<>();
    private long lastSpawnTime = 0;
    private ClientLevel world;

    public WorldParticles() {
        super("Snow", Category.Render, "Красивые частицы снега");
        getSettings().add(particleSize);
        getSettings().add(maxParticles);
        getSettings().add(spawnInterval);
        getSettings().add(mode);
        getSettings().add(randomColor);
        getSettings().add(glossy);
        this.themeManager = ThemeManager.getInstance();
        this.currentColor = themeManager.getThemeColor();
        themeManager.addThemeChangeListener(this);
    }

    @EventHandler
    public void onTick(EventTick event) { updateWorld(); }

    private void updateWorld() {
        if (world == mc.level) return;
        world = mc.level;
        particles.clear();
        lastSpawnTime = 0;
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        updateWorld();
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();
        boolean rising = isVzletMode();

        if (now - lastSpawnTime >= spawnInterval.getValue()) {
            spawnParticle(rising);
            lastSpawnTime = now;
        }

        particles.removeIf(p -> {
            if (now - p.spawnTime > p.lifeTime) return true;
            p.updateMotion(rising);
            return p.pos.y < -2;
        });

        if (particles.isEmpty()) return;
        float light = Math.max(0.5f, 1.0f - mc.level.getLightLevelDependentMagicValue(mc.player.blockPosition()));
        float size = particleSize.getValue();
        boolean glossyParticles = glossy.getValue();
        Render3D.beginBillboardBatch(GLOW);
        for (Particle p : particles) {
            if (!isInFrustum(p.pos)) continue;
            renderParticle(p, e, now, rising, glossyParticles, light, size);
        }
        Render3D.endBillboardBatch();
    }

    private void spawnParticle(boolean rising) {
        ensureSpace();

        double radius = spawnRadius;
        Vec3 pos;
        Vec3 vel;

        if (rising) {
            pos = mc.player.position().add(
                    ThreadLocalRandom.current().nextDouble(-radius, radius),
                    0.2,
                    ThreadLocalRandom.current().nextDouble(-radius, radius)
            );
            vel = new Vec3(
                    ThreadLocalRandom.current().nextDouble(-0.01, 0.01),
                    0.03,
                    ThreadLocalRandom.current().nextDouble(-0.01, 0.01)
            );
        } else {
            pos = mc.player.position().add(
                    ThreadLocalRandom.current().nextDouble(-radius, radius),
                    ThreadLocalRandom.current().nextDouble(5, 8),
                    ThreadLocalRandom.current().nextDouble(-radius, radius)
            );
            vel = new Vec3(
                    ThreadLocalRandom.current().nextDouble(-0.01, 0.01),
                    -0.01,
                    ThreadLocalRandom.current().nextDouble(-0.01, 0.01)
            );
        }

        Color themeColor = themeManager.getCurrentTheme().getBackgroundColor();
        Color color = randomColor.getValue()
                ? new Color(ThreadLocalRandom.current().nextInt(256),
                ThreadLocalRandom.current().nextInt(256),
                ThreadLocalRandom.current().nextInt(256))
                : themeColor;

        particles.add(new Particle(pos, vel, 5000, color));
    }

    private void ensureSpace() {
        while (particles.size() >= maxParticles.getValue() && !particles.isEmpty()) {
            particles.remove(0);
        }
    }

    private boolean isInFrustum(Vec3 pos) {
        return dev.darkvisuals.compat.LegacyWorldHooks.visible(
                new net.minecraft.world.phys.AABB(pos.add(-0.2, -0.2, -0.2), pos.add(0.2, 0.2, 0.2)));
    }

    private void renderParticle(Particle p, EventRender3D.Game e, long now, boolean rising,
                                boolean glossy, float lightFactor, float baseSize) {
        float life = p.getLifeProgress(now);

        float sizeFactor;
        if (life < 0.2f) sizeFactor = life / 0.2f;
        else if (life > 0.8f) sizeFactor = (1 - life) / 0.2f;
        else sizeFactor = 1f;

        float heightFactor = 1f;
        if (!rising && p.pos.y < 1.5) heightFactor = (float) (p.pos.y / 1.5);

        float size = baseSize * sizeFactor * heightFactor;
        int alpha = Math.max(0, Math.min(255, (int) (255 * sizeFactor * heightFactor * lightFactor)));

        int rgb = p.color.getRGB() & 0xFFFFFF;
        int rgbaMain = alpha << 24 | rgb;
        if (glossy) {

            Render3D.batchBillboard(e.getMatrices(), p.pos, size * 2.5f, rgbaMain);
            Render3D.batchBillboard(e.getMatrices(), p.pos, size * 1.5f, rgbaMain);
        } else {

            int rgbaSoft = (int) (alpha * .65f) << 24 | rgb;
            Render3D.batchBillboard(e.getMatrices(), p.pos, size * 2.2f, rgbaSoft);
            Render3D.batchBillboard(e.getMatrices(), p.pos, size * 1.2f, rgbaMain);
            int whiteAlpha = Math.min(255, alpha + 50);
            int rgbaWhite = whiteAlpha << 24 | 0xFFFFFF;
            Render3D.batchBillboard(e.getMatrices(), p.pos, size * 0.5f, rgbaWhite);
        }
    }

    private boolean isVzletMode() {
        BooleanSetting vzlet = mode.getName("Взлет");
        return vzlet != null && vzlet.getValue();
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) {
        this.currentColor = theme.getBackgroundColor();

        for (Particle p : particles) {
            p.color = this.currentColor;
        }
    }

    @Override
    public void onDisable() {
        particles.clear();
        world = null;
        lastSpawnTime = 0;
        themeManager.removeThemeChangeListener(this);
        super.onDisable();
    }

    private class Particle {
        Vec3 pos;
        Vec3 vel;
        long spawnTime;
        long lifeTime;
        Color color;

        Particle(Vec3 pos, Vec3 vel, long lifeTime, Color color) {
            this.pos = pos;
            this.vel = vel;
            this.spawnTime = System.currentTimeMillis();
            this.lifeTime = lifeTime;
            this.color = color;
        }

        void updateMotion(boolean vzlet) {
            double motionRandom = 0.002;

            vel = vel.add(
                    (ThreadLocalRandom.current().nextDouble() - 0.5) * motionRandom,
                    (ThreadLocalRandom.current().nextDouble() - 0.5) * motionRandom * 0.5,
                    (ThreadLocalRandom.current().nextDouble() - 0.5) * motionRandom
            );

            if (vzlet) vel = new Vec3(vel.x, 0.03, vel.z);
            else vel = new Vec3(vel.x, -0.005 + Math.sin((System.currentTimeMillis() - spawnTime) / 500.0) * 0.002, vel.z);

            pos = pos.add(vel);
        }

        float getLifeProgress(long now) {
            return (float) (now - spawnTime) / lifeTime;
        }
    }
}
