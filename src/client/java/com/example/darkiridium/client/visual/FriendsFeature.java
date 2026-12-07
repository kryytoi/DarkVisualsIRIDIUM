package com.example.darkiridium.client.visual;

import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import dev.darkvisuals.client.events.impl.EventAttackEntity;
import dev.darkvisuals.client.managers.FriendsManager;
import dev.darkvisuals.darkvisuals;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Friend-only behaviour shared by the skeleton renderer and the attack hooks. */
public final class FriendsFeature extends BaseFeature {
    private static final FriendsFeature INSTANCE = new FriendsFeature();

    private final FeatureSetting skeleton = setting(FeatureSetting.bool(
            "skeleton", "darkiridium.friends.skeleton", true));
    private final FeatureSetting noHit = setting(FeatureSetting.bool(
            "no_hit", "darkiridium.friends.no_hit", true));

    private FriendsFeature() {
        super("friends", Category.VISUALS, true);
    }

    public static void register() {
        com.example.darkiridium.client.clickgui.ClickGuiManager.get().register(INSTANCE);
        try {
            darkvisuals.getInstance().getEventHandler().registerLambdaFactory("com.example.darkiridium",
                    (lookup, klass) -> (java.lang.invoke.MethodHandles.Lookup)
                            lookup.invoke(null, klass, java.lang.invoke.MethodHandles.lookup()));
        } catch (Exception ignored) {}
        darkvisuals.getInstance().getEventHandler().subscribe(INSTANCE);
    }

    public static boolean skeletonOnFriends() { return INSTANCE.isEnabled() && INSTANCE.skeleton.bool(); }
    public static boolean protectFriends() { return INSTANCE.isEnabled() && INSTANCE.noHit.bool(); }

    public static boolean isFriend(Entity entity) {
        if (!(entity instanceof Player player)) return false;
        String name = player.getGameProfile().name();
        return FriendsManager.checkFriend(name)
                || (player.getName() != null && FriendsManager.checkFriend(player.getName().getString()));
    }

    @EventHandler
    public void onAttack(EventAttackEntity event) {
        if (event.isCancelled() || !event.isEffectsAllowed()) return;
        if (!protectFriends() || !isFriend(event.getTarget())) return;
        event.cancel();
        event.setEffectsAllowed(false);
    }
}
