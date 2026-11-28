package com.example.darkiridium.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import com.example.darkiridium.client.account.AccountManager;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.MarkerRenderer;

public class DarkiridiumClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		dev.darkvisuals.compat.LegacyRegistry.register();
		dev.darkvisuals.compat.LegacyWorldHooks.register();
		com.example.darkiridium.client.hud.HudRenderer.register();
		com.example.darkiridium.client.visual.NewYear.register();
		com.example.darkiridium.client.visual.CustomVisuals.restore();
		ClickGuiKeybind.register();
		MarkerRenderer.register();
		com.example.darkiridium.client.cosmetic.GlassesLayer.register();
		com.example.darkiridium.client.cosmetic.Wardrobe.register();
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			AccountManager.get().initialize();
			ClickGuiManager.get().initialize();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			com.example.darkiridium.client.ai.OpenCodeClient.close();
			com.example.darkiridium.client.browser.Chromium.get().close();
			dev.darkvisuals.compat.LegacyWorldHooks.close();
			com.example.darkiridium.client.media.NowPlayingBridge.shutdown();
			com.example.darkiridium.client.media.MediaArtwork.close();
		});
	}
}
