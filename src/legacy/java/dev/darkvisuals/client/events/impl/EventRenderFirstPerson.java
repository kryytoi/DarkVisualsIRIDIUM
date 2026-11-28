package dev.darkvisuals.client.events.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.Event;
import net.minecraft.world.entity.HumanoidArm;

public class EventRenderFirstPerson extends Event {
    private final PoseStack matrices;
    private final float swingProgress;
    private final float equipProgress;
    private final HumanoidArm arm;
    private boolean cancelled;

    public EventRenderFirstPerson(PoseStack matrices, float swingProgress, float equipProgress, HumanoidArm arm) {
        this.matrices = matrices;
        this.swingProgress = swingProgress;
        this.equipProgress = equipProgress;
        this.arm = arm;
        this.cancelled = false;
    }

    public PoseStack getMatrices() {
        return matrices;
    }

    public float getSwingProgress() {
        return swingProgress;
    }

    public float getEquipProgress() {
        return equipProgress;
    }

    public HumanoidArm getArm() {
        return arm;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
