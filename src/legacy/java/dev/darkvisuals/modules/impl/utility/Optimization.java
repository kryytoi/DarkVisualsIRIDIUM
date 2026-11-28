package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ButtonSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;

public class Optimization extends Module {

    private ParticleStatus oldParticles = ParticleStatus.ALL;
    private double oldEntityDistance = 1.0;
    private int oldBiomeBlendRadius = 2;
    private boolean oldEntityShadows = true;
    private GraphicsPreset oldGraphics = GraphicsPreset.FANCY;
    private CloudStatus oldClouds = CloudStatus.FANCY;
    private boolean oldAo = true;
    private boolean oldBobView = true;
    private int oldMipmap = 4;
    private int oldMaxFps = 120;
    private boolean oldVsync = true;
    private int oldViewDistance = 12;
    private int oldSimulationDistance = 12;
    private double oldFovEffectScale = 1.0;
    private double oldScreenEffectScale = 1.0;

    private net.minecraft.client.OptionInstance<Double> screenEffectOption;

    private long lastCleanup = 0L;

    public @NotNull BooleanSetting dynamicFps = new BooleanSetting("Динамический ФПС", false);
    public @NotNull NumberSetting backgroundFps = new NumberSetting("ФПС в фоне", 15f, 1f, 60f, 1f, dynamicFps::getValue);

    public @NotNull BooleanSetting hideEntities = new BooleanSetting("Скрывать сущности", false);

    public @NotNull BooleanSetting hidePlayers = new BooleanSetting("Скрывать игроков", false);

    public @NotNull BooleanSetting hideBlockEntities = new BooleanSetting("Скрывать блоки-сущности", false);

    public @NotNull BooleanSetting hideItems = new BooleanSetting("Скрывать выпавшие предметы", false);

    public @NotNull BooleanSetting limitParticles = new BooleanSetting("Лимит частиц", false);
    public @NotNull NumberSetting particleLimit = new NumberSetting("Максимум частиц", 200f, 0f, 2000f, 10f, limitParticles::getValue);

    public @NotNull BooleanSetting slowerLight = new BooleanSetting("Реже обновлять свет", false);

    public @NotNull BooleanSetting reduceViewDistance = new BooleanSetting("Уменьшить дальность прорисовки", false);
    public @NotNull NumberSetting viewDistanceLimit = new NumberSetting("Лимит дальности прорисовки", 8f, 2f, 32f, 1f, reduceViewDistance::getValue);

    public @NotNull BooleanSetting reduceSimulationDistance = new BooleanSetting("Уменьшить дальность симуляции", false);
    public @NotNull NumberSetting simulationDistanceLimit = new NumberSetting("Дальность симуляции", 5f, 2f, 32f, 1f, reduceSimulationDistance::getValue);

    public @NotNull BooleanSetting noDistortion = new BooleanSetting("Без эффектов искажения", false);

    public static final AtomicInteger renderedItemsThisFrame = new AtomicInteger(0);

    public static int lightFrameCounter = 0;

    public @NotNull BooleanSetting fpsProtector = new BooleanSetting("Защита ФПС", false);
    public @NotNull NumberSetting fpsProtectThreshold = new NumberSetting("Целевой ФПС", 60f, 20f, 240f, 5f, fpsProtector::getValue);

    public @NotNull BooleanSetting adaptiveRenderDistance = new BooleanSetting("Адаптивная дальность прорисовки", false);
    public @NotNull NumberSetting maxRenderDistance = new NumberSetting("Макс. дальность прорисовки", 8f, 4f, 32f, 1f, adaptiveRenderDistance::getValue);

    private static Optimization instance;

    public @NotNull BooleanSetting hudOptimize = new BooleanSetting("Optimizaciya HUD", false);
    public @NotNull BooleanSetting hudFastBackground = new BooleanSetting("Ploskiy fon HUD", false, hudOptimize::getValue);
    public @NotNull BooleanSetting hudStaticAnimations = new BooleanSetting("Statichnye animacii HUD", false, hudOptimize::getValue);
    public @NotNull BooleanSetting hudSlowCounters = new BooleanSetting("Redkie obnovleniya schetchikov", false, hudOptimize::getValue);
    public @NotNull BooleanSetting noWeather = new BooleanSetting("Otklyuchit pogodu", false);
    public @NotNull BooleanSetting limitFps = new BooleanSetting("Ogranichit FPS", false);
    public @NotNull NumberSetting fpsLimit = new NumberSetting("Limit FPS", 120f, 30f, 360f, 5f, limitFps::getValue);

