package com.example.darkiridium.client.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Independent visual preference; account data never enters this file. */
public final class CrystalPaletteStore {
    private final Path file;

    public CrystalPaletteStore(Path file) { this.file = file.toAbsolutePath().normalize(); }

    public CrystalPalette load() throws IOException {
        if (!Files.exists(file)) return CrystalPalette.DEFAULT;
        if (Files.size(file) > 256) throw new IOException("Crystal palette file is too large");
        String id = Files.readString(file, StandardCharsets.UTF_8).trim();
        for (CrystalPalette palette : CrystalPalette.values()) if (palette.id().equals(id)) return palette;
        return CrystalPalette.DEFAULT;
    }

    public void save(CrystalPalette palette) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "crystal-palette-", ".tmp");
        try {
            Files.writeString(temporary, palette.id() + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException | AccessDeniedException exception) {
                try {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                } catch (AccessDeniedException retryFailure) {
                    Files.writeString(file, palette.id() + "\n", StandardCharsets.UTF_8);
                }
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
