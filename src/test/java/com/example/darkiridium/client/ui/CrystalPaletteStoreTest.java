package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class CrystalPaletteStoreTest {
    @TempDir Path directory;

    @Test
    void persistsEveryPaletteAcrossNewStoreInstances() throws IOException {
        Path file = directory.resolve("darkiridium/crystal-palette.txt");
        assertEquals(CrystalPalette.DEFAULT, new CrystalPaletteStore(file).load());
        for (CrystalPalette palette : CrystalPalette.values()) {
            new CrystalPaletteStore(file).save(palette);
            assertEquals(palette, new CrystalPaletteStore(file).load());
            assertEquals(palette.id(), Files.readString(file).trim());
        }
        try (var files = Files.list(file.getParent())) { assertEquals(1, files.count()); }
    }

    @Test
    void unknownValueFallsBackWithoutRewritingIt() throws IOException {
        Path file = directory.resolve("crystal-palette.txt");
        Files.writeString(file, "future-theme\n");
        assertEquals(CrystalPalette.DEFAULT, new CrystalPaletteStore(file).load());
        assertEquals("future-theme\n", Files.readString(file));
    }

    @Test
    void rejectsOversizedFilesAndReportsWriteFailures() throws IOException {
        Path file = directory.resolve("crystal-palette.txt");
        Files.writeString(file, "x".repeat(257));
        assertThrows(IOException.class, () -> new CrystalPaletteStore(file).load());
        Path blocked = directory.resolve("blocked");
        Files.writeString(blocked, "preserve");
        assertThrows(IOException.class, () -> new CrystalPaletteStore(blocked.resolve("palette.txt"))
                .save(CrystalPalette.GLACIER));
        assertEquals("preserve", Files.readString(blocked));
    }

    @Test
    void paletteSaveLeavesAccountsUntouched() throws IOException {
        Path accounts = directory.resolve("accounts.json");
        Files.writeString(accounts, "{\"accounts\":[\"Darko\"]}");
        new CrystalPaletteStore(directory.resolve("crystal-palette.txt")).save(CrystalPalette.EMBER);
        assertEquals("{\"accounts\":[\"Darko\"]}", Files.readString(accounts));
    }
}
