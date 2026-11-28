package com.example.darkiridium.client.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Mutable @Accessor("user") void darkiridium$setUser(User user);
    @Mutable @Accessor("userApiService") void darkiridium$setUserApiService(UserApiService service);
    @Accessor("userApiService") UserApiService darkiridium$getUserApiService();
    @Mutable @Accessor("profileFuture") void darkiridium$setProfileFuture(CompletableFuture<ProfileResult> future);
    @Accessor("profileFuture") CompletableFuture<ProfileResult> darkiridium$getProfileFuture();
    @Mutable @Accessor("userPropertiesFuture") void darkiridium$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> future);
    @Accessor("userPropertiesFuture") CompletableFuture<UserApiService.UserProperties> darkiridium$getUserPropertiesFuture();
    @Mutable @Accessor("playerSocialManager") void darkiridium$setPlayerSocialManager(PlayerSocialManager manager);
    @Mutable @Accessor("profileKeyPairManager") void darkiridium$setProfileKeyPairManager(ProfileKeyPairManager manager);
    @Mutable @Accessor("telemetryManager") void darkiridium$setTelemetryManager(ClientTelemetryManager manager);
    @Accessor("reportingContext") void darkiridium$setReportingContext(ReportingContext context);
}
