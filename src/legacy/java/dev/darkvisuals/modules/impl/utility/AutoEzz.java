package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.events.impl.EventPacket;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.util.kill.KillTracker;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ListSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import dev.darkvisuals.modules.settings.impl.StringSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

/**
 * AutoEzz — пишет заданный текст в чат при убийстве выбранных существ.
 */
public class AutoEzz extends Module {

    private final ListSetting targets = new ListSetting("Сущности", true,
            new BooleanSetting("Игроки", true),
            new BooleanSetting("Враждебные", false),
            new BooleanSetting("Мирные", false),
            new BooleanSetting("Все мобы", false));

    private final StringSetting message = new StringSetting("Сообщение", "EZ", false);
    private final NumberSetting delayMs = new NumberSetting("Задержка (мс)", 100.0f, 0.0f, 2000.0f, 25.0f);

    private final List<Pending> pending = new CopyOnWriteArrayList<>();

    private record Pending(String text, long sendAt) {}

    public AutoEzz() {
        super("AutoEzz", Category.Utility, "Автоматом пишет сообщение при убийстве выбранных существ");
        KillTracker.addListener(this::onKill);
    }

    @Override
    public void onDisable() {
        pending.clear();
        super.onDisable();
    }

    @EventHandler
    public void onAttack(EventAttackEntity e) {
        if (!isToggled()) return;
        KillTracker.onAttack(this, e);
    }

    @EventHandler
    public void onPacket(EventPacket.Receive e) {
        if (!isToggled()) return;
        if (KillTracker.onPacket(this, e)) {
            KillTracker.handleDeathPacket((ClientboundEntityEventPacket) e.getPacket());
        }
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (fullNullCheck()) return;
        KillTracker.tick(this);

        if (!pending.isEmpty()) {
            long now = System.currentTimeMillis();
            for (Pending p : pending) {
                if (now >= p.sendAt()) {
                    pending.remove(p);
                    send(p.text());
                }
            }
        }
    }

    private void onKill(Entity victim, Vec3 deathPos) {
        if (!isToggled()) return;
        if (victim != null && !matches(victim)) return;
        String text = message.getValue();
        if (text == null || text.isBlank()) return;
        long delay = (long) Math.max(0f, delayMs.getValue());
        pending.add(new Pending(trimmed(text), System.currentTimeMillis() + delay));
    }

    private boolean matches(Entity victim) {
        if (victim == null) return false;
        if (victim instanceof Player) return isOn("Игроки");
        if (!(victim instanceof LivingEntity)) return false;
        if (isOn("Все мобы")) return true;
        boolean hostile = victim instanceof Monster || victim instanceof Slime;
        if (isOn("Враждебные") && hostile) return true;
        if (isOn("Мирные") && !hostile) return true;
        return false;
    }

    private boolean isOn(String name) {
        BooleanSetting s = targets.getName(name);
        return s != null && s.getValue();
    }

    private static String trimmed(String s) {
        return s.length() > 90 ? s.substring(0, 90) : s;
    }

    private void send(String text) {
        if (mc.player == null || mc.player.connection == null) return;
        mc.player.connection.sendChat(text);
    }
}
