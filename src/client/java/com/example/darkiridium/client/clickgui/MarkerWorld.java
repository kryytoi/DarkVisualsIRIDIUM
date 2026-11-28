package com.example.darkiridium.client.clickgui;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import java.util.Locale;

public final class MarkerWorld {
    private MarkerWorld() {}
    public static String current(Minecraft client) {
        if (client.level == null) return null;
        var server = client.getSingleplayerServer();
        if (server != null) return "local:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        var remote = client.getCurrentServer();
        return remote == null ? null : "server:" + remote.ip.strip().toLowerCase(Locale.ROOT);
    }
    public static String dimension(Minecraft client) { return client.level.dimension().identifier().toString(); }
}
