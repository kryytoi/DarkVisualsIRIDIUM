package dev.darkvisuals.client.events.impl;

import dev.darkvisuals.client.events.Event;
import lombok.Getter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.Slot;

@Getter
public class EventHandledScreen extends Event {
	private final GuiGraphics drawContext;
	private final Slot slotHover;
	private final int backgroundWidth;
	private final int backgroundHeight;
	private final int guiX;
	private final int guiY;

	public EventHandledScreen(GuiGraphics drawContext, Slot slotHover, int backgroundWidth, int backgroundHeight, int guiX, int guiY) {
		this.drawContext = drawContext;
		this.slotHover = slotHover;
		this.backgroundWidth = backgroundWidth;
		this.backgroundHeight = backgroundHeight;
		this.guiX = guiX;
		this.guiY = guiY;
	}
}
