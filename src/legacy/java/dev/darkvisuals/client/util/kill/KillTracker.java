package dev.darkvisuals.client.util.kill;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.events.impl.EventPacket;
import dev.darkvisuals.modules.api.Module;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Общий трекер убийств: любые модули (AutoEzz, AutoFix и т.д.) регистрируют
 * клик по сущности, а трекер по статус-пакету 3 (смерть) или
 * health <= 0 в тике вызывает слушателей с жертвой и позой гибели.
 */
public final class KillTracker {

    private static final long ATTRIBUTION_WINDOW_MS = 4_000L;
    private static final long REMOVAL_WINDOW_MS = 1_200L;

    public interface Listener {
        void onKill(Entity victim, Vec3 deathPos);
    }

    private static final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private static final Map<Integer, Long> recent = new ConcurrentHashMap<>();
    private static final Map<Integer, Vec3> lastPositions = new ConcurrentHashMap<>();

    private KillTracker() {}

    public static void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public static void removeListener(Listener l) {
        listeners.remove(l);
    }

    /** Вызывается из обработчика EventAttackEntity модуля. */
    public static void onAttack(Module module, EventAttackEntity event) {
        if (module.fullNullCheck()) return;
        if (event.getPlayer() != module.mc.player) return;
        Entity target = event.getTarget();
        if (!(target instanceof LivingEntity) || target == module.mc.player) return;
        recent.put(target.getId(), System.currentTimeMillis());
        lastPositions.put(target.getId(), target.position());
    }

    /** Вызывается из обработчика EventPacket.Receive модуля. */
    public static boolean onPacket(Module module, EventPacket.Receive event) {
        if (module.fullNullCheck()) return false;
        return event.getPacket() instanceof ClientboundEntityEventPacket packet && packet.getEventId() == 3;
    }

    /** Обработка статус-пакета смерти (переносим на клиентский поток). */
    public static void handleDeathPacket(ClientboundEntityEventPacket packet) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> {
            Entity entity = packet.getEntity(mc.level);
            if (entity == null) return;
            Long hitTime = recent.get(entity.getId());
            if (hitTime == null) return;
            if (System.currentTimeMillis() - hitTime > ATTRIBUTION_WINDOW_MS) {
                forget(entity.getId());
                return;
            }
            fire(entity, entity.position());
            forget(entity.getId());
        });
    }

    /** Вызывается из EventTick модуля. */
    public static void tick(Module module) {
        if (module.fullNullCheck()) return;
        long now = System.currentTimeMillis();

        for (Map.Entry<Integer, Long> e : recent.entrySet()) {
            int id = e.getKey();
            long hitTime = e.getValue();
            if (now - hitTime > ATTRIBUTION_WINDOW_MS) {
                forget(id);
                continue;
            }
            Entity entity = module.mc.level == null ? null : module.mc.level.getEntity(id);
            if (entity instanceof LivingEntity living) {
                lastPositions.put(id, living.position());
                if (living.isDeadOrDying() || living.getHealth() <= 0.0f) {
                    fire(living, living.position());
                    forget(id);
                }
            } else if (entity == null) {
                if (now - hitTime <= REMOVAL_WINDOW_MS) {
                    Vec3 lastPos = lastPositions.get(id);
                    if (lastPos != null) fire(null, lastPos);
                    forget(id);
                } else {
                    forget(id);
                }
            }
        }
    }

    private static void fire(Entity victim, Vec3 deathPos) {
        for (Listener l : listeners) {
            try {
                l.onKill(victim, deathPos);
            } catch (Throwable ignored) {}
        }
    }

    private static void forget(int id) {
        recent.remove(id);
        lastPositions.remove(id);
    }
}
