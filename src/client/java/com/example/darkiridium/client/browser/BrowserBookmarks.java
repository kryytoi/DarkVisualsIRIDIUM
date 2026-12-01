package com.example.darkiridium.client.browser;

import com.example.darkiridium.Darkiridium;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Persistent bookmarks list for Iridium Browser. */
public final class BrowserBookmarks {
    public record Bookmark(String title, String url) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<Bookmark>>() {}.getType();
    private static final List<Bookmark> DEFAULTS = List.of(
            new Bookmark("YouTube Music", "https://music.youtube.com"),
            new Bookmark("Minecraft Wiki", "https://minecraft.wiki"),
            new Bookmark("Chunkbase", "https://www.chunkbase.com")
    );
    private static final int MAX_BOOKMARKS = 16;

    private final Path file;
    private final List<Bookmark> entries = new ArrayList<>();
    private boolean loaded;

    private static final BrowserBookmarks INSTANCE = new BrowserBookmarks(null);

    public BrowserBookmarks(Path file) {
        this.file = file;
    }

    public static BrowserBookmarks get() {
        return INSTANCE;
    }

    private Path storePath() {
        return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("darkiridium/browser-bookmarks.json");
    }

    public synchronized List<Bookmark> all() {
        ensureLoaded();
        return List.copyOf(entries);
    }

    public synchronized boolean containsUrl(String url) {
        if (url == null || url.isBlank() || "about:blank".equals(url)) return false;
        ensureLoaded();
        String norm = normalizeUrl(url);
        return entries.stream().anyMatch(b -> normalizeUrl(b.url()).equals(norm));
    }

    public synchronized boolean toggle(String title, String url) {
        if (url == null || url.isBlank() || "about:blank".equals(url)) return false;
        ensureLoaded();
        String norm = normalizeUrl(url);
        for (int i = 0; i < entries.size(); i++) {
            if (normalizeUrl(entries.get(i).url()).equals(norm)) {
                entries.remove(i);
                save();
                return false;
            }
        }
        String cleanTitle = title == null || title.isBlank() || "about:blank".equals(title) ? hostLabel(url) : title.strip();
        if (cleanTitle.length() > 28) cleanTitle = cleanTitle.substring(0, 27) + "…";
        if (entries.size() >= MAX_BOOKMARKS) entries.removeFirst();
        entries.add(new Bookmark(cleanTitle, url.strip()));
        save();
        return true;
    }

    private void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path path = storePath();
        if (Files.isRegularFile(path)) {
            try {
                List<Bookmark> parsed = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), LIST_TYPE);
                if (parsed != null) {
                    for (Bookmark b : parsed) {
                        if (b != null && b.url() != null && !b.url().isBlank() && b.title() != null) {
                            entries.add(new Bookmark(b.title().strip(), b.url().strip()));
                        }
                    }
                    return;
                }
            } catch (Exception failure) {
                Darkiridium.LOGGER.warn("Could not read browser bookmarks; using defaults", failure);
            }
        }
        entries.addAll(DEFAULTS);
    }

    private void save() {
        Path path = storePath();
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(entries), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            Darkiridium.LOGGER.warn("Could not save browser bookmarks", failure);
        }
    }

    static String normalizeUrl(String url) {
        String s = url.strip();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    static String hostLabel(String url) {
        String clean = url.replaceFirst("^https?://(www\\.)?", "");
        int slash = clean.indexOf('/');
        return slash > 0 ? clean.substring(0, slash) : clean;
    }
}
