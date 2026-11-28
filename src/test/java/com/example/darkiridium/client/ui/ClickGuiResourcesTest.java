package com.example.darkiridium.client.ui;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.Font;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiResourcesTest {
    private static InputStream resource(String path) {
        var stream = ClickGuiResourcesTest.class.getResourceAsStream("/assets/darkiridium/" + path);
        assertNotNull(stream, "Missing resource: " + path);
        return stream;
    }

    @Test void everyFontProviderLoadsARealFontWithRussianAndEnglishGlyphs() throws Exception {
        for (String weight : new String[]{"regular", "medium", "semibold", "mono"}) {
            String path;
            try (var reader = new InputStreamReader(resource("font/clickgui_" + weight + ".json"), StandardCharsets.UTF_8)) {
                var provider = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("providers").get(0).getAsJsonObject();
                assertEquals("ttf", provider.get("type").getAsString());
                path = "font/" + provider.get("file").getAsString().replace("darkiridium:", "");
            }
            try (var stream = resource(path)) {
                var font = Font.createFont(Font.TRUETYPE_FONT, stream);
                assertEquals(-1, font.canDisplayUpTo("Dark Iridium Visuals Utility Configs Markers Themes Поиск функций Shift справа"), weight);
            }
        }
    }

    @Test void iconsAndRoundedSpritesAreDecodableAndHaveValidSliceBorders() throws Exception {
        for (String icon : new String[]{"eye", "sliders", "layers", "pin", "droplet", "logout", "search", "separator","glasses"}) {
            try (var stream = resource("textures/gui/clickgui/" + icon + ".png")) {
                assertNotNull(ImageIO.read(stream), icon);
            }
        }
        for (String shape : new String[]{"window", "group", "control", "tab", "key"}) {
            for (String suffix : new String[]{"", "_outline"}) {
                String path = "textures/gui/sprites/clickgui/" + shape + suffix + ".png";
                try (var stream = resource(path)) {
                    var image = ImageIO.read(stream);
                    assertNotNull(image, path);
                    assertTrue(image.getColorModel().hasAlpha(), path);
                }
                try (var reader = new InputStreamReader(resource(path + ".mcmeta"), StandardCharsets.UTF_8)) {
                    var scaling = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("gui").getAsJsonObject("scaling");
                    assertEquals("nine_slice", scaling.get("type").getAsString());
                    int border = scaling.get("border").getAsInt();
                    assertTrue(border > 0 && border * 2 < scaling.get("width").getAsInt());
                    assertTrue(border * 2 < scaling.get("height").getAsInt());
                }
            }
        }
    }
}
