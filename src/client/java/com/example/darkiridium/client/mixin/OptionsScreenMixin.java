package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.ui.CrystalSettingsScreen;
import com.example.darkiridium.client.ui.IridiumButton;
import com.example.darkiridium.client.ui.IridiumUi;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin extends Screen {
    @Unique private IridiumButton darkiridium$palette;

    protected OptionsScreenMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void darkiridium$addPalette(CallbackInfo info) {
        darkiridium$palette = addRenderableWidget(new IridiumButton(width - 124, 8, 112, 24,
                IridiumUi.tr("darkiridium.crystal.palette.open"), "settings", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new CrystalSettingsScreen((Screen) (Object) this))));
        darkiridium$palette.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.crystal.palette.tooltip")));
    }

    @Inject(method = "repositionElements", at = @At("RETURN"))
    private void darkiridium$positionPalette(CallbackInfo info) {
        if (darkiridium$palette != null) darkiridium$palette.setX(width - 124);
    }
}
