package dev.darkvisuals.client.events.impl;

import dev.darkvisuals.client.events.Event;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.world.inventory.ClickType;

@Getter
public class EventClickSlot extends Event {
	private final ClickType slotActionType;
	private final int slot;
	private final int button;
	private final int id;
	@Setter private boolean cancel;

	public EventClickSlot(ClickType slotActionType, int slot, int button, int id) {
		this.slotActionType = slotActionType;
		this.slot = slot;
		this.button = button;
		this.id = id;
	}
}
