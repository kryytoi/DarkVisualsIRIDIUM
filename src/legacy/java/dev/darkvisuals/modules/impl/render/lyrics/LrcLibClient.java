package dev.darkvisuals.modules.impl.render.lyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class LrcLibClient implements AutoCloseable {
    private static final String UA = "DarkVisuals/1.0 (Minecraft Mod; https://github.com/kryytoi/DarkVS)";
    private static final int MAX_HTTP_REQUESTS = 3;
    private static final long REQUEST_TIMEOUT_MS = 10_000L;
    private static final long LOOKUP_TIMEOUT_MS = 15_000L;
    private static final long NETWORK_COOLDOWN_MS = 5_000L;
    private static final LrcLibClient INSTANCE = new LrcLibClient(URI.create("https://lrclib.net/"),
            () -> net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir());

    public record FetchResult(List<LyricLine> lines, String message, boolean retryable, long retryAfterMs) {
        public FetchResult {
            lines = List.copyOf(lines);
        }
    }

    private record TrackQuery(String title, String artist) {}
    private record Lookup(String url, String label, boolean search) {}

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>(), task -> {
                Thread thread = new Thread(task, "kinetic-lyrics-loader");
                thread.setDaemon(true);
                return thread;
            });
    private final Map<String, FetchResult> cache = new ConcurrentHashMap<>();
    private final Map<String, FetchJob> inFlight = new ConcurrentHashMap<>();
    private final URI apiRoot;
    private final Supplier<Path> gameDirectory;
    private long nextNetworkAttemptMs;
    private String networkFailureMessage = "сеть временно недоступна";

    LrcLibClient(URI apiRoot, Supplier<Path> gameDirectory) {
        this.apiRoot = apiRoot;
        this.gameDirectory = gameDirectory;
    }

    public static CompletableFuture<FetchResult> fetchLyricsAsync(String trackName, String artistName,
                                                                 long durationSec, boolean debugMode) {
        return INSTANCE.fetch(trackName, artistName, durationSec, debugMode);
    }

    CompletableFuture<FetchResult> fetch(String trackName, String artistName, long durationSec, boolean debugMode) {
        if (trackName == null || trackName.isBlank()) {
            return CompletableFuture.completedFuture(new FetchResult(List.of(), "пустое название", false, 0L));
        }
        String title = trackName.strip();
        String artist = artistName != null ? artistName.strip() : "";
        String key = (title + "\u0000" + artist).toLowerCase(Locale.ROOT) + "\u0000" + durationSec;

        synchronized (inFlight) {
            FetchResult cached = cache.get(key);
            if (cached != null) {
                return CompletableFuture.completedFuture(new FetchResult(cached.lines(),
                        "кэш: " + cached.message(), false, 0L));
            }
            FetchJob existing = inFlight.get(key);
            if (existing != null) return existing.result;

            FetchJob job = new FetchJob(key, title, artist, durationSec, debugMode);
            inFlight.put(key, job);
            executor.execute(job.task);
            return job.result;
        }
    }

    private final class FetchJob {
        private final CompletableFuture<FetchResult> result = new CompletableFuture<>();
        private final FutureTask<Void> task;

        private FetchJob(String key, String title, String artist, long durationSec, boolean debugMode) {
            task = new FutureTask<>(() -> {
                try {
                    FetchResult fetched = lookup(title, artist, durationSec, debugMode);
                    if (!result.isCancelled() && !fetched.lines().isEmpty()) cache.put(key, fetched);
                    synchronized (inFlight) {
                        inFlight.remove(key, this);
                    }
                    result.complete(fetched);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    result.cancel(false);
                } catch (Exception e) {
                    result.complete(new FetchResult(List.of(), "ошибка загрузки: " + shortErr(e), true,
                            NETWORK_COOLDOWN_MS));
                } finally {
                    synchronized (inFlight) {
                        inFlight.remove(key, this);
                    }
                }
                return null;
            });
            // CompletableFuture.cancel сам по себе не прерывает supplyAsync/HttpClient.send.
            result.whenComplete((value, error) -> {
                if (!result.isCancelled()) return;
                task.cancel(true);
                executor.remove(task);
                synchronized (inFlight) {
                    inFlight.remove(key, this);
                }
            });
        }
    }

    private FetchResult lookup(String title, String artist, long durationSec, boolean debugMode)
            throws InterruptedException {
        List<TrackQuery> candidates = candidates(title, artist);
        for (TrackQuery candidate : candidates) {
            checkInterrupted();
            List<LyricLine> local = checkLocalLyrics(candidate.title(), candidate.artist());
            if (!local.isEmpty()) return new FetchResult(local, "локальный .lrc", false, 0L);
        }

        long waitMs = nextNetworkAttemptMs - System.currentTimeMillis();
        if (waitMs > 0) return new FetchResult(List.of(), networkFailureMessage, true, waitMs);

        LyricsAccumulator found = new LyricsAccumulator();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(LOOKUP_TIMEOUT_MS);
        int requests = 0;
        for (Lookup lookup : lookups(candidates, title, durationSec)) {
            if (++requests > MAX_HTTP_REQUESTS) break;
            checkInterrupted();
            try {
                List<LyricLine> lines = request(lookup, candidates, durationSec, found, deadline, debugMode);
                if (!lines.isEmpty()) return new FetchResult(lines, "синхротекст LRCLIB", false, 0L);
            } catch (IOException e) {
                long retryMs = e instanceof NetworkException network ? network.retryAfterMs : NETWORK_COOLDOWN_MS;
                networkFailureMessage = e instanceof NetworkException ? e.getMessage() : "ошибка сети: " + shortErr(e);
                nextNetworkAttemptMs = System.currentTimeMillis() + Math.max(NETWORK_COOLDOWN_MS, retryMs);
                if (debugMode) System.err.println("[KineticLyrics/Debug] " + networkFailureMessage);
                if (!found.plain.isBlank()) break;
                return new FetchResult(List.of(), networkFailureMessage, true, retryMs);
            }
        }
        if (!found.plain.isBlank()) {
            return new FetchResult(spreadPlainLyrics(found.plain, durationSec),
                    "текст без таймкодов: примерная синхронизация", false, 0L);
        }
        return new FetchResult(List.of(), "текст не найден в LRCLIB", false, 0L);
    }

    private static List<TrackQuery> candidates(String title, String artist) {
        String realArtist = isGenericArtist(artist) ? "" : artist;
        LinkedHashSet<TrackQuery> candidates = new LinkedHashSet<>();
        String[] parts = title.split("\\s+[-–—|:]\\s+", 2);
        if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()
                && (realArtist.isBlank() || normalize(parts[0]).equals(normalize(realArtist)))) {
            candidates.add(new TrackQuery(cleanTrackName(parts[1]), cleanArtistName(parts[0])));
            if (realArtist.isBlank()) {
                candidates.add(new TrackQuery(cleanTrackName(parts[0]), cleanArtistName(parts[1])));
            }
        }
        candidates.add(new TrackQuery(title, realArtist));
        candidates.add(new TrackQuery(cleanTrackName(title), cleanArtistName(realArtist)));
        return new ArrayList<>(candidates);
    }

    private List<Lookup> lookups(List<TrackQuery> candidates, String rawTitle, long durationSec) {
        Map<String, Lookup> queries = new LinkedHashMap<>();
        TrackQuery primary = candidates.get(0);
        if (!primary.artist().isBlank()) {
            String url = apiRoot.resolve("/api/get") + "?track_name=" + enc(primary.title())
                    + "&artist_name=" + enc(primary.artist())
                    + (durationSec > 0 ? "&duration=" + durationSec : "");
            queries.put(url, new Lookup(url, "get(" + primary.artist() + " — " + primary.title() + ")", false));
        }
        String cleanTitle = cleanTrackName(primary.title());
        String cleanArtist = cleanArtistName(primary.artist());
        String search = apiRoot.resolve("/api/search") + "?track_name=" + enc(cleanTitle)
                + (cleanArtist.isBlank() ? "" : "&artist_name=" + enc(cleanArtist));
        queries.put(search, new Lookup(search, "search(" + cleanArtist + " — " + cleanTitle + ")", true));

        String broadTitle = isGenericArtist(candidates.get(candidates.size() - 1).artist())
                ? cleanTrackName(rawTitle).replaceAll("\\s+[-–—|:]\\s+", " ") : cleanTitle;
        String broad = apiRoot.resolve("/api/search") + "?q=" + enc(broadTitle);
        queries.put(broad, new Lookup(broad, "search(" + broadTitle + ")", true));
        return new ArrayList<>(queries.values());
    }

    private static void checkInterrupted() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
    }

    @Override
    public void close() {
        synchronized (inFlight) {
            for (FetchJob job : List.copyOf(inFlight.values())) job.result.cancel(true);
        }
        executor.shutdownNow();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private List<LyricLine> checkLocalLyrics(String track, String artist) {
        if (track == null || track.isBlank()) return Collections.emptyList();
        File[] dirs;
        Path gd = gameDirectory.get();
        {
            java.util.List<File> lst = new ArrayList<>();
            lst.add(gd.resolve("darkvisuals/lyrics").toFile());
            lst.add(new File("darkvisuals/lyrics"));
            lst.add(new File("lyrics"));
            lst.add(new File("config/darkvisuals/lyrics"));
            dirs = lst.toArray(new File[0]);
        }
        String normT = normalize(track);
        String normA = normalize(artist);
        if (normT.isBlank()) return Collections.emptyList();

        for (File dir : dirs) {
            if (!dir.exists() || !dir.isDirectory()) continue;
            File[] files = dir.listFiles((d, name) -> {
                String l = name.toLowerCase(Locale.ROOT);
                return l.endsWith(".lrc") || l.endsWith(".txt");
            });
            if (files == null) continue;
            for (File file : files) {
                String name = file.getName();
                String fname = normalize(name.substring(0, name.lastIndexOf('.')));
                if (fname.equals(normT) || fname.contains(normT) && (normA.isBlank() || fname.contains(normA))) {
                    try {
                        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                        List<LyricLine> parsed = LrcParser.parse(content);
                        if (!parsed.isEmpty()) return parsed;
                    } catch (Exception ignored) {}
                }
            }
        }
        return Collections.emptyList();
    }

    private List<LyricLine> request(Lookup lookup, List<TrackQuery> candidates, long durationSec,
                                   LyricsAccumulator found, long deadline, boolean debugMode)
            throws IOException, InterruptedException {
        long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
        if (remainingMs <= 0) throw new IOException("истекло время поиска текста");
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(lookup.url()))
                .header("User-Agent", UA)
                .header("Accept", "application/json")
                .timeout(Duration.ofMillis(Math.min(REQUEST_TIMEOUT_MS, remainingMs)))
                .GET()
                .build();
        long startedAt = System.nanoTime();
        HttpResponse<String> response = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        checkInterrupted();
        int status = response.statusCode();
        if (debugMode) System.out.printf("[KineticLyrics/Debug] %s: HTTP %d (%d мс)%n", lookup.label(), status,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
        if (status == 429 || status == 408 || status >= 500) {
            throw new NetworkException("LRCLIB временно недоступен (HTTP " + status + ")", retryAfter(response));
        }
        if (status != 200) return Collections.emptyList();

        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            if (!lookup.search()) {
                if (!parsed.isJsonObject()) throw new IOException("LRCLIB вернул некорректный ответ");
                JsonObject entry = parsed.getAsJsonObject();
                return entryScore(entry, candidates, durationSec) >= 0 ? found.extract(entry) : List.of();
            }
            if (!parsed.isJsonArray()) throw new IOException("LRCLIB вернул некорректный ответ");
            JsonArray array = parsed.getAsJsonArray();
            List<JsonObject> ordered = new ArrayList<>();
            for (JsonElement element : array) {
                if (element.isJsonObject() && entryScore(element.getAsJsonObject(), candidates, durationSec) >= 0) {
                    ordered.add(element.getAsJsonObject());
                }
            }
            ordered.sort(Comparator.comparingDouble((JsonObject entry) -> entryScore(entry, candidates, durationSec)).reversed());
            for (JsonObject entry : ordered) {
                List<LyricLine> lines = found.extract(entry);
                if (!lines.isEmpty()) return lines;
            }
            return Collections.emptyList();
        } catch (RuntimeException e) {
            throw new IOException("не удалось прочитать ответ LRCLIB", e);
        }
    }

    private static double entryScore(JsonObject entry, List<TrackQuery> candidates, long durationSec) {
        String title = stringValue(entry, "trackName");
        String artist = stringValue(entry, "artistName");
        double best = -1;
        for (TrackQuery candidate : candidates) {
            double titleScore = similarity(cleanTrackName(title), cleanTrackName(candidate.title()));
            double artistScore = candidate.artist().isBlank() ? 1 : similarity(artist, candidate.artist());
            if (titleScore < 0.6 || artistScore < 0.45) continue;
            double score = titleScore * 100 + artistScore * 60;
            if (durationSec > 0 && entry.has("duration") && !entry.get("duration").isJsonNull()) {
                double difference = Math.abs(entry.get("duration").getAsDouble() - durationSec);
                if (difference > Math.max(12, durationSec * 0.08)) continue;
                score += Math.max(0, 30 - difference * 2);
            }
            best = Math.max(best, score);
        }
        return best;
    }

    private static double similarity(String first, String second) {
        String a = normalize(first);
        String b = normalize(second);
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 1;
        return a.contains(b) || b.contains(a) ? Math.min(a.length(), b.length()) / (double) Math.max(a.length(), b.length()) : 0;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static String stringValue(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : "";
    }

    private static final class LyricsAccumulator {
        private String plain = "";

        private List<LyricLine> extract(JsonObject entry) {
            if (entry.has("instrumental") && !entry.get("instrumental").isJsonNull()
                    && entry.get("instrumental").getAsBoolean()) return List.of();
            List<LyricLine> synced = LrcParser.parse(stringValue(entry, "syncedLyrics"));
            if (!synced.isEmpty()) return synced;
            if (plain.isBlank()) plain = stringValue(entry, "plainLyrics");
            return List.of();
        }
    }

    private static long retryAfter(HttpResponse<?> response) {
        String value = response.headers().firstValue("Retry-After").orElse("");
        try {
            return Math.max(NETWORK_COOLDOWN_MS, Math.min(300_000L, Long.parseLong(value) * 1000L));
        } catch (NumberFormatException ignored) {
            try {
                long waitMs = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
                        - System.currentTimeMillis();
                return Math.max(NETWORK_COOLDOWN_MS, Math.min(300_000L, waitMs));
            } catch (RuntimeException ignoredDate) {
                return NETWORK_COOLDOWN_MS;
            }
        }
    }

    private static final class NetworkException extends IOException {
        private final long retryAfterMs;

        private NetworkException(String message, long retryAfterMs) {
            super(message);
            this.retryAfterMs = retryAfterMs;
        }
    }

    private static String shortErr(Exception e) {
        String msg = e.getMessage();
        return e.getClass().getSimpleName() + (msg != null && !msg.isBlank() ? " — " + msg : "");
    }

    private static List<LyricLine> spreadPlainLyrics(String plain, long durationSec) {
        if (plain == null || plain.isBlank()) return Collections.emptyList();

        List<String> texts = new ArrayList<>();
        for (String raw : plain.split("\\r?\\n")) {
            String t = raw.trim();
            if (!t.isEmpty()) texts.add(t);
        }
        if (texts.isEmpty()) return Collections.emptyList();

        long totalMs = durationSec > 0 ? durationSec * 1000L : texts.size() * 3500L;

        long leadInMs = Math.min(6000L, totalMs / 12);
        long usableMs = Math.max(1000L, totalMs - leadInMs);
        long stepMs = Math.max(900L, usableMs / texts.size());

        List<LyricLine> out = new ArrayList<>(texts.size());
        for (int i = 0; i < texts.size(); i++) {
            out.add(new LyricLine(leadInMs + i * stepMs, texts.get(i)));
        }
        return out;
    }

    private static String cleanTrackName(String trackName) {
        if (trackName == null) return "";
        String s = trackName;

        s = s.replaceAll("(?i)\\(\\s*\\b(?:feat|ft|with|prod)\\b\\.?[^)]*\\)", " ");
        s = s.replaceAll("(?i)\\[\\s*\\b(?:feat|ft|with|prod)\\b\\.?[^\\]]*\\]", " ");
        s = s.replaceAll("(?i)\\((?:official|lyric|audio|video|music video|visualizer|remaster|remastered|hd|4k|explicit|slowed|reverb|speed up|nightcore|клип|премьера|текст|слова|трек)[^)]*\\)", " ");
        s = s.replaceAll("(?i)\\[(?:official|lyric|audio|video|music video|visualizer|remaster|remastered|hd|4k|explicit|slowed|reverb|speed up|nightcore|клип|премьера|текст|слова|трек)[^\\]]*\\]", " ");

        s = s.replaceAll("(?i)\\s*[-–—|]\\s*(?:official|lyric|audio|video|remaster(?:ed)?|radio edit|single version|album version|bonus track|live|клип|премьера|текст).*$", " ");
        s = s.replaceAll("(?i)\\s*[-–—]?\\s*\\b(?:feat|ft)\\b\\.?\\s+.*$", " ");
        s = s.replaceAll("[«»\"]", " ");
        s = s.replaceAll("\\s{2,}", " ");

        String cleaned = s.trim();
        return cleaned.isEmpty() ? trackName.trim() : cleaned;
    }

    private static String cleanArtistName(String artistName) {
        if (artistName == null) return "";
        String s = artistName.split("(?i)\\s*(?:,|&|;|/|\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*")[0];
        s = s.replaceAll("(?i)\\s*[-–—]?\\s*(?:topic|тема|канал|channel)$", "");
        s = s.replaceAll("[«»\"]", "");
        String cleaned = s.trim();
        return cleaned.isEmpty() ? artistName.trim() : cleaned;
    }

    private static boolean isGenericArtist(String a) {
        if (a == null || a.isBlank()) return true;
        return a.strip().toLowerCase(Locale.ROOT).matches("(?:youtube(?: music)?|spotify|chrome|(?:ms)?edge|opera|firefox|"
                + "browser|yandex(?: music)?|яндекс(?:[ .]?музыка)?|музыка|music|vlc(?: media player)?|"
                + "unknown(?: artist)?|неизвестный(?: исполнитель)?|плеер|player|media player|вк(?: музыка)?|vk(?: music)?)(?:\\.exe)?");
    }
}
