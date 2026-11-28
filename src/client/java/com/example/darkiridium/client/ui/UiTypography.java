package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.FontDescription;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

enum UiTypography {
    EDITORIAL("editorial", "lora_regular", "poppins_semibold"),
    SANS("sans", "poppins_regular", "poppins_semibold"),
    CLASSIC("classic", "ui", "ui_bold");

    final String id;
    private final FontDescription body;
    private final FontDescription heading;
    private static UiTypography active = load();

    UiTypography(String id, String body, String heading) {
        this.id = id;
        this.body = font(body);
        this.heading = font(heading);
    }

    static UiTypography active() { return active; }

    FontDescription fontFor(IridiumUi.Face face) {
        if (this == CLASSIC && face == IridiumUi.Face.DISPLAY) return font("welcome_display");
        return face == IridiumUi.Face.REGULAR ? body : heading;
    }

    private static FontDescription font(String name) { return new FontDescription.Resource(Darkiridium.id(name)); }

    static void select(UiTypography choice) throws IOException {
        if (choice == active) return;
        Path path = path();
        Files.createDirectories(path.getParent());
        Path pending = Files.createTempFile(path.getParent(), "ui-font-", ".tmp");
        try {
            Files.writeString(pending, choice.id + "\n");
            try {
                Files.move(pending, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING);
            }
            active = choice;
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    private static UiTypography load() {
        Path path = path();
        if (!Files.isRegularFile(path)) return EDITORIAL;
        try {
            String id = Files.readString(path).strip();
            for (var option : values()) if (id.equals(option.id)) return option;
        } catch (IOException failure) {
            Darkiridium.LOGGER.warn("Could not load the interface font", failure);
        }
        return EDITORIAL;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("darkiridium/ui-font");
    }
}
