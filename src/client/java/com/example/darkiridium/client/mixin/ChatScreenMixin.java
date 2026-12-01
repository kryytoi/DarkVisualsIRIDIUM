package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.hud.HudRenderer;
import com.example.darkiridium.client.hud.HudEditorScreen;
import com.example.darkiridium.client.ui.IridiumButton;
import com.example.darkiridium.client.ui.IridiumUi;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
    @Shadow protected EditBox input;
    @Shadow protected String initial;

    protected ChatScreenMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void darkiridium$dragMode(CallbackInfo callback) {
        if (minecraft.player == null) return;
        addRenderableWidget(new IridiumButton(width - 100, 8, 92, 18,
                IridiumUi.tr("darkiridium.hud.drag_mode"), "settings", IridiumButton.Tone.SURFACE, () -> {
            initial = input.getValue();
            minecraft.setScreen(new HudEditorScreen(this));
        }));
    }

    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void darkiridium$musicControls(MouseButtonEvent event,boolean doubleClick,CallbackInfoReturnable<Boolean> callback) {
        if(HudRenderer.mediaClick(event.x(),event.y(),event.button())
                || com.example.darkiridium.client.ui.IridiumBrowserScreen.pipClick(event.x(),event.y(),event.button())) {
            callback.setReturnValue(true);
        }
    }
}
