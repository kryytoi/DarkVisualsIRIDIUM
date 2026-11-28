package dev.darkvisuals.client.events.impl;

import dev.darkvisuals.client.events.Event;
import lombok.Getter;
import net.minecraft.world.phys.Vec3;

 @Getter
public class EventExplosion extends Event {
    private final Vec3 center;

    public EventExplosion(Vec3 center) {
        this.center = center;
    }
}
