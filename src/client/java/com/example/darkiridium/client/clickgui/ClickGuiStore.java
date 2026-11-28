package com.example.darkiridium.client.clickgui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Separate from accounts and the main-menu crystal palette. All writes use atomic replacement. */
public final class ClickGuiStore {
    public record Configuration(Map<String, Boolean> features, String theme, GuiStyle style, boolean glasses,
                                Map<String,Integer> binds, Map<String,Map<String,com.google.gson.JsonElement>> settings) {
        public Configuration(Map<String, Boolean> features,String theme,GuiStyle style,boolean glasses) {
            this(features,theme,style,glasses,Map.of(),Map.of());
        }
        public Configuration(Map<String, Boolean> features, String theme) { this(features, theme, GuiStyle.DEFAULT, false); }
        public Configuration {
            if (style == null) style = GuiStyle.DEFAULT;
            if(binds==null) binds=Map.of();
            if(settings==null) settings=Map.of();
            if (features == null || features.size() > 512 || theme == null || !theme.matches("[a-z0-9-]{1,64}"))
                throw new IllegalArgumentException("Invalid configuration");
            features = Map.copyOf(features);
            if (features.keySet().stream().anyMatch(id -> !id.matches("[a-z][a-z0-9_.-]{0,63}")))
                throw new IllegalArgumentException("Invalid feature identifier");
            if(binds.size()>512 || binds.entrySet().stream().anyMatch(e->!e.getKey().matches("[a-z][a-z0-9_.-]{0,63}")
                    || e.getValue()==null || e.getValue() < -1 || e.getValue()>348)) throw new IllegalArgumentException("Invalid binds");
            binds=Map.copyOf(binds);
            if(settings.size()>512) throw new IllegalArgumentException("Too many feature settings");
            var copied=new java.util.LinkedHashMap<String,Map<String,com.google.gson.JsonElement>>();
            settings.forEach((id,values)-> {
                if(!id.matches("[a-z][a-z0-9_.-]{0,63}") || values==null || values.size()>256)
                    throw new IllegalArgumentException("Invalid feature settings");
                var entries=new java.util.LinkedHashMap<String,com.google.gson.JsonElement>();
                values.forEach((key,value)-> {
                    if(!key.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,63}") || value==null || !value.isJsonPrimitive()
                            || value.toString().length()>4096) throw new IllegalArgumentException("Invalid setting");
                    entries.put(key,value.deepCopy());
                });
                copied.put(id,Map.copyOf(entries));
            });
            settings=Map.copyOf(copied);
        }
        public Configuration withTheme(String value) { return new Configuration(features,value,style,glasses,binds,settings); }
        public Configuration withStyle(GuiStyle value) { return new Configuration(features,theme,value,glasses,binds,settings); }
        public Configuration withGlasses(boolean value) { return new Configuration(features,theme,style,value,binds,settings); }
    }
    public record Preferences(Configuration current, List<GuiTheme> themes, List<WorldMarker> markers) {
        public Preferences {
            if (current == null || themes == null || markers == null || themes.size() > 64 || markers.size() > 256)
                throw new IllegalArgumentException("Invalid preferences");
            themes = List.copyOf(themes); markers = List.copyOf(markers);
            if (themes.stream().map(GuiTheme::id).distinct().count() != themes.size()
                    || themes.stream().anyMatch(theme -> !theme.id().startsWith("custom-"))
                    || markers.stream().map(WorldMarker::id).distinct().count() != markers.size())
                throw new IllegalArgumentException("Duplicate or reserved identifier");
        }
        public static Preferences defaults() { return new Preferences(new Configuration(Map.of(), "iridium"), List.of(), List.of()); }
    }

    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path root;
    public ClickGuiStore(Path root) { this.root = root.toAbsolutePath().normalize(); }

    public Preferences load() throws IOException {
        Path path = root.resolve("preferences.json");
        return Files.exists(path) ? read(path, Preferences.class) : Preferences.defaults();
    }
    public void save(Preferences preferences) throws IOException { write(root.resolve("preferences.json"), preferences); }
    public void saveConfig(String name, Configuration configuration) throws IOException { write(configPath(name), configuration); }
    public Configuration loadConfig(String name) throws IOException { return read(configPath(name), Configuration.class); }
    public void deleteConfig(String name) throws IOException { Files.delete(configPath(name)); }

    public List<String> configs() throws IOException {
        Path directory = root.resolve("configs");
        if (!Files.exists(directory)) return List.of();
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile).map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".json")).map(name -> name.substring(0, name.length() - 5))
                    .filter(ClickGuiStore::validName).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        }
    }

    public static boolean validName(String name) {
        return name != null && name.equals(name.strip()) && name.matches("[\\p{L}\\p{N} _-]{1,32}")
                && !name.isBlank() && !name.matches("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])");
    }

    private Path configPath(String name) {
        if (!validName(name)) throw new IllegalArgumentException("Invalid configuration name");
        Path directory = root.resolve("configs");
        Path path = directory.resolve(name + ".json").normalize();
        if (!path.getParent().equals(directory)) throw new IllegalArgumentException("Invalid configuration path");
        return path;
    }

    private static <T> T read(Path path, Class<T> type) throws IOException {
        if (Files.size(path) > 262_144) throw new IOException("Configuration file is too large");
        try (var reader = Files.newBufferedReader(path)) {
            T result = JSON.fromJson(reader, type);
            if (result == null) throw new IOException("Empty configuration file");
            return result;
        } catch (RuntimeException failure) {
            throw new IOException("Invalid configuration file", failure);
        }
    }

    private static void write(Path path, Object value) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), ".iridium-", ".tmp");
        try {
            byte[] bytes = JSON.toJson(value).getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 262_144) throw new IOException("Configuration file is too large");
            Files.write(temporary, bytes);
            try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
