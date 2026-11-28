package dev.darkvisuals.mixin;

import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.managers.HitDetectionManager;
import dev.darkvisuals.darkvisuals;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class AttackEventMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void onAttack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;

        if(self!=net.minecraft.client.Minecraft.getInstance().player) return;

        EventAttackEntity event = new EventAttackEntity(self, target);
        event.setEffectsAllowed(HitDetectionManager.getInstance().canProcessHit(self,target));
        darkvisuals.post(event);
        if (event.isCancelled()) {
            ci.cancel();
            return;
        }

        boolean duplicateByTime = !dev.darkvisuals.client.managers.HitDetectionManager.getInstance().canProcessHit(self, target);
        if (duplicateByTime) {
            event.setEffectsAllowed(false);
        }

        HitDetectionManager.getInstance().registerHit(self, target);
    }
}