    public @NotNull BooleanSetting asusPreset = new BooleanSetting("Пресет: 120 FPS (Стабильно)", true);
    public @NotNull ButtonSetting applyAsus = new ButtonSetting("Применить профиль 120 FPS", this::applyAsus120FpsProfile);

    public @NotNull BooleanSetting smartCulling = new BooleanSetting("Умный куллинг сущностей", true);
    public @NotNull NumberSetting maxEntityDistance = new NumberSetting("Дистанция мобов", 24f, 8f, 64f, 2f, smartCulling::getValue);
    public @NotNull NumberSetting maxPlayerDistance = new NumberSetting("Дистанция игроков", 48f, 16f, 128f, 4f, smartCulling::getValue);
    public @NotNull NumberSetting maxItemDistance = new NumberSetting("Дистанция предметов", 16f, 6f, 48f, 2f, smartCulling::getValue);
    public @NotNull BooleanSetting cullArmorStands = new BooleanSetting("Скрывать невидимые стойки", true, smartCulling::getValue);
    public @NotNull BooleanSetting frustumCulling = new BooleanSetting("Куллинг вне поля зрения", true, smartCulling::getValue);

    public @NotNull BooleanSetting blockEntityCulling = new BooleanSetting("Куллинг блоков-сущностей", true);
    public @NotNull NumberSetting maxBlockEntityDistance = new NumberSetting("Дистанция блоков-сущностей", 24f, 8f, 64f, 2f, blockEntityCulling::getValue);

    public @NotNull BooleanSetting noFog = new BooleanSetting("Отключить туман (No Fog)", true);
    public @NotNull BooleanSetting ramCleaner = new BooleanSetting("Авто-очистка ОЗУ (GC)", true);

    private double baseEntityDistance = 1.0;
    private boolean adaptiveActive = false;

    private boolean lastFocused = true;
    private Field particlesMapField;

    public Optimization() {
        super("Оптимизация", Category.Utility, "Моментально повышает ФПС, убирая лишнюю нагрузку");

        getSettings().add(asusPreset);
        getSettings().add(applyAsus);
        getSettings().add(smartCulling);
        getSettings().add(maxEntityDistance);
        getSettings().add(maxPlayerDistance);
        getSettings().add(maxItemDistance);
        getSettings().add(cullArmorStands);
        getSettings().add(frustumCulling);
        getSettings().add(blockEntityCulling);
        getSettings().add(maxBlockEntityDistance);
        getSettings().add(noFog);
        getSettings().add(ramCleaner);
        getSettings().add(dynamicFps);
        getSettings().add(backgroundFps);
        getSettings().add(hideEntities);
        getSettings().add(hidePlayers);
        getSettings().add(hideBlockEntities);
        getSettings().add(hideItems);
        getSettings().add(limitParticles);
        getSettings().add(particleLimit);
        getSettings().add(slowerLight);
        getSettings().add(reduceViewDistance);
        getSettings().add(viewDistanceLimit);
        getSettings().add(reduceSimulationDistance);
        getSettings().add(simulationDistanceLimit);
        getSettings().add(noDistortion);
        getSettings().add(fpsProtector);
        getSettings().add(fpsProtectThreshold);
        getSettings().add(adaptiveRenderDistance);
        getSettings().add(maxRenderDistance);
        getSettings().add(hudOptimize);
        getSettings().add(hudFastBackground);
        getSettings().add(hudStaticAnimations);
        getSettings().add(hudSlowCounters);
        getSettings().add(noWeather);
        getSettings().add(limitFps);
        getSettings().add(fpsLimit);
        instance = this;
    }

