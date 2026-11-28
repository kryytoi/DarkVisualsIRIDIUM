package dev.darkvisuals.mixin;

import dev.darkvisuals.client.events.impl.EventHandledScreen;
import dev.darkvisuals.darkvisuals;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class HandledScreenMixin {
	@Shadow protected int imageWidth;
	@Shadow protected int imageHeight;
	@Shadow protected int leftPos;
	@Shadow protected int topPos;
	@Shadow @Nullable protected Slot hoveredSlot;

	@Inject(method = "render", at = @At("RETURN"))
	private void darkvisuals$afterRender(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		darkvisuals.post(new EventHandledScreen(context, hoveredSlot, imageWidth, imageHeight, leftPos, topPos));
	}
}
