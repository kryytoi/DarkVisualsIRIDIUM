package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.render.SceneMesh;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;

public enum CrystalPalette {
    AMETHYST("amethyst", 0xFF3D2E52, 0xFFB7A1CC, 0xFF795B97),
    GLACIER("glacier", 0xFF102A3D, 0xFF83D9F5, 0xFF3D9FD1),
    EMBER("ember", 0xFF000000|SceneMesh.INK, 0xFF000000|SceneMesh.PAPER, 0xFF000000|SceneMesh.ORANGE);

    static final CrystalPalette DEFAULT = AMETHYST;

    // Loading enum colors does not initialize Fabric or touch the user's configuration.
    private static final class Selection {
        private static final CrystalPaletteStore STORE = new CrystalPaletteStore(
                FabricLoader.getInstance().getConfigDir().resolve("darkiridium/crystal-palette.txt"));
        private static CrystalPalette selected = DEFAULT;
        private static String error;
        static { reload(); }
    }

    private final String id;
    private final int shadow, highlight, body;

    CrystalPalette(String id, int shadow, int highlight, int body) {
        this.id = id;
        this.shadow = shadow;
        this.highlight = highlight;
        this.body = body;
    }

    public static CrystalPalette selected() { return Selection.selected; }
    public static String error() { return Selection.error; }
    public String id() { return id; }
    int shadow() { return shadow; }
    int highlight() { return highlight; }
    int body() { return body; }

    public static boolean cycle() {
        return select(values()[(selected().ordinal() + 1) % values().length]);
    }

    public static boolean select(CrystalPalette palette) {
        try {
            Selection.STORE.save(palette);
            Selection.selected = palette;
            Selection.error = null;
            return true;
        } catch (IOException exception) {
            Selection.error = "darkiridium.crystal.save_error";
            Darkiridium.LOGGER.warn("Could not save crystal palette", exception);
            return false;
        }
    }

    public static boolean reload() {
        try {
            Selection.selected = Selection.STORE.load();
            Selection.error = null;
            return true;
        } catch (IOException exception) {
            Selection.error = "darkiridium.crystal.load_error";
            Darkiridium.LOGGER.warn("Could not load crystal palette", exception);
            return false;
        }
    }
}
