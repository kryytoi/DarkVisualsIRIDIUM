package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.client.render.SceneMesh;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Guards the Blender export that the in-world skins are built from. */
class BlockCosmeticModelsTest {
    private static final List<String> VARIANTS = List.of(
            "bone", "nether", "ice", "iridium", "forest",
            "royal", "ender", "newyear", "steampunk", "pumpkin");

    @Test
    void exportContainsEveryVariantAndBothBlocks() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/assets/darkiridium/block_cosmetics.json")) {
            assertNotNull(stream, "block_cosmetics.json is missing from resources");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<String> ids = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("variants")) {
                JsonObject variant = element.getAsJsonObject();
                ids.add(variant.get("id").getAsString());
                for (String part : List.of("workbench", "furnace")) {
                    JsonObject section = variant.getAsJsonObject(part);
                    assertNotNull(section, variant.get("id").getAsString() + " is missing " + part);
                    for (String face : List.of("front", "right", "back", "left", "top", "bottom")) {
                        JsonObject texture = section.getAsJsonObject("faces").getAsJsonObject(face);
                        assertEquals(256, texture.get("indices").getAsString().length(),
                                variant.get("id").getAsString() + " " + part + " " + face + " is not 16x16");
                        assertTrue(texture.get("palette").getAsString().length() % 6 == 0);
                    }
                }
            }
            assertEquals(VARIANTS, ids);
        }
    }

    @Test
    void everyVariantBuildsACubeWithDecorationOnTop() {
        for (String variant : VARIANTS) {
            for (boolean furnace : new boolean[]{false, true}) {
                List<SceneMesh.Face> faces = BlockCosmeticModels.faces(variant, furnace);
                String name = variant + (furnace ? " furnace" : " workbench");
                assertFalse(faces.isEmpty(), name + " built no geometry");
                double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
                double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
                boolean decorated = false;
                for (SceneMesh.Face face : faces) {
                    for (SceneMesh.Vertex vertex : List.of(face.a(), face.b(), face.c())) {
                        minX = Math.min(minX, vertex.position().x);
                        minY = Math.min(minY, vertex.position().y);
                        minZ = Math.min(minZ, vertex.position().z);
                        maxX = Math.max(maxX, vertex.position().x);
                        maxY = Math.max(maxY, vertex.position().y);
                        maxZ = Math.max(maxZ, vertex.position().z);
                        if (vertex.position().y > 1.05) decorated = true;
                        assertEquals(255, vertex.color() >>> 24, name + " has a translucent vertex");
                    }
                }
                // The shell hugs the unit cube; the decoration may overhang it on any axis.
                assertTrue(minX > -.8 && maxX < 1.8, name + " is too wide on x: " + minX + ".." + maxX);
                assertTrue(minZ > -.8 && maxZ < 1.8, name + " is too wide on z: " + minZ + ".." + maxZ);
                assertTrue(minY > -.06 && maxY < 3.0, name + " has an unexpected height: " + minY + ".." + maxY);
                assertTrue(decorated, name + " lost its decoration (faces=" + faces.size()
                        + ", y=" + minY + ".." + maxY + ")");
            }
        }
    }
}
