package com.example.darkiridium.client.clickgui;

import java.util.UUID;

public record WorldMarker(String id, String name, String world, String dimension,
                          int x, int y, int z, int color, boolean visible) {
    public WorldMarker {
        if (id == null || !id.matches("[a-z0-9-]{1,64}") || name == null || name.isBlank() || name.length() > 32
                || world == null || world.isBlank() || world.length() > 1024
                || dimension == null || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || Math.abs((long) x) > 30_000_000 || Math.abs((long) z) > 30_000_000
                || y < -4096 || y > 4096) throw new IllegalArgumentException("Invalid world marker");
        color |= 0xFF000000;
    }

    public static WorldMarker create(String name, String world, String dimension, int x, int y, int z, int color) {
        return new WorldMarker(UUID.randomUUID().toString(), name.strip(), world, dimension, x, y, z, color, true);
    }

    public WorldMarker toggle() { return new WorldMarker(id, name, world, dimension, x, y, z, color, !visible); }
    public boolean belongsTo(String worldId, String dimensionId) { return world.equals(worldId) && dimension.equals(dimensionId); }
}
