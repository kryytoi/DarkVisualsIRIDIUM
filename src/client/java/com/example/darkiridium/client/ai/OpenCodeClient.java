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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class OpenCodeClient {
    public record Limit(Instant reset, String message) {}
    public record Result(String text, Limit limit, String error) {}

    private static final Pattern RATE_LIMIT = Pattern.compile("(?i)(?<![0-9])429(?![0-9])|rate.?limit|quota exceeded|too many requests|usage limit");
    private static final Pattern RETRY_SECONDS = Pattern.compile("(?i)(?:retry[- ]after|retry in|wait)\\s*[:=]?\\s*(\\d+)\\s*(seconds?|secs?|s)?");
    private static volatile Process active;

    private OpenCodeClient() {}

    public static CompletableFuture<Result> ask(String prompt, String model, Consumer<Limit> onLimit) {
        return CompletableFuture.supplyAsync(() -> run(prompt, model, onLimit));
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
            CompletableFuture.delayedExecutor(110, TimeUnit.SECONDS).execute(() -> { if (running.isAlive()) terminate(running); });
            try (var stdin = process.getOutputStream()) { stdin.write(prompt.getBytes(StandardCharsets.UTF_8)); }

            var reply = new StringBuilder();
            String diagnostic = "";
            Limit limit = null;
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line=reader.readLine()) != null;) {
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
                    if (type.equals("text") && event.has("part")) {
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

    public static void close() { var p=active; if (p != null) terminate(p); }
    private static void terminate(Process p) { p.descendants().forEach(ProcessHandle::destroy); p.destroy(); }

    private static String member(JsonObject object,String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : "";
    }
    private static String message(JsonObject event) {
        if (event.has("error") && event.get("error").isJsonObject()) {
            var error = event.getAsJsonObject("error");
            if (error.has("data") && error.get("data").isJsonObject()) {
                String data = member(error.getAsJsonObject("data"), "message");
                if (!data.isBlank()) return data;
            }
            String errorMessage = member(error,"message");
            if (!errorMessage.isBlank()) return errorMessage;
        }
        String direct = member(event,"message");
        return direct.isBlank() ? "OpenCode request failed" : direct;
    }

    private static String compact(String line) {
        if (line == null) return "";
        line = line.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").strip();
        return line.length() > 350 ? line.substring(0,350) + "…" : line;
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
                    if (List.of("next","retryat","resetat","x-ratelimit-reset","rate-limit-reset").contains(key)) {
                        String raw = item.getAsString();
                        if (raw.matches("\\d{9,15}")) {
                            long timestamp = Long.parseLong(raw);
                            return timestamp < 10_000_000_000L ? Instant.ofEpochSecond(timestamp) : Instant.ofEpochMilli(timestamp);
                        }
                        return Instant.parse(raw);
                    }
                } catch (RuntimeException ignored) { }
            } else {
                Instant nested = findReset(item,received,depth+1);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}
