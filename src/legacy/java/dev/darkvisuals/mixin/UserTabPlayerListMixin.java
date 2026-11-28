package dev.darkvisuals.mixin;

import dev.darkvisuals.client.util.UserTabBadge;
import dev.darkvisuals.modules.impl.utility.UserTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

 @Mixin(PlayerTabOverlay.class)
public class UserTabPlayerListMixin {

    @Inject(method = "getPlayerInfos", at = @At("RETURN"), cancellable = true)
    private void darkvisuals$showSelfInTab(CallbackInfoReturnable<List<PlayerInfo>> cir) {
        try {
            UserTab userTab = UserTab.getInstance();
            if (userTab == null || !userTab.isToggled() || !userTab.getShowSelfInList().getValue()) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) return;

            UUID selfUuid = mc.player.getUUID();
            List<PlayerInfo> entries = cir.getReturnValue();
            if (entries == null) return;

            for (PlayerInfo entry : entries) {
                if (entry.getProfile().id().equals(selfUuid)) return;
            }

            PlayerInfo selfEntry = mc.player.connection.getPlayerInfo(selfUuid);
            if (selfEntry == null) return;

            List<PlayerInfo> mutable = new ArrayList<>(entries);
            mutable.add(selfEntry);
            cir.setReturnValue(mutable);
        } catch (Throwable ignored) {}
    }

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void darkvisuals$modifyTabName(PlayerInfo entry, CallbackInfoReturnable<Component> cir) {
        try {
            UserTab userTab = UserTab.getInstance();
            if (userTab == null || !userTab.isToggled() || entry == null) return;

            Component result = cir.getReturnValue();
            if (result == null) return;

            Minecraft mc = Minecraft.getInstance();
            boolean isSelf = mc.player != null && entry.getProfile().id().equals(mc.player.getUUID());

            if (isSelf && userTab.getCleanOwnName().getValue()) {
                result = userTab.stripServerGlyphs(result);
            }

            if (userTab.getShowInTab().getValue()
                    && entry.getProfile().name() != null
                    && userTab.isDarkVisualsUser(entry.getProfile().id())) {
                result = UserTabBadge.apply(result);
            }

            cir.setReturnValue(result);
        } catch (Throwable ignored) {}
    }
}
