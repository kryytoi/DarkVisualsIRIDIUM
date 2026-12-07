package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.render.SceneMesh;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.example.darkiridium.client.render.SceneMesh.point;

/**
 * Workbench and furnace meshes exported from the Blender cosmetic set: six 16x16 pixel
 * faces plus the voxel decoration that sits on top of each block.
 */
final class BlockCosmeticModels {
    private static final String RESOURCE = "/assets/darkiridium/block_cosmetics.json";
    /** Pixels per block edge; the exported faces are 16x16. */
    private static final int PIXELS = 16;
    private static final double PX = 1.0 / PIXELS;
    /** The shell sits just outside the vanilla cube so it always wins the depth test. */
    private static final double SHELL = .0025;

    private static final Map<String, SceneMesh.Builder> CACHE = new HashMap<>();
    private static JsonObject catalog;
    private static boolean unreadable;

    private BlockCosmeticModels() {}

    static SceneMesh.Builder mesh(String variant, boolean furnace) {
        String key = variant + (furnace ? ":furnace" : ":workbench");
        SceneMesh.Builder cached = CACHE.get(key);
        if (cached != null) return cached;
        SceneMesh.Builder built = build(variant, furnace);
        CACHE.put(key, built);
        return built;
    }

    private static SceneMesh.Builder build(String variant, boolean furnace) {
        var builder = new SceneMesh.Builder();
        JsonObject part = part(variant, furnace ? "furnace" : "workbench");
        if (part == null) return builder;
        JsonObject faces = part.getAsJsonObject("faces");
        if (faces != null) {
            int[][] top = decode(faces, "top"), bottom = decode(faces, "bottom");
            int[][] front = decode(faces, "front"), back = decode(faces, "back");
            int[][] left = decode(faces, "left"), right = decode(faces, "right");
            if (top != null) face(builder, top, 'Y', 1, -1);
            if (bottom != null) face(builder, bottom, 'Y', 0, 1);
            if (front != null) face(builder, front, 'Z', 0, -1);
            if (back != null) face(builder, back, 'Z', 1, 1);
            if (left != null) face(builder, left, 'X', 0, 1);
            if (right != null) face(builder, right, 'X', 1, -1);
        }
        decor(builder, part);
        return builder;
    }

    private static void face(SceneMesh.Builder builder, int[][] pixels, char axis, int side, int sign) {
        double plane = side == 1 ? 1 + SHELL : -SHELL;
        double low = -SHELL, high = 1 + SHELL;
        for (int row = 0; row < PIXELS; row++) {
            double rowLow = high - (row + 1) * PX, rowHigh = high - row * PX;
            for (int col = 0; col < PIXELS; col++) {
                int color = pixels[row][col];
                double colLow = low + col * PX, colHigh = low + (col + 1) * PX;
                Vec3 a, b, c, d;
                switch (axis) {
                    case 'Y' -> {
                        // Top and bottom textures read row 0 from the south edge.
                        a = point(colLow, plane, rowLow);
                        b = point(colHigh, plane, rowLow);
                        c = point(colHigh, plane, rowHigh);
                        d = point(colLow, plane, rowHigh);
                    }
                    case 'Z' -> {
                        a = point(colLow, rowLow, plane);
                        b = point(colHigh, rowLow, plane);
                        c = point(colHigh, rowHigh, plane);
                        d = point(colLow, rowHigh, plane);
                    }
                    default -> {
                        a = point(plane, rowLow, colLow);
                        b = point(plane, rowLow, colHigh);
                        c = point(plane, rowHigh, colHigh);
                        d = point(plane, rowHigh, colLow);
                    }
                }
                // Culling is disabled while these meshes draw, so the winding only sets the light.
                if (sign > 0) {
                    builder.triangle(a, b, c, color);
                    builder.triangle(a, c, d, color);
                } else {
                    builder.triangle(a, c, b, color);
                    builder.triangle(a, d, c, color);
                }
            }
        }
    }

    private static void decor(SceneMesh.Builder builder, JsonObject part) {
        JsonElement element = part.get("decor");
        if (element == null || !element.isJsonArray()) return;
        for (JsonElement entry : element.getAsJsonArray()) {
            JsonArray tri = entry.getAsJsonArray();
            // [[x,y,z], [x,y,z], [x,y,z], r, g, b]
            if (tri.size() < 4) continue;
            int rgb = 0xFF000000 | channel(tri, 3) << 16 | channel(tri, 4) << 8 | channel(tri, 5);
            builder.triangle(
                    triPoint(tri.get(0).getAsJsonArray()),
                    triPoint(tri.get(1).getAsJsonArray()),
                    triPoint(tri.get(2).getAsJsonArray()),
                    rgb);
        }
    }

    private static Vec3 triPoint(JsonArray xyz) {
        return point(xyz.get(0).getAsDouble(), xyz.get(1).getAsDouble(), xyz.get(2).getAsDouble());
    }

    private static int channel(JsonArray tri, int index) {
        return Math.clamp(Math.round(tri.get(index).getAsFloat()), 0, 255);
    }

    /** 256 ARGB pixels for one face, or null when the export omitted it. */
    private static int[][] decode(JsonObject faces, String key) {
        JsonElement element = faces.get(key);
        if (element == null || !element.isJsonObject()) return null;
        JsonObject face = element.getAsJsonObject();
        String palette = face.get("palette").getAsString();
        String indices = face.get("indices").getAsString();
        if (indices.length() < PIXELS * PIXELS) return null;
        int[] colors = new int[palette.length() / 6];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = 0xFF000000
                    | Integer.parseInt(palette.substring(i * 6, i * 6 + 2), 16) << 16
                    | Integer.parseInt(palette.substring(i * 6 + 2, i * 6 + 4), 16) << 8
                    | Integer.parseInt(palette.substring(i * 6 + 4, i * 6 + 6), 16);
        }
        int[][] pixels = new int[PIXELS][PIXELS];
        for (int i = 0; i < PIXELS * PIXELS; i++) {
            int slot = Character.digit(indices.charAt(i), 16);
            pixels[i / PIXELS][i % PIXELS] = slot >= 0 && slot < colors.length ? colors[slot] : 0xFF000000;
        }
        return pixels;
    }

    private static JsonObject part(String variant, String part) {
        JsonObject root = catalog();
        if (root == null) return null;
        for (JsonElement element : root.getAsJsonArray("variants")) {
            JsonObject entry = element.getAsJsonObject();
            if (!variant.equals(entry.get("id").getAsString())) continue;
            JsonElement section = entry.get(part);
            return section != null && section.isJsonObject() ? section.getAsJsonObject() : null;
        }
        return null;
    }

    private static JsonObject catalog() {
        if (catalog != null || unreadable) return catalog;
        try (InputStream stream = BlockCosmeticModels.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing " + RESOURCE);
            catalog = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception failure) {
            unreadable = true;
            Darkiridium.LOGGER.warn("Block cosmetic skins are unavailable", failure);
        }
        return catalog;
    }

    static List<SceneMesh.Face> faces(String variant, boolean furnace) {
        return mesh(variant, furnace).bake();
    }
}
