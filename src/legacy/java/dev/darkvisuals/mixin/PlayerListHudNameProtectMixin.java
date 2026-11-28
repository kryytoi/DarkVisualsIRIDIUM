package dev.darkvisuals.mixin;

import dev.darkvisuals.modules.impl.utility.NameProtect;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public class PlayerListHudNameProtectMixin {

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void modifyPlayerName(PlayerInfo entry, CallbackInfoReturnable<Component> cir) {
        NameProtect nameProtect = NameProtect.getInstance();
        if (nameProtect != null && nameProtect.isToggled() && entry != null) {
            Component original = cir.getReturnValue();
            if (original != null) {
                String originalText = original.getString();
                String modifiedText = nameProtect.replaceNames(originalText);
                if (!originalText.equals(modifiedText)) {
                    cir.setReturnValue(Component.nullToEmpty(modifiedText));
                }
            }
        }
    }
}
