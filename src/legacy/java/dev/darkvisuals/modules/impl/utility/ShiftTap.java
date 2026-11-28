package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

 public class ShiftTap extends Module {

	private final NumberSetting holdTicks = new NumberSetting("setting.holdTicks", 3, 1, 8, 1);
	private int sneakTicksLeft = 0;
	private boolean forcedSneak = false;

	public ShiftTap() {
		super("ShiftTap", Category.Utility, net.minecraft.client.resources.language.I18n.get("module.shifttap.description"));
        getSettings().add(holdTicks);
	}

	@EventHandler
	public void onAttack(EventAttackEntity e) {
		if (!isToggled()) return;
		if (!(e.getTarget() instanceof LivingEntity)) return;
		Player self = e.getPlayer();
		Minecraft client = Minecraft.getInstance();
		if (self == null || client.player != self) return;

		if (canCrit(self)) {
			this.sneakTicksLeft = holdTicks.getValue().intValue();
		}
	}

	@EventHandler
	public void onTick(EventTick e) {
		if (!isToggled()) return;
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;

		if (sneakTicksLeft > 0) {
			client.options.keyShift.setDown(true);
			forcedSneak = true;
			sneakTicksLeft--;
		} else if (forcedSneak) {
			client.options.keyShift.setDown(false);
			forcedSneak = false;
		}
	}

	private boolean canCrit(Player player) {
		if (player.onGround()) return false;
		if (player.isUnderWater() || player.isInWater()) return false;
		if (player.onClimbable()) return false;
		if (player.isPassenger()) return false;
		if (player.isSprinting()) return false;
		return true;
	}
}
