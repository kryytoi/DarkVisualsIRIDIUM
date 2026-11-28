package com.example.darkiridium.client.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CrystalResourcesTest {
    @Test
    void bothLanguagesCoverEveryPaletteAndPreferenceWithMatchingParameters() throws IOException {
        JsonObject russian = locale("ru_ru"), english = locale("en_us");
        assertEquals(russian.keySet(), english.keySet());
        for (String key : russian.keySet()) {
            String ru = russian.get(key).getAsString(), en = english.get(key).getAsString();
            assertFalse(ru.isBlank(), key);
            assertFalse(en.isBlank(), key);
            assertEquals(ru.split("%s", -1).length, en.split("%s", -1).length, key);
        }
        for (CrystalPalette palette : CrystalPalette.values()) {
            assertTrue(russian.has("darkiridium.crystal.palette." + palette.id()), palette.id());
        }
        for (String suffix : new String[]{"settings", "description", "palette.open", "palette.tooltip",
                "palette.current", "minecraft", "save_error", "load_error"}) {
            assertTrue(russian.has("darkiridium.crystal." + suffix), suffix);
        }
        for (String mode : new String[]{"launcher", "offline"}) {
            String key = "darkiridium.menu.profile." + mode;
            assertTrue(russian.has(key));
            assertFalse(russian.get(key).getAsString().contains("%s"), "Status does not repeat the nickname");
            assertFalse(english.get(key).getAsString().contains("%s"));
        }
        for (String tab : new String[]{"visuals", "utility", "configs", "markers", "themes"}) {
            assertTrue(russian.has("darkiridium.clickgui.empty." + tab));
        }
        assertTrue(russian.has("key.darkiridium.clickgui"));
        assertTrue(russian.has("key.category.darkiridium.client"));
    }

    private static JsonObject locale(String locale) throws IOException {
        var resource = CrystalResourcesTest.class.getResourceAsStream("/assets/darkiridium/lang/" + locale + ".json");
        assertNotNull(resource, locale);
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
