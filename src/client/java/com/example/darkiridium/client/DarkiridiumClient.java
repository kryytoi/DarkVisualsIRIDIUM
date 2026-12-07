package com.example.darkiridium.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import com.example.darkiridium.client.account.AccountManager;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.MarkerRenderer;
import com.example.darkiridium.client.ui.QuickResume;

public class DarkiridiumClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		dev.darkvisuals.compat.LegacyRegistry.register();
		dev.darkvisuals.compat.LegacyWorldHooks.register();
		var friendsDir = dev.darkvisuals.darkvisuals.getInstance().getGlobalsDir();
		dev.darkvisuals.client.managers.FriendsManager.init(friendsDir);
		dev.darkvisuals.client.managers.FriendsManager.importFromLauncher(
				net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().toFile());
		com.example.darkiridium.client.hud.HudRenderer.register();
		com.example.darkiridium.client.ui.IridiumBrowserScreen.registerPip();
		com.example.darkiridium.client.visual.NewYear.register();
		com.example.darkiridium.client.visual.MerryChristmas.register();
		com.example.darkiridium.client.visual.SkeletonEsp.register();
		com.example.darkiridium.client.visual.FriendsFeature.register();
		com.example.darkiridium.client.visual.CustomVisuals.restore();
		ClickGuiKeybind.register();
		MarkerRenderer.register();
		com.example.darkiridium.client.cosmetic.GlassesLayer.register();
		com.example.darkiridium.client.cosmetic.Wardrobe.register();
		com.example.darkiridium.client.cosmetic.BlockCosmetics.register();
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			AccountManager.get().initialize();
			ClickGuiManager.get().initialize();
			com.example.darkiridium.client.performance.SodiumInstaller.start();
		});
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> QuickResume.rememberCurrent(client));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			com.example.darkiridium.client.visual.NewYear.close();
			com.example.darkiridium.client.ai.OpenCodeClient.close();
			com.example.darkiridium.client.browser.Chromium.get().close();
			dev.darkvisuals.compat.LegacyWorldHooks.close();
			com.example.darkiridium.client.media.NowPlayingBridge.shutdown();
			com.example.darkiridium.client.media.MediaArtwork.close();
		});
	}
}
