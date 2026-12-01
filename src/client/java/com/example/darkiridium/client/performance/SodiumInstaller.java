package com.example.darkiridium.client.performance;

import com.example.darkiridium.Darkiridium;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Called after the client opens a graphics context. Fabric discovers the installed pair on the next launch. */
public final class SodiumInstaller {
    private static final String GAME_VERSION = "1.21.11";
    private static final int MAX_DOWNLOAD_SIZE = 16 * 1024 * 1024;
    private static final Pattern NVIDIA_DRIVER = Pattern.compile("NVIDIA (\\d+)\\.(\\d+)");
    private static volatile boolean restartRequired;
    private static final Dependency SODIUM = new Dependency("sodium", "0.8.14",
            "AANobbMI/versions/rkdTcxoT",
            "04c43f9e8534b87a52c42ffd51b0e344d4ef92dc9cc52da33d13af6a18bf74b05380d2027f1e0db982698d0aff274c42741c1e21b313b0cd75ed3af005fc98d9");
    private static final Dependency EXTRA = new Dependency("sodium-extra", "0.9.5",
            "PtjYWJkn/versions/efIKaD8Q",
            "60716a8f0780dcedc230dda3c93265d55d823313a0846d6e7da482ed0c38506e04079ab72629c8c2201f1b248431d0037fc44e9be89e664b507be53a9a1668f4");

    private record Dependency(String id, String version, String source, String sha512) {
        String fabricVersion() { return version + "+mc" + GAME_VERSION; }
        String filename() { return id + "-fabric-" + fabricVersion() + ".jar"; }
        URI download() {
            return URI.create("https://cdn.modrinth.com/data/" + source + "/" + filename().replace("+", "%2B"));
        }
    }

    private SodiumInstaller() {}

    public static boolean isRestartRequired() {
        return restartRequired;
    }

    public static void start() {
        if ("false".equalsIgnoreCase(System.getProperty("darkiridium.sodium.autoInstall"))) return;
        var loader = FabricLoader.getInstance();
        boolean sodiumPresent = loader.isModLoaded(SODIUM.id());
        if (loader.isModLoaded(EXTRA.id())
                || sodiumPresent && loader.getModContainer(SODIUM.id()).filter(mod ->
                        mod.getMetadata().getVersion().getFriendlyString().equals(SODIUM.fabricVersion())).isEmpty()) return;
        if (loader.getModContainer("minecraft").filter(mod ->
                mod.getMetadata().getVersion().getFriendlyString().equals(GAME_VERSION)).isEmpty()) return;

        String version = GL11.glGetString(GL11.GL_VERSION);
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        boolean supported = supportsRenderer(GL.getCapabilities().OpenGL45, windows, version);
        boolean canInstall = supported && !loader.isDevelopmentEnvironment();
        Path cache = loader.getConfigDir().resolve("darkiridium/downloads");
        Path mods = loader.getGameDir().resolve("mods");
        Thread.ofVirtual().name("Dark Iridium mod downloads").start(() -> {
            try {
                Path sodium = sodiumPresent ? null : fetch(SODIUM, cache);
                Path extra = fetch(EXTRA, cache);
                if (!canInstall) {
                    Darkiridium.LOGGER.info("Sodium and Sodium Extra downloads prepared in {}. Activation skipped ({})",
                            cache, supported ? "Loom development environment" : "unsupported OpenGL context or graphics driver: " + version);
                    return;
                }
                synchronized (SodiumInstaller.class) {
                    if (!compatible(loader, sodium, extra)) return;
                    Files.createDirectories(mods);
                    boolean changed = false;
                    if (sodium != null) changed |= install(sodium, mods);
                    changed |= install(extra, mods);
                    if (changed) restartRequired = true;
                }
                Darkiridium.LOGGER.info("Sodium {} and Sodium Extra {} are ready for the next launch", SODIUM.version(), EXTRA.version());
            } catch (Exception failure) {
                Darkiridium.LOGGER.warn("Could not prepare Sodium and Sodium Extra. Minecraft will continue with the currently loaded renderer.", failure);
            }
        });
    }

    static boolean supportsRenderer(boolean openGl45, boolean windows, String version) {
        if (!openGl45 || version == null) return false;
        if (!windows || !version.contains("NVIDIA")) return true;
        var match = NVIDIA_DRIVER.matcher(version);
        if (!match.find()) return false;
        int major = Integer.parseInt(match.group(1));
        int minor = Integer.parseInt(match.group(2));
        return major > 536 || major == 536 && minor >= 23;
    }

