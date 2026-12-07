package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.darkvisuals.client.managers.FriendsManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class FriendsAndWardrobeTest {
    @Test void friendsAreCaseInsensitiveDeduplicatedAndPersisted(@TempDir Path directory) {
        FriendsManager.init(directory.toFile());
        FriendsManager.clear();
        FriendsManager.addFriend("Steve");
        FriendsManager.addFriend("steve");
        FriendsManager.addFriend("Alex");
        assertEquals(2, FriendsManager.getFriends().size());
        assertTrue(FriendsManager.checkFriend("STEVE"));
        FriendsManager.removeFriend("alEx");
        assertFalse(FriendsManager.checkFriend("alex"));
        FriendsManager.load();
        assertEquals(1, FriendsManager.getFriends().size());
        assertEquals("Steve", FriendsManager.getFriends().getFirst());
    }

    @Test void catalogHasEightyUniqueItemsWithTranslations() throws IOException {
        assertEquals(80, Wardrobe.CATALOG.size());
        assertEquals(20, Wardrobe.CATALOG.stream().filter(Wardrobe.Item::seasonal).count());
        assertEquals(80, new HashSet<>(Wardrobe.CATALOG.stream().map(Wardrobe.Item::id).toList()).size());
        assertTrue(Wardrobe.CATALOG.stream().anyMatch(item -> !item.body()));
        assertTrue(Wardrobe.CATALOG.stream().anyMatch(Wardrobe.Item::body));
        JsonObject english = locale("en_us"), russian = locale("ru_ru");
        for (var item : Wardrobe.CATALOG) {
            assertTrue(english.has(item.label()), item.id());
            assertTrue(russian.has(item.label()), item.id());
            assertFalse(english.get(item.label()).getAsString().isBlank(), item.id());
            assertFalse(russian.get(item.label()).getAsString().isBlank(), item.id());
        }
    }

    @Test void everyNewShapeBuildsGeometryThatFitsThePlayerModel() {
        for (var item : Wardrobe.CATALOG) {
            var model = CosmeticMeshes.item(item);
            assertFalse(model.solid().isEmpty(), item.id());
            assertTrue(model.solid().size() < 6000, item.id() + " triangle budget");
            model.solid().forEach(face -> {
                assertTrue(Double.isFinite(face.a().position().x()) && Math.abs(face.a().position().x()) < 24, item.id());
                assertTrue(Double.isFinite(face.a().normal().length()) && Math.abs(face.a().normal().length() - 1) < 1e-6, item.id());
            });
        }
    }

    @Test void paletteSwatchesAreOpaqueUniqueTokens() {
        assertEquals(20, ColorPaletteScreen.PALETTE.length);
        assertEquals(20, new HashSet<>(java.util.Arrays.stream(ColorPaletteScreen.PALETTE).boxed().toList()).size());
        for (int color : ColorPaletteScreen.PALETTE) assertEquals(0xFF, color >>> 24);
    }

    private static JsonObject locale(String locale) throws IOException {
        var resource = FriendsAndWardrobeTest.class.getResourceAsStream("/assets/darkiridium/lang/" + locale + ".json");
        assertNotNull(resource, locale);
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
