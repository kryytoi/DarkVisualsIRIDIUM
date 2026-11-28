package dev.darkvisuals.client.events.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.Event;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.joml.Matrix4f;

public class EventRender3D extends Event {

    @AllArgsConstructor
    @Getter
    public static class Game extends Event {
        private final DeltaTracker tickCounter;
        private final PoseStack matrixStack;

        public float getTickDelta() {
            return tickCounter.getGameTimeDeltaPartialTick(true);
        }

        public DeltaTracker getTickCounter() {
            return tickCounter;
        }

        public PoseStack getMatrices() {
            return matrixStack;
        }
    }

    @AllArgsConstructor
    @Getter
    public static class World extends Event {
        private final Camera camera;
        private final Matrix4f positionMatrix;
        private final DeltaTracker tickCounter;

        public float getTickDelta() {
            return tickCounter.getGameTimeDeltaPartialTick(true);
        }

        public DeltaTracker getTickCounter() {
            return tickCounter;
        }
    }
}
