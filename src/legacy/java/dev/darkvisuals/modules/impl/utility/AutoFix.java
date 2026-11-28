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

/**
 * AutoFix — отправляет команду (по умолчанию /repair all) при убийстве
 * выбранных в настройках существ.
 */
public class AutoFix extends Module {

    private final ListSetting targets = new ListSetting("Сущности", true,
            new BooleanSetting("Игроки", false),
            new BooleanSetting("Враждебные", false),
            new BooleanSetting("Мирные", false),
            new BooleanSetting("Все мобы", true));

    private final StringSetting command = new StringSetting("Команда", "/repair all", false);
    private final NumberSetting cooldownSec = new NumberSetting("Кулдаун (сек)", 2.0f, 0.0f, 30.0f, 0.5f);
    private final NumberSetting delayMs = new NumberSetting("Задержка (мс)", 300.0f, 0.0f, 5000.0f, 50.0f);

    private long lastSentMs = 0L;
    private long armedAtMs = 0L;

    public AutoFix() {
        super("AutoFix", Category.Utility, "Автоматом отправляет команду (например /repair all) после убийства");
        KillTracker.addListener(this::onKill);
    }

    @Override
    public void onDisable() {
        armedAtMs = 0L;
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

        if (armedAtMs > 0L && System.currentTimeMillis() >= armedAtMs) {
            armedAtMs = 0L;
            fire();
        }
    }

    private void onKill(Entity victim, Vec3 deathPos) {
        if (!isToggled() || armedAtMs > 0L) return;
        if (victim != null && !matches(victim)) return;
        long now = System.currentTimeMillis();
        long cooldown = (long) (Math.max(0f, cooldownSec.getValue()) * 1000f);
        if (now - lastSentMs < cooldown) return;
        lastSentMs = now;
        armedAtMs = now + Math.max(0L, (long) Math.max(0f, delayMs.getValue()));
    }

    private void fire() {
        String text = command.getValue();
        if (text == null || text.isBlank()) return;
        text = text.trim();
        if (text.startsWith("/")) {
            String cmd = text.substring(1);
            if (cmd.isBlank()) return;
            mc.player.connection.sendCommand(cmd);
        } else {
            mc.player.connection.sendChat(text);
        }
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
}
