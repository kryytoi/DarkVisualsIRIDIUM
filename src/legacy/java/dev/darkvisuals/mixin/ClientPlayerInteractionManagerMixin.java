package dev.darkvisuals.mixin;

import dev.darkvisuals.client.events.impl.EventClickSlot;
import dev.darkvisuals.modules.impl.utility.FriendHelper;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class ClientPlayerInteractionManagerMixin {

	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void darkvisuals$preventFriendAttack(Player player, Entity target, CallbackInfo ci) {
		if (!(target instanceof Player pe)) return;
		String namePrimary = pe.getGameProfile().name();
		String nameAlt = pe.getName() != null ? pe.getName().getString() : namePrimary;
		boolean friend = dev.darkvisuals.client.managers.FriendsManager.checkFriend(namePrimary)
				|| dev.darkvisuals.client.managers.FriendsManager.checkFriend(nameAlt);
		if (!friend) return;

		if (com.example.darkiridium.client.visual.FriendsFeature.protectFriends()) {
			ci.cancel();
			return;
		}
		FriendHelper fh = darkvisuals.getInstance().getModuleManager().getModule(FriendHelper.class);
		if (fh == null || !fh.isToggled()) return;
		BooleanSetting noFriendDamage = fh.getNoFriendDamage();
		if (noFriendDamage != null && noFriendDamage.getValue()) ci.cancel();
	}

	@Inject(method = "handleInventoryMouseClick", at = @At("HEAD"), cancellable = true)
	private void darkvisuals$clickSlotHook(int syncId, int slotId, int button, ClickType actionType, Player player, CallbackInfo ci) {
		EventClickSlot event = new EventClickSlot(actionType, slotId, button, syncId);
		darkvisuals.post(event);
		if (event.isCancelled()) ci.cancel();
	}
}
