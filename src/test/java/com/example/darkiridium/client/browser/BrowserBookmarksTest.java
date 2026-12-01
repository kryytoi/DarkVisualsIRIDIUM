package com.example.darkiridium.client.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BrowserBookmarksTest {
    @TempDir
    Path tempDir;

    @Test
    void loadsDefaultsAndPersistsToggledBookmarks() {
        Path file = tempDir.resolve("bookmarks.json");
        BrowserBookmarks store = new BrowserBookmarks(file);
        assertFalse(store.all().isEmpty());
        assertTrue(store.containsUrl("https://music.youtube.com/"));

        assertTrue(store.toggle("Modrinth", "https://modrinth.com"));
        assertTrue(store.containsUrl("https://modrinth.com"));

        BrowserBookmarks reloaded = new BrowserBookmarks(file);
        assertTrue(reloaded.containsUrl("https://modrinth.com/"));

        assertFalse(reloaded.toggle("Modrinth", "https://modrinth.com"));
        assertFalse(reloaded.containsUrl("https://modrinth.com"));
    }
}
