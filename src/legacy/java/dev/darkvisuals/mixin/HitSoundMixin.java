package dev.darkvisuals.mixin;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.utility.HitSound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

@Mixin(Player.class)
public abstract class HitSoundMixin {

 	@Unique
	private static final Map<String, SoundEvent> darkvisuals$soundCache = new ConcurrentHashMap<>();

	@Inject(method = "attack", at = @At("HEAD"))
	private void onAttack(Entity target, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();

		if (mc.player == null || (Object) this != mc.player) return;

		HitSound module = darkvisuals.getInstance().getModuleManager().getModule(HitSound.class);
		if (module == null || !module.isToggled() || !(target instanceof LivingEntity)) return;

		float volume = module.getVolume().getValue();
		String soundId = module.getSelectedSound();

		SoundEvent sound = darkvisuals$soundCache.computeIfAbsent(
				soundId, id -> SoundEvent.createVariableRangeEvent(Identifier.parse(id)));

		try {

			mc.getSoundManager().play(
					SimpleSoundInstance.forUI(sound, 1.0f, volume));
		} catch (java.util.ConcurrentModificationException ignored) {

		}
	}
}
