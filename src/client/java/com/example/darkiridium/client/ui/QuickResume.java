package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Resolves and launches the player's most recent playable singleplayer world or multiplayer server. */
public final class QuickResume {
    public enum Kind { WORLD, SERVER }

    public record Target(Kind kind, String id, String label, ServerData serverData) {
        public boolean isServer() { return kind == Kind.SERVER; }
    }

    record SavedSession(Kind kind, String id) {}

    private static volatile Target cached;

    private QuickResume() {}

    private static Path sessionFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("darkiridium/last-session.txt");
    }

    public static Optional<Target> cached() {
        return Optional.ofNullable(cached);
    }

    public static void rememberCurrent(Minecraft minecraft) {
        if (minecraft == null) return;
        if (minecraft.getSingleplayerServer() != null) {
            Path root = minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize();
            Path name = root.getFileName();
            if (name != null && !name.toString().isBlank()) {
                saveSession(new SavedSession(Kind.WORLD, name.toString()));
            }
            return;
        }
        ServerData server = minecraft.getCurrentServer();
        if (server != null && !server.isLan() && !server.isRealm() && server.ip != null && !server.ip.isBlank()) {
            saveSession(new SavedSession(Kind.SERVER, server.ip.trim()));
        }
    }

    public static void loadAsync(Minecraft minecraft, Consumer<Optional<Target>> onResolved) {
        boolean allowsMultiplayer = minecraft.allowsMultiplayer();
        String lastMpIp = minecraft.options.lastMpIp == null ? "" : minecraft.options.lastMpIp.trim();
        CompletableFuture<List<LevelSummary>> worldsFuture;
        try {
            var source = minecraft.getLevelSource();
            var candidates = source.findLevelCandidates();
            worldsFuture = candidates.isEmpty()
                    ? CompletableFuture.completedFuture(List.of())
                    : source.loadLevelSummaries(candidates);
        } catch (Exception failure) {
            Darkiridium.LOGGER.debug("Could not enumerate local worlds for quick resume", failure);
            worldsFuture = CompletableFuture.completedFuture(List.of());
        }

        worldsFuture.handle((summaries, error) -> {
            if (error != null) {
                Darkiridium.LOGGER.debug("Could not load world summaries for quick resume", error);
                summaries = List.of();
            }
            SavedSession saved = readSession(sessionFile());
            List<LevelSummary> playable = summaries == null ? List.of() : summaries.stream()
                    .filter(summary -> summary.primaryActionActive() && !summary.isLocked() && !summary.isDisabled())
                    .sorted(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed())
                    .toList();
            Optional<Target> resolved = selectTarget(minecraft, saved, playable, allowsMultiplayer, lastMpIp);
            cached = resolved.orElse(null);
            return resolved;
        }).thenAccept(resolved -> minecraft.execute(() -> onResolved.accept(resolved)));
    }

    private static Optional<Target> selectTarget(Minecraft minecraft, SavedSession saved, List<LevelSummary> playable,
                                                 boolean allowsMultiplayer, String lastMpIp) {
        if (saved != null) {
            if (saved.kind() == Kind.WORLD) {
                for (LevelSummary summary : playable) {
                    if (summary.getLevelId().equals(saved.id())) {
                        return Optional.of(worldTarget(summary));
                    }
                }
            } else if (saved.kind() == Kind.SERVER && allowsMultiplayer && isValidServerIp(saved.id())) {
                return Optional.of(serverTarget(minecraft, saved.id()));
            }
        }
        if (!playable.isEmpty()) {
            return Optional.of(worldTarget(playable.getFirst()));
        }
        if (allowsMultiplayer && isValidServerIp(lastMpIp)) {
            return Optional.of(serverTarget(minecraft, lastMpIp));
        }
        return Optional.empty();
    }

    static boolean isValidServerIp(String ip) {
        return ip != null && !ip.isBlank() && ServerAddress.isValidAddress(ip);
    }

    private static Target worldTarget(LevelSummary summary) {
        String name = summary.getLevelName();
        String label = name == null || name.isBlank() ? summary.getLevelId() : name;
        return new Target(Kind.WORLD, summary.getLevelId(), label, null);
    }

    private static Target serverTarget(Minecraft minecraft, String ip) {
        ServerData data = null;
        try {
            ServerList list = new ServerList(minecraft);
            list.load();
            data = list.get(ip);
        } catch (Exception failure) {
            Darkiridium.LOGGER.debug("Could not read server list for quick resume", failure);
        }
        String label = data != null && data.name != null && !data.name.isBlank() ? data.name : ip;
        return new Target(Kind.SERVER, ip, label, data);
    }

    public static void launch(Screen parent, Minecraft minecraft, Target target) {
        if (target == null) return;
        if (target.kind() == Kind.WORLD) {
            minecraft.createWorldOpenFlows().openWorld(target.id(), () -> minecraft.setScreen(parent));
            return;
        }
        if (!isValidServerIp(target.id()) || !minecraft.allowsMultiplayer()) return;
        ServerAddress address = ServerAddress.parseString(target.id());
        ServerData data = target.serverData() != null
                ? target.serverData()
                : new ServerData(target.label(), target.id(), ServerData.Type.OTHER);
        ConnectScreen.startConnecting(parent, minecraft, address, data, false, null);
    }

    static SavedSession parseSession(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] lines = raw.strip().split("\\R", 2);
        if (lines.length < 2 || lines[1].isBlank()) return null;
        Kind kind = switch (lines[0].trim()) {
            case "world" -> Kind.WORLD;
            case "server" -> Kind.SERVER;
            default -> null;
        };
        return kind == null ? null : new SavedSession(kind, lines[1].trim());
    }

    static String formatSession(SavedSession session) {
        return (session.kind() == Kind.WORLD ? "world" : "server") + "\n" + session.id() + "\n";
    }

    private static SavedSession readSession(Path file) {
        try {
            if (!Files.isRegularFile(file)) return null;
            return parseSession(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException failure) {
            Darkiridium.LOGGER.debug("Could not read last session file", failure);
            return null;
        }
    }

    private static void saveSession(SavedSession session) {
        try {
            Path file = sessionFile();
            Files.createDirectories(file.getParent());
            Files.writeString(file, formatSession(session), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            Darkiridium.LOGGER.warn("Could not save last session for quick resume", failure);
        }
    }
}