    @Override
    public void onEnable() {

        super.onEnable();

        if (mc.options == null) return;

        try {

            oldParticles       = mc.options.particles().get();
            oldEntityDistance  = mc.options.entityDistanceScaling().get();
            baseEntityDistance = mc.options.entityDistanceScaling().get();
            oldBiomeBlendRadius= mc.options.biomeBlendRadius().get();
            oldEntityShadows   = mc.options.entityShadows().get();
            oldGraphics        = mc.options.graphicsPreset().get();
            oldClouds          = mc.options.cloudStatus().get();
            oldAo              = mc.options.ambientOcclusion().get();
            oldBobView         = mc.options.bobView().get();
            oldMipmap          = mc.options.mipmapLevels().get();
            oldMaxFps          = mc.options.framerateLimit().get();
            oldVsync           = mc.options.enableVsync().get();
            oldViewDistance    = mc.options.renderDistance().get();
            oldSimulationDistance = mc.options.simulationDistance().get();
            oldFovEffectScale  = mc.options.fovEffectScale().get();
            OptionInstance<Double> screenOpt = findScreenEffectOption();
            oldScreenEffectScale = screenOpt != null ? screenOpt.get() : 1.0;

            if (asusPreset.getValue()) {
                applyAsus120FpsProfile();
            } else {
                mc.options.particles().set(ParticleStatus.MINIMAL);
                mc.options.entityDistanceScaling().set(0.5);
                mc.options.biomeBlendRadius().set(0);
                mc.options.entityShadows().set(false);
                mc.options.graphicsPreset().set(GraphicsPreset.FAST);
                mc.options.cloudStatus().set(CloudStatus.OFF);
                mc.options.ambientOcclusion().set(false);
                mc.options.bobView().set(false);
                mc.options.mipmapLevels().set(0);
                mc.options.framerateLimit().set(getEffectiveMaxFps());
                mc.options.enableVsync().set(false);
            }

            if (reduceViewDistance.getValue()) {
                int limit = Math.round(viewDistanceLimit.getValue());
                if (mc.options.renderDistance().get() > limit) {
                    mc.options.renderDistance().set(limit);
                }
            }

            if (reduceSimulationDistance.getValue()) {
                int limit = Math.round(simulationDistanceLimit.getValue());
                if (mc.options.simulationDistance().get() > limit) {
                    mc.options.simulationDistance().set(limit);
                }
            }

            if (noDistortion.getValue()) {

                mc.options.fovEffectScale().set(0.0);

                if (screenOpt != null) screenOpt.set(0.0);
            }

            lastFocused = mc.isWindowActive();

            clearRenderCaches();

            forceMemoryCleanup(true);
        } catch (Exception e) {
            System.out.println("[Optimization] Ошибка при включении: " + e.getMessage());
        }
    }