    private static Path fetch(Dependency mod, Path cache) throws Exception {
        Files.createDirectories(cache);
        Path destination = cache.resolve(mod.filename());
        if (valid(destination, mod)) return destination;

        Path pending = Files.createTempFile(cache, mod.id() + "-", ".download");
        try {
            var connection = (HttpURLConnection) mod.download().toURL().openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(10_000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "DarkIridium/1.0 (Minecraft mod dependency installer)");
            try {
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
                    throw new IOException("Modrinth returned HTTP " + connection.getResponseCode() + " for " + mod.id());
                try (InputStream input = connection.getInputStream()) {
                    Files.write(pending, input.readNBytes(MAX_DOWNLOAD_SIZE + 1));
                }
            } finally {
                connection.disconnect();
            }
            if (!valid(pending, mod)) throw new IOException("Unexpected file size or SHA-512 for " + mod.filename());
            try {
                Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(pending, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return destination;
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    private static boolean valid(Path file, Dependency mod) throws Exception {
        if (!Files.isRegularFile(file) || Files.size(file) > MAX_DOWNLOAD_SIZE) return false;
        var hash = MessageDigest.getInstance("SHA-512").digest(Files.readAllBytes(file));
        return HexFormat.of().formatHex(hash).equals(mod.sha512());
    }

    private static boolean compatible(FabricLoader loader, Path sodium, Path extra) throws Exception {
        Map<String, Version> versions = new HashMap<>();
        for (var mod : loader.getAllMods()) {
            var metadata = mod.getMetadata();
            versions.put(metadata.getId(), metadata.getVersion());
            for (String alias : metadata.getProvides()) versions.putIfAbsent(alias, metadata.getVersion());
        }
        versions.put(SODIUM.id(), Version.parse(SODIUM.fabricVersion()));
        versions.put(EXTRA.id(), Version.parse(EXTRA.fabricVersion()));
        for (Path file : sodium == null ? new Path[]{extra} : new Path[]{sodium, extra}) {
            try (ZipFile jar = new ZipFile(file.toFile());
                 var reader = new InputStreamReader(jar.getInputStream(jar.getEntry("fabric.mod.json")), StandardCharsets.UTF_8)) {
                var metadata = JsonParser.parseReader(reader).getAsJsonObject();
                if (!metadata.has("breaks")) continue;
                for (var rule : metadata.getAsJsonObject("breaks").entrySet()) {
                    Version installed = versions.get(rule.getKey());
                    if (installed == null) continue;
                    JsonElement condition = rule.getValue();
                    boolean conflict = condition.isJsonArray()
                            ? condition.getAsJsonArray().asList().stream().anyMatch(value -> matches(value, installed))
                            : matches(condition, installed);
                    if (!conflict) continue;
                    Darkiridium.LOGGER.info("Sodium auto-install skipped: {} {} is incompatible with {}",
                            rule.getKey(), installed.getFriendlyString(), file.getFileName());
                    return false;
                }
            }
        }
        for (var loaded : loader.getAllMods()) {
            var metadata = loaded.getMetadata();
            for (var constraint : metadata.getDependencies()) {
                String id = constraint.getModId();
                if (!constraint.getKind().isSoft() && !constraint.getKind().isPositive()
                        && (id.equals(SODIUM.id()) || id.equals(EXTRA.id())) && constraint.matches(versions.get(id))) {
                    Darkiridium.LOGGER.info("Sodium auto-install skipped: {} declares a conflict with {}", metadata.getId(), id);
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean matches(JsonElement condition, Version version) {
        try {
            return VersionPredicate.parse(condition.getAsString()).test(version);
        } catch (net.fabricmc.loader.api.VersionParsingException failure) {
            throw new IllegalArgumentException("Invalid Sodium compatibility metadata", failure);
        }
    }

    private static boolean install(Path archive, Path mods) throws IOException {
        Path target = mods.resolve(archive.getFileName());
        if (Files.exists(target)) return false;
        Path pending = Files.createTempFile(mods, ".darkiridium-", ".download");
        try {
            Files.copy(archive, pending, StandardCopyOption.REPLACE_EXISTING);
            Files.move(pending, target);
            return true;
        } finally {
            Files.deleteIfExists(pending);
        }
    }
}
