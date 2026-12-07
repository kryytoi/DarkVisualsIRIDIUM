package com.example.darkiridium.client.ai;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class OpenCodeClient {
    public record Limit(Instant reset, String message) {}
    public record Result(String text, Limit limit, String error) {}

    private static final Pattern RATE_LIMIT = Pattern.compile("(?i)(?<![0-9])429(?![0-9])|rate.?limit|quota exceeded|too many requests|usage limit");
    private static final Pattern RETRY_SECONDS = Pattern.compile("(?i)(?:retry[- ]after|retry in|wait)\\s*[:=]?\\s*(\\d+)\\s*(seconds?|secs?|s)?");
    private static final Pattern MODEL_ID = Pattern.compile("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(?:#[A-Za-z0-9._-]+)?$");
    private static final List<String> PREFERRED_TOKENS = List.of("flash-lite", "flash", "mini", "haiku", "nano", "free");
    private static final Set<String> RETIRED_MODELS = Set.of("google/gemini-2.5-flash-lite");
    private static volatile Process active;
    private static volatile List<String> cachedModels;
    private static volatile long modelsCheckedAt;

    private OpenCodeClient() {}

    public static CompletableFuture<Result> ask(String prompt, String model, Consumer<Limit> onLimit) {
        return CompletableFuture.supplyAsync(() -> run(prompt, model, onLimit));
    }

    public static CompletableFuture<Result> askAuto(String prompt, Set<String> unavailable,
                                                    BiConsumer<String, Limit> onModelLimit) {
        return CompletableFuture.supplyAsync(() -> runAuto(prompt, unavailable, onModelLimit));
    }

    private static Result runAuto(String prompt, Set<String> initialUnavailable,
                                  BiConsumer<String, Limit> onModelLimit) {
        Set<String> blockedModels = new LinkedHashSet<>(initialUnavailable == null ? Set.of() : initialUnavailable);
        Set<String> blockedProviders = new LinkedHashSet<>();
        List<String> available = discoverModels();
        String envOverride = System.getenv("IRIDIUM_OPENCODE_MODEL");
        if (envOverride != null && !envOverride.isBlank()) {
            String trimmed = envOverride.strip();
            if (!blockedModels.contains(trimmed)) {
                List<String> withOverride = new ArrayList<>();
                withOverride.add(trimmed);
                for (String m : available) if (!m.equals(trimmed)) withOverride.add(m);
                available = withOverride;
            }
        }
        Result last = null;
        int regionErrors = 0;
        int limitErrors = 0;
        for (int attempt = 0; attempt < 8; attempt++) {
            String chosen = pickModel(available, blockedModels, blockedProviders);
            if (chosen == null) break;
            Result result = run(prompt, chosen, limit -> {
                if (onModelLimit != null) onModelLimit.accept(chosen, limit);
            });
            if (result.error() == null && result.limit() == null) return result;
            last = result;
            if (chosen.isBlank()) break;
            blockedModels.add(chosen);
            String provider = providerOf(chosen);
            if (result.limit() != null) {
                limitErrors++;
                if (onModelLimit != null) onModelLimit.accept(chosen, result.limit());
                if ("opencode".equals(provider) && result.limit().message() != null
                        && result.limit().message().toLowerCase(Locale.ROOT).contains("free usage limit")) {
                    blockedProviders.add(provider);
                }
            } else if (result.error() != null) {
                String lower = result.error().toLowerCase(Locale.ROOT);
                if (isRegionBlock(lower)) {
                    regionErrors++;
                    blockedProviders.add(provider);
                } else if (lower.contains("无权访问") || lower.contains("authentication") || lower.contains("unauthorized")) {
                    blockedProviders.add(provider);
                }
            }
        }
        if (available.isEmpty()) {
            return run(prompt, "", limit -> {
                if (onModelLimit != null) onModelLimit.accept("", limit);
            });
        }
        if (last != null && last.limit() != null && regionErrors == 0) return last;
        if (regionErrors > 0 || limitErrors > 0) {
            return new Result("", last == null ? null : last.limit(),
                    "No OpenCode provider responded (region blocked or free quota reached). Check OpenCode provider/VPN.");
        }
        return last != null ? last : new Result("", null, "No available OpenCode model responded");
    }

    static String pickModel(List<String> available, Set<String> unavailable) {
        return pickModel(available, unavailable, Set.of());
    }

    static String pickModel(List<String> available, Set<String> unavailableModels, Set<String> unavailableProviders) {
        if (available == null || available.isEmpty()) return "";
        List<String> candidates = available.stream()
                .filter(id -> !RETIRED_MODELS.contains(id))
                .filter(id -> unavailableModels == null || !unavailableModels.contains(id))
                .filter(id -> unavailableProviders == null || !unavailableProviders.contains(providerOf(id)))
                .toList();
        if (candidates.isEmpty()) return null;
        for (String token : PREFERRED_TOKENS) {
            for (String candidate : candidates) {
                if (candidate.toLowerCase(Locale.ROOT).contains(token)) return candidate;
            }
        }
        return candidates.getFirst();
    }

    static String providerOf(String modelId) {
        if (modelId == null) return "";
        int slash = modelId.indexOf('/');
        return slash > 0 ? modelId.substring(0, slash) : "";
    }

    private static boolean isRegionBlock(String lower) {
        return lower.contains("location is not supported")
                || lower.contains("not available in your country")
                || lower.contains("country, region, or territory not supported")
                || lower.contains("regionerror")
                || lower.contains("unsupported_country");
    }

    static List<String> parseModels(String output) {
        if (output == null || output.isBlank()) return List.of();
        LinkedHashSet<String> models = new LinkedHashSet<>();
        for (String raw : output.split("\\R")) {
            String trimmed = raw.strip();
            if (trimmed.isEmpty()) continue;
            for (String token : trimmed.split("\\s+")) {
                if (MODEL_ID.matcher(token).matches()) {
                    models.add(token);
                    break;
                }
            }
        }
        return List.copyOf(models);
    }

    private static List<String> discoverModels() {
        long now = System.nanoTime();
        List<String> cached = cachedModels;
        if (cached != null && !cached.isEmpty() && now - modelsCheckedAt < TimeUnit.MINUTES.toNanos(5)) {
            return cached;
        }
        Process process = null;
        try {
            var args = new ArrayList<>(List.of(executable(), "models"));
            var builder = new ProcessBuilder(args).redirectErrorStream(true);
            builder.environment().put("OPENCODE_DISABLE_PLUGINS", "1");
            builder.environment().put("OPENCODE_DISABLE_EXTERNAL_SKILLS", "1");
            builder.environment().put("OPENCODE_DISABLE_PROJECT_CONFIG", "1");
            builder.environment().put("OPENCODE_DISABLE_AUTOUPDATE", "1");
            process = builder.start();
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                terminate(process);
                return cached == null ? List.of() : cached;
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            List<String> parsed = parseModels(output);
            if (!parsed.isEmpty()) {
                cachedModels = parsed;
                modelsCheckedAt = now;
                return parsed;
            }
        } catch (IOException ignored) {
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (process != null && process.isAlive()) terminate(process);
        }
        return cached == null ? List.of() : cached;
    }

    private static Result run(String prompt, String model, Consumer<Limit> onLimit) {
        Process process = null;
        try {
            if (!model.isBlank() && !model.matches("[A-Za-z0-9._/-]+(?:#[A-Za-z0-9._-]+)?"))
                return new Result("", null, "Invalid provider/model identifier");
            Path work = FabricLoader.getInstance().getConfigDir().resolve("darkiridium/iridium-ai");
            Files.createDirectories(work);
            var args = new ArrayList<>(List.of(executable(), "run", "--format", "json", "--agent", "iridium"));
            if (standalone(args.getFirst())) args.add("--standalone");
            if (!model.isBlank()) { args.add("--model"); args.add(model); }
            args.add("--");
            var builder = new ProcessBuilder(args).directory(work.toFile()).redirectErrorStream(true);
            builder.environment().put("OPENCODE_CONFIG_CONTENT", """
                    {"permission":{"*":"deny"},"plugin":[],"mcp":{},
                     "agent":{"iridium":{"description":"Iridium visual settings assistant","mode":"primary",
                       "permission":{"*":"deny"},"prompt":"Only produce the typed Iridium visual response. Do not use any tool."}}}
                    """);
            builder.environment().put("OPENCODE_DISABLE_PLUGINS", "1");
            builder.environment().put("OPENCODE_DISABLE_EXTERNAL_SKILLS", "1");
            builder.environment().put("OPENCODE_DISABLE_PROJECT_CONFIG", "1");
            builder.environment().put("OPENCODE_DISABLE_AUTOUPDATE", "1");
            process = builder.start();
            active = process;
            Process running = process;
            CompletableFuture.delayedExecutor(20, TimeUnit.SECONDS).execute(() -> { if (running.isAlive()) terminate(running); });
            try (var stdin = process.getOutputStream()) { stdin.write(prompt.getBytes(StandardCharsets.UTF_8)); }

            var reply = new StringBuilder();
            String diagnostic = "";
            Limit limit = null;
            int stepStarts = 0;
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) {
                    JsonObject event;
                    try { event = JsonParser.parseString(line).getAsJsonObject(); }
                    catch (RuntimeException notJson) {
                        if (!line.isBlank()) diagnostic = compact(line);
                        if (RATE_LIMIT.matcher(line).find()) {
                            limit = new Limit(reset(line), compact(line));
                            onLimit.accept(limit);
                        }
                        continue;
                    }
                    String type = member(event, "type");
                    if (type.equals("step_start")) {
                        if (++stepStarts >= 2 && reply.isEmpty()) {
                            diagnostic = "Provider timed out retrying";
                            terminate(process);
                            break;
                        }
                    } else if (type.equals("text") && event.has("part")) {
                        String text = member(event.getAsJsonObject("part"), "text");
                        if (reply.length() + text.length() <= 32000) reply.append(text);
                    } else if (type.contains("retry") || type.contains("error") || type.contains("status")) {
                        if (RATE_LIMIT.matcher(line).find()) {
                            limit = new Limit(reset(line), compact(message(event)));
                            onLimit.accept(limit);
                        } else if (type.contains("error")) diagnostic = compact(message(event));
                    }
                }
            }
            int exit = process.waitFor();
            if (!reply.isEmpty() && exit == 0) return new Result(reply.toString(), null, null);
            if (limit != null) return new Result("", limit, null);
            return new Result("", null, diagnostic.isBlank() ? "OpenCode did not return an answer (exit " + exit + ")" : diagnostic);
        } catch (IOException e) {
            return new Result("", null, "OpenCode CLI: " + compact(e.getMessage()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result("", null, "OpenCode request cancelled");
        } catch (RuntimeException e) {
            return new Result("", null, "OpenCode protocol: " + compact(e.getMessage()));
        } finally {
            if (process != null && process.isAlive()) terminate(process);
            if (active == process) active = null;
        }
    }

    private static boolean standalone(String exe) {
        try {
            Process p = new ProcessBuilder(exe, "--version").redirectErrorStream(true).start();
            if (!p.waitFor(8, TimeUnit.SECONDS)) { p.destroyForcibly(); return false; }
            return supportsStandalone(new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) { return false; }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
    }

    static boolean supportsStandalone(String version) {
        return version.matches("(?s).*\\bv?(?:[2-9]|[1-9][0-9]+)\\.\\d+\\.\\d+.*");
    }

    private static String executable() {
        String override = System.getenv("IRIDIUM_OPENCODE");
        if (override != null && !override.isBlank()) return override;
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            Path desktop = Path.of(local, "Programs", "ai.opencode.desktop", "resources", "opencode-cli.exe");
            if (Files.isRegularFile(desktop)) return desktop.toString();
        }
        return "opencode";
    }

    public static void close() { var p = active; if (p != null) terminate(p); }
    private static void terminate(Process p) { p.descendants().forEach(ProcessHandle::destroy); p.destroy(); }

    private static String member(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : "";
    }

    private static String message(JsonObject event) {
        if (event.has("error") && event.get("error").isJsonObject()) {
            var error = event.getAsJsonObject("error");
            if (error.has("data") && error.get("data").isJsonObject()) {
                String data = member(error.getAsJsonObject("data"), "message");
                if (!data.isBlank()) return data;
            }
            String errorMessage = member(error, "message");
            if (!errorMessage.isBlank()) return errorMessage;
        }
        String direct = member(event, "message");
        return direct.isBlank() ? "OpenCode request failed" : direct;
    }

    private static String compact(String line) {
        if (line == null) return "";
        line = line.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").strip();
        return line.length() > 350 ? line.substring(0, 350) + "…" : line;
    }

    static Instant reset(String line) {
        try {
            JsonElement event = JsonParser.parseString(line);
            Instant received = Instant.now();
            if (event.isJsonObject()) {
                String timestamp = member(event.getAsJsonObject(), "timestamp");
                if (timestamp.matches("\\d{13}")) received = Instant.ofEpochMilli(Long.parseLong(timestamp));
            }
            Instant fromJson = findReset(event, received, 0);
            if (fromJson != null) return fromJson;
        } catch (RuntimeException ignored) { }
        var retry = RETRY_SECONDS.matcher(line);
        if (retry.find()) {
            try { return Instant.now().plusSeconds(Long.parseLong(retry.group(1))); }
            catch (RuntimeException ignored) { }
        }
        return null;
    }

    private static Instant findReset(JsonElement value, Instant received, int depth) {
        if (depth > 7 || !value.isJsonObject()) return null;
        for (var entry : value.getAsJsonObject().entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            var item = entry.getValue();
            if (item.isJsonPrimitive()) {
                try {
                    if (key.equals("retryafterms") || key.equals("retry_after_ms")) {
                        return received.plusMillis(Long.parseLong(item.getAsString()));
                    }
                    if (key.equals("retry-after") || key.equals("retryafter")) {
                        String raw = item.getAsString();
                        if (raw.matches("\\d+")) return received.plusSeconds(Long.parseLong(raw));
                        return ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                    }
                    if (List.of("next", "retryat", "resetat", "x-ratelimit-reset", "rate-limit-reset").contains(key)) {
                        String raw = item.getAsString();
                        if (raw.matches("\\d{9,15}")) {
                            long timestamp = Long.parseLong(raw);
                            return timestamp < 10_000_000_000L ? Instant.ofEpochSecond(timestamp) : Instant.ofEpochMilli(timestamp);
                        }
                        return Instant.parse(raw);
                    }
                } catch (RuntimeException ignored) { }
            } else {
                Instant nested = findReset(item, received, depth + 1);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}
