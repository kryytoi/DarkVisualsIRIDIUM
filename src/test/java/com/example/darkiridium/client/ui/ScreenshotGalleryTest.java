package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ScreenshotGalleryTest {
    @TempDir
    Path tempDir;

    @Test
    void listsOnlyPngScreenshotsNewestFirst() throws Exception {
        Path older = tempDir.resolve("old.png");
        Path newer = tempDir.resolve("new.png");
        Path note = tempDir.resolve("notes.txt");
        Files.writeString(older, "a");
        Files.writeString(newer, "b");
        Files.writeString(note, "c");
        Files.setLastModifiedTime(older, FileTime.from(Instant.parse("2026-01-01T10:00:00Z")));
        Files.setLastModifiedTime(newer, FileTime.from(Instant.parse("2026-01-02T10:00:00Z")));

        var list = ScreenshotGalleryScreen.listScreenshots(tempDir);
        assertEquals(2, list.size());
        assertEquals("new.png", list.get(0).getFileName().toString());
        assertEquals("old.png", list.get(1).getFileName().toString());
    }
}
