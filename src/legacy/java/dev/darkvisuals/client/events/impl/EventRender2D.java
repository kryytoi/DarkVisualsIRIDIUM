package dev.darkvisuals.client.events.impl;

import dev.darkvisuals.client.events.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

@AllArgsConstructor @Getter
public class EventRender2D extends Event {
    private GuiGraphics context;
    private DeltaTracker tickCounter;

    public float getTickDelta() {
        return tickCounter.getGameTimeDeltaPartialTick(true);
    }
}