    @Override
    public void onDisable() {

        super.onDisable();

        if (mc.options == null) return;

        try {
            mc.options.particles().set(oldParticles);
            mc.options.entityDistanceScaling().set(oldEntityDistance);
            mc.options.biomeBlendRadius().set(oldBiomeBlendRadius);
            mc.options.entityShadows().set(oldEntityShadows);
            mc.options.graphicsPreset().set(oldGraphics);
            mc.options.cloudStatus().set(oldClouds);
            mc.options.ambientOcclusion().set(oldAo);
            mc.options.bobView().set(oldBobView);
            mc.options.mipmapLevels().set(oldMipmap);
            mc.options.framerateLimit().set(oldMaxFps);
            mc.options.enableVsync().set(oldVsync);
            mc.options.renderDistance().set(oldViewDistance);
            mc.options.simulationDistance().set(oldSimulationDistance);
            mc.options.fovEffectScale().set(oldFovEffectScale);
            OptionInstance<Double> screenOpt = findScreenEffectOption();
            if (screenOpt != null) screenOpt.set(oldScreenEffectScale);
        } catch (Exception e) {
            System.out.println("[Optimization] Ошибка при выключении: " + e.getMessage());
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        handleDynamicFps();
        handleParticleLimit();
        handleFpsProtector();
        handleAdaptiveRenderDistance();

        long now = System.currentTimeMillis();
        long interval = ramCleaner.getValue() ? 8_000L : 15_000L;
        if (now - lastCleanup >= interval) {
            lastCleanup = now;
            forceMemoryCleanup(false);
        }
    }

    private static final double MIN_ENTITY_DISTANCE = 0.5;

    private void setEntityDistance(double value) {
        if (mc.options == null) return;
        double clamped = Math.max(MIN_ENTITY_DISTANCE, Math.min(4.0, value));
        try {
            double current = mc.options.entityDistanceScaling().get();
            if (Math.abs(current - clamped) < 0.0001) return;
            mc.options.entityDistanceScaling().set(clamped);
        } catch (Throwable ignored) {}
    }

    private void handleFpsProtector() {
        if (mc.options == null) return;
        if (!fpsProtector.getValue()) {

            if (mc.options.entityDistanceScaling().get() != baseEntityDistance && !adaptiveRenderDistance.getValue()) {
                setEntityDistance(baseEntityDistance);
            }
            return;
        }

        try {
            int fps = dev.darkvisuals.client.util.math.Counter.getCurrentFPS();
            float target = fpsProtectThreshold.getValue();

            if (fps < target) {

                setEntityDistance(0.5);
            } else {
                setEntityDistance(baseEntityDistance);
            }
        } catch (Throwable ignored) {}
    }

    private void handleAdaptiveRenderDistance() {
        if (mc.options == null) return;
        if (!adaptiveRenderDistance.getValue()) return;

        try {
            int fps = dev.darkvisuals.client.util.math.Counter.getCurrentFPS();
            float target = fpsProtectThreshold.getValue();
            int max = Math.round(maxRenderDistance.getValue());

            if (fps < target * 0.7) {

                mc.options.renderDistance().set(Math.max(2, max / 2));
                setEntityDistance(0.5);
            } else if (fps < target) {

                mc.options.renderDistance().set(Math.max(2, (int)(max * 0.7)));
                setEntityDistance(0.6);
            } else {
                mc.options.renderDistance().set(max);
                setEntityDistance(baseEntityDistance);
            }
        } catch (Throwable ignored) {}
    }

    public static Optimization getInstanceSafe() {
        return instance;
    }

    public int getEffectiveMaxFps() {
        return limitFps.getValue() ? Math.max(30, Math.round(fpsLimit.getValue())) : 260;
    }

    public static boolean isHudFastBackground() {
        Optimization o = instance;
        return o != null && o.isToggled() && o.hudOptimize.getValue() && o.hudFastBackground.getValue();
    }

    public static boolean isHudStaticAnimations() {
        Optimization o = instance;
        return o != null && o.isToggled() && o.hudOptimize.getValue() && o.hudStaticAnimations.getValue();
    }

    public static boolean isHudSlowCounters() {
        Optimization o = instance;
        return o != null && o.isToggled() && o.hudOptimize.getValue() && o.hudSlowCounters.getValue();
    }

    public static boolean isWeatherHidden() {
        Optimization o = instance;
        return o != null && o.isToggled() && o.noWeather.getValue();
    }

    public static boolean isNoFog() {
        Optimization o = instance;
        return o != null && o.isToggled() && o.noFog.getValue();
    }

    public void applyAsus120FpsProfile() {
        limitFps.setValue(true);
        fpsLimit.setValue(120f);
        reduceViewDistance.setValue(true);
        viewDistanceLimit.setValue(6f);
        reduceSimulationDistance.setValue(true);
        simulationDistanceLimit.setValue(4f);
        smartCulling.setValue(true);
        maxEntityDistance.setValue(24f);
        maxPlayerDistance.setValue(48f);
        maxItemDistance.setValue(16f);
        cullArmorStands.setValue(true);
        frustumCulling.setValue(true);
        blockEntityCulling.setValue(true);
        maxBlockEntityDistance.setValue(24f);
        limitParticles.setValue(true);
        particleLimit.setValue(80f);
        slowerLight.setValue(true);
        noWeather.setValue(true);
        noFog.setValue(true);
        hudOptimize.setValue(true);
        hudFastBackground.setValue(true);
        hudStaticAnimations.setValue(true);
        hudSlowCounters.setValue(true);
        ramCleaner.setValue(true);

        if (mc.options != null) {
            mc.options.framerateLimit().set(120);
            mc.options.renderDistance().set(6);
            mc.options.simulationDistance().set(4);
            mc.options.enableVsync().set(false);
            mc.options.graphicsPreset().set(GraphicsPreset.FAST);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            mc.options.ambientOcclusion().set(false);
            mc.options.bobView().set(false);
            mc.options.mipmapLevels().set(0);
            mc.options.particles().set(ParticleStatus.MINIMAL);
            mc.options.entityDistanceScaling().set(0.5);
            mc.options.biomeBlendRadius().set(0);
            mc.options.entityShadows().set(false);
        }
    }

    public static boolean shouldCullEntity(Entity entity, double camX, double camY, double camZ, Frustum frustum) {
        Optimization o = instance;
        if (o == null || !o.isToggled()) return false;
        if (!o.smartCulling.getValue()) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && entity == mc.player) return false;

        if (o.cullArmorStands.getValue() && entity instanceof ArmorStand stand) {
            if (stand.isInvisible() || stand.isMarker()) return true;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (entity instanceof AbstractClientPlayer) {
            double pDist = o.maxPlayerDistance.getValue();
            if (distSq > pDist * pDist) return true;
        } else if (entity instanceof ItemEntity) {
            double iDist = o.maxItemDistance.getValue();
            if (distSq > iDist * iDist) return true;
        } else {
            double eDist = o.maxEntityDistance.getValue();
            if (distSq > eDist * eDist) return true;
        }

        if (o.frustumCulling.getValue() && frustum != null) {
            AABB box = entity.getBoundingBox().inflate(0.3);
            if (!frustum.isVisible(box)) return true;
        }

        return false;
    }

    public static boolean shouldCullBlockEntity(BlockPos pos, double camX, double camY, double camZ, Frustum frustum) {
        Optimization o = instance;
        if (o == null || !o.isToggled()) return false;
        if (o.hideBlockEntities.getValue()) return true;
        if (!o.blockEntityCulling.getValue()) return false;

        double dx = (pos.getX() + 0.5) - camX;
        double dy = (pos.getY() + 0.5) - camY;
        double dz = (pos.getZ() + 0.5) - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        double maxDist = o.maxBlockEntityDistance.getValue();
        if (distSq > maxDist * maxDist) return true;

        if (frustum != null) {
            AABB box = new AABB(pos).inflate(0.2);
            if (!frustum.isVisible(box)) return true;
        }

        return false;
    }

    public boolean isFpsProtectorActive() { return isToggled() && fpsProtector.getValue(); }

    @SuppressWarnings("unchecked")
    private OptionInstance<Double> findScreenEffectOption() {
        if (screenEffectOption != null) return screenEffectOption;
        try {
            for (Field f : net.minecraft.client.Options.class.getDeclaredFields()) {
                if (!OptionInstance.class.isAssignableFrom(f.getType())) continue;
                String n = f.getName().toLowerCase(java.util.Locale.ROOT);
                if (!n.contains("effect")) continue;
                if (!n.contains("screen") && !n.contains("nausea")) continue;
                f.setAccessible(true);
                Object value = f.get(mc.options);
                if (value instanceof OptionInstance<?> option) {
                    screenEffectOption = (OptionInstance<Double>) option;
                    return screenEffectOption;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private void handleDynamicFps() {
        if (mc.options == null) return;
        if (!dynamicFps.getValue()) return;

        boolean focused = mc.isWindowActive();
        if (focused == lastFocused) return;
        lastFocused = focused;

        try {
            if (focused) {
                mc.options.framerateLimit().set(getEffectiveMaxFps());
            } else {
                int bg = Math.max(1, Math.round(backgroundFps.getValue()));
                mc.options.framerateLimit().set(bg);
            }
        } catch (Throwable ignored) {}
    }

    private void handleParticleLimit() {
        renderedItemsThisFrame.set(0);

        if (!limitParticles.getValue()) return;
        int limit = Math.round(particleLimit.getValue());

        if (mc.particleEngine == null) return;

        try {
            if (particlesMapField == null) {
                for (Field f : mc.particleEngine.getClass().getDeclaredFields()) {
                    if (Map.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        particlesMapField = f;
                        break;
                    }
                }
            }
            if (particlesMapField == null) return;

            Object mapObj = particlesMapField.get(mc.particleEngine);
            if (!(mapObj instanceof Map<?, ?> map)) return;

            int total = 0;
            for (Object value : map.values()) {
                if (value instanceof Collection<?> collection) total += collection.size();
            }

            int toRemove = total - limit;
            if (toRemove <= 0) return;

            for (Object value : map.values()) {
                if (toRemove <= 0) break;

                if (value instanceof Queue<?> queue) {
                    while (toRemove > 0 && !queue.isEmpty()) {
                        queue.poll();
                        toRemove--;
                    }
                } else if (value instanceof Collection<?> collection) {
                    Iterator<?> it = collection.iterator();
                    while (toRemove > 0 && it.hasNext()) {
                        it.next();
                        it.remove();
                        toRemove--;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    public boolean tryConsumeItemBudget() {
        if (!limitParticles.getValue()) return true;
        int limit = Math.round(particleLimit.getValue());
        return renderedItemsThisFrame.getAndIncrement() < limit;
    }

    private void clearRenderCaches() {
        try {
            if (mc.particleEngine != null && mc.level != null) {

                mc.particleEngine.setLevel(mc.level);
            }
        } catch (Throwable ignored) {}
    }

    private void forceMemoryCleanup(boolean force) {
        try {
            Runtime rt = Runtime.getRuntime();
            long free = rt.freeMemory();
            long total = rt.totalMemory();
            double freeRatio = (double) free / (double) total;
            if (force || freeRatio < 0.20) {
                System.gc();
            }
        } catch (Throwable ignored) {}
    }
}
