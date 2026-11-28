package dev.darkvisuals.client.util.other;

import net.minecraft.world.entity.LivingEntity;

public class FriendRenderContext {
    public static final ThreadLocal<LivingEntity> CURRENT = new ThreadLocal<>();
}
