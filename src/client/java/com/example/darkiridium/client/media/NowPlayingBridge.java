package com.example.darkiridium.client.media;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class NowPlayingBridge {

    private NowPlayingBridge() {}

    public static final class Snapshot {
        public final String title;
        public final String artist;
        public final String app;
        public final boolean playing;
        public final String thumbPath;
        public final String iconPath;

        public final long positionSec;

        public final long durationSec;

        /** Позиция трека на момент чтения, -1 если плеер не сообщает таймлайн. */
        public final long positionMs;

        /** Длительность трека в миллисекундах, -1 если она неизвестна. */
        public final long durationMs;
        public final double playbackRate;
        public final long updatedAtMs;
        private final long positionReadAtMs;
        private final long reportedPositionMs;
        private final long timelineUpdatedAtMs;

        Snapshot(String title, String artist, String app, boolean playing,
                 String thumbPath, String iconPath, long positionMs, long durationMs, double playbackRate,
                 long positionReadAtMs, long receivedAtMs, long reportedPositionMs, long timelineUpdatedAtMs) {
            this.title = title;
            this.artist = artist;
            this.app = app;
            this.playing = playing;
            this.thumbPath = thumbPath;
            this.iconPath = iconPath;
            this.positionSec = positionMs < 0 ? -1 : positionMs / 1000L;
            this.durationSec = durationMs <= 0 ? -1 : Math.round(durationMs / 1000.0);
            this.positionMs = positionMs;
            this.durationMs = durationMs;
            this.playbackRate = playbackRate;
            this.positionReadAtMs = positionReadAtMs;
            this.updatedAtMs = receivedAtMs;
            this.reportedPositionMs = reportedPositionMs;
            this.timelineUpdatedAtMs = timelineUpdatedAtMs;
        }

        public boolean hasTrack() {
            return title != null && !title.isEmpty();
        }

        /** Сглаженная позиция в миллисекундах: интерполируем реальным временем между обновлениями плеера. */
        public long smoothedPositionMs() {
            return smoothedPositionMs(System.currentTimeMillis());
        }

        long smoothedPositionMs(long nowMs) {
            if (positionMs < 0) return -1;
            long pos = positionMs;
            if (playing) {
                pos += Math.round(Math.max(0L, nowMs - positionReadAtMs) * playbackRate);
            }
            if (durationMs > 0 && pos > durationMs) pos = durationMs;
            return Math.max(0L, pos);
        }

        public long smoothedPositionSec() {
            long ms = smoothedPositionMs();
            return ms < 0 ? -1L : ms / 1000L;
        }
    }

    private static final String SCRIPT = String.join("\n",
            "param([string]$MediaDirectory)",
            "$ErrorActionPreference = 'SilentlyContinue'",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "[Console]::InputEncoding = [System.Text.Encoding]::UTF8",
            "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
            "Add-Type -AssemblyName System.Drawing",
            "",
            "$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {",
            "    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'",
            "})[0]",
            "function Await($WinRtTask, $ResultType, $TimeoutMs) {",
            "    $asTask = $asTaskGeneric.MakeGenericMethod($ResultType)",
            "    $netTask = $asTask.Invoke($null, @($WinRtTask))",
            "    if ($null -eq $TimeoutMs) { $TimeoutMs = 4000 }",
            "    if (-not $netTask.Wait([int]$TimeoutMs)) {",
            "        try { $WinRtTask.Cancel() } catch {}",
            "        throw 'Превышено время ожидания медиа'",
            "    }",
            "    return $netTask.Result",
            "}",
            "",
            "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null",
            "[Windows.Storage.Streams.DataReader,Windows.Storage.Streams,ContentType=WindowsRuntime] | Out-Null",
            "",
            "$tempDir = $MediaDirectory",
            "New-Item -ItemType Directory -Force -Path $tempDir | Out-Null",
            "$cmdPath = Join-Path $tempDir 'cmd.txt'",
            "$lastIconApp = ''",
            "$lastThumbKey = ''",
            "$readMs = -1",
            "$mgr = $null",
            "$parentPid = 0",
            "try { $parentPid = [int](Get-CimInstance Win32_Process -Filter \"ProcessId=$PID\").ParentProcessId } catch {}",
            "$guardCounter = 0",
            "",
            "while ($true) {",
            "    # Если игра закрылась/упала — не остаёмся сиротой в системе.",
            "    $guardCounter++",
            "    if ($parentPid -gt 0 -and ($guardCounter % 20) -eq 0) {",
            "        if ($null -eq (Get-Process -Id $parentPid -ErrorAction SilentlyContinue)) { break }",
            "    }",
            "    $readMs = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()",
            "    try {",
            "        if ($null -eq $mgr) {",
            "            $mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]) 20000",
            "        }",
            "        $session = $null",
            "        try {",
            "            # Сначала ищем реально играющую сессию (например, Яндекс Музыку),",
            "            # даже если «текущей» в Windows считается другое приложение.",
            "            foreach ($s in $mgr.GetSessions()) {",
            "                try {",
            "                    if ($s.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing') { $session = $s; break }",
            "                } catch {}",
            "            }",
            "        } catch {}",
            "        if ($null -eq $session) { $session = $mgr.GetCurrentSession() }",
            "        if ($null -eq $session) {",
            "            try { $all = $mgr.GetSessions(); if ($all.Count -gt 0) { $session = $all[0] } } catch {}",
            "        }",
            "        if ($session -ne $null) {",
            "            $props = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]) 4000",
            "            $playback = $session.GetPlaybackInfo()",
            "            $appId = $session.SourceAppUserModelId",
            "            $playing = $false",
            "            try { $playing = ($playback.PlaybackStatus.ToString() -eq 'Playing') } catch {}",
            "            $rate = 1.0",
            "            try { if ($null -ne $playback.PlaybackRate) { $rate = [double]$playback.PlaybackRate } } catch {}",
            "",
            "            $pos = -1",
            "            $dur = -1",
            "            $posms = -1",
            "            $durms = -1",
            "            $timelineMs = -1",
            "            try {",
            "                $tl = $session.GetTimelineProperties()",
            "                if ($tl -ne $null) {",
            "                    # Position — TimeSpan, StartTime/EndTime — DateTimeOffset: смешивать их нельзя.",
            "                    $posms = [long]$tl.Position.TotalMilliseconds",
            "                    $durms = [long]($tl.EndTime - $tl.StartTime).TotalMilliseconds",
            "                    $pos = [long]($posms / 1000)",
            "                    $dur = [long]($durms / 1000)",
            "                    $readMs = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()",
            "                    try { $timelineMs = ([DateTimeOffset]$tl.LastUpdatedTime).ToUnixTimeMilliseconds() } catch {}",
            "                }",
            "            } catch {}",
            "",
            "            $thumbPath = ''",
            "            $thumbFile = Join-Path $tempDir 'thumb.png'",
            "            $trackKey = [string]$appId + '|' + [string]$props.Title + '|' + [string]$props.Artist",
            "            if ($trackKey -eq $lastThumbKey -and (Test-Path $thumbFile)) {",
            "                $thumbPath = $thumbFile",
            "            } elseif ($props.Thumbnail -ne $null) {",
            "                try {",
            "                    $stream = Await ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])",
            "                    $reader = [Windows.Storage.Streams.DataReader]::new($stream)",
            "                    Await ($reader.LoadAsync([uint32]$stream.Size)) ([uint32]) | Out-Null",
            "                    $bytes = New-Object byte[] $stream.Size",
            "                    $reader.ReadBytes($bytes)",
            "                    $tmpThumb = Join-Path $tempDir 'thumb_tmp.png'",
            "                    [System.IO.File]::WriteAllBytes($tmpThumb, $bytes)",
            "                    Move-Item -Force $tmpThumb $thumbFile",
            "                    $thumbPath = $thumbFile",
            "                    $lastThumbKey = $trackKey",
            "                } catch {}",
            "            }",
            "",
            "            $iconPath = ''",
            "            $iconFile = Join-Path $tempDir 'icon.png'",
            "            if ($appId -eq $lastIconApp -and (Test-Path $iconFile)) {",
            "                $iconPath = $iconFile",
            "            } else {",
            "                try {",
            "                    $cand = @()",
            "                    $leaf = (($appId -split '!')[0] -split '\\\\')[-1] -replace '\\.exe$',''",
            "                    if ($leaf) { $cand += $leaf }",
            "                    $map = [ordered]@{ 'chrome'='chrome'; 'edge'='msedge'; 'spotify'='Spotify'; 'yandex'='YandexMusic'; 'firefox'='firefox'; 'opera'='opera'; 'vivaldi'='vivaldi'; 'brave'='brave'; 'vlc'='vlc'; 'aimp'='AIMP'; 'foobar'='foobar2000'; 'zune'='Music.UI'; 'winamp'='winamp' }",
            "                    foreach ($k in $map.Keys) { if ($appId -match $k) { $cand += $map[$k] } }",
            "                    $procPath = $null",
            "                    foreach ($n in $cand) {",
            "                        foreach ($p in @(Get-Process -Name $n -ErrorAction SilentlyContinue)) {",
            "                            try { if ($p.Path) { $procPath = $p.Path; break } } catch {}",
            "                        }",
            "                        if ($procPath) { break }",
            "                    }",
            "                    if ($procPath) {",
            "                        $ico = [System.Drawing.Icon]::ExtractAssociatedIcon($procPath)",
            "                        if ($ico -ne $null) {",
            "                            $tmpIco = Join-Path $tempDir 'icon_tmp.png'",
            "                            $ico.ToBitmap().Save($tmpIco, [System.Drawing.Imaging.ImageFormat]::Png)",
            "                            Move-Item -Force $tmpIco $iconFile",
            "                            $iconPath = $iconFile",
            "                            $lastIconApp = $appId",
            "                        }",
            "                    }",
            "                } catch {}",
            "            }",
            "",
            "            $obj = [PSCustomObject]@{",
            "                title = [string]$props.Title",
            "                artist = [string]$props.Artist",
            "                app = [string]$appId",
            "                playing = $playing",
            "                thumb = $thumbPath",
            "                icon = $iconPath",
            "                pos = $pos",
            "                dur = $dur",
            "                posms = $posms",
            "                durms = $durms",
            "                read = $readMs",
            "                timeline = $timelineMs",
            "                rate = $rate",
            "            }",
            "            $obj | ConvertTo-Json -Compress",
            "        } else {",
            "            '{}'",
            "        }",
            "    } catch {",
            "        '{}'",
            "    }",
            "    if (Test-Path $cmdPath) {",
            "        $cmd = ''",
            "        try { $request = Get-Content -LiteralPath $cmdPath -Raw -Encoding UTF8 | ConvertFrom-Json; $cmd = $request.command } catch {}",
            "        Remove-Item $cmdPath -Force -ErrorAction SilentlyContinue",
            "        try {",
            "            $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -eq $request.app } | Select-Object -First 1",
            "            if ($s -ne $null) {",
            "                if ($cmd -eq 'stop') { if (-not (Await ($s.TryStopAsync()) ([bool]))) { Await ($s.TryPauseAsync()) ([bool]) | Out-Null } }",
            "                if ($cmd -eq 'playpause') { Await ($s.TryTogglePlayPauseAsync()) ([bool]) | Out-Null }",
            "                if ($cmd -eq 'next') { Await ($s.TrySkipNextAsync()) ([bool]) | Out-Null }",
            "                if ($cmd -eq 'prev') { Await ($s.TrySkipPreviousAsync()) ([bool]) | Out-Null }",
            "            }",
            "        } catch {}",
            "    }",
            "    Start-Sleep -Milliseconds 300",
            "}"
    );

    private static final long STALE_TIMEOUT_MS = 5000L;

    private static volatile Snapshot latest = null;
    private static volatile boolean started = false;
    private static volatile Process process;

    private static volatile boolean stopping;
    private static volatile long nextStart;
    private static final Path TEMP_DIR = Path.of(System.getProperty("java.io.tmpdir"),
            "darkiridium-nowplaying-"+ProcessHandle.current().pid());

    public static synchronized void ensureStarted() {
        if(stopping || started || System.currentTimeMillis()<nextStart ||
                !System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")) return;
        started=true;
        Thread worker=new Thread(()-> {
            while(!stopping) {
                try {
                    Files.createDirectories(TEMP_DIR);
                    Path script=TEMP_DIR.resolve("nowplaying.ps1");
                    Files.writeString(script,"\uFEFF"+SCRIPT,StandardCharsets.UTF_8);
                    ProcessBuilder builder=new ProcessBuilder("powershell.exe","-NoProfile","-ExecutionPolicy","Bypass",
                            "-WindowStyle","Hidden","-File",script.toString(),"-MediaDirectory",TEMP_DIR.toString());
                    builder.redirectErrorStream(true);
                    process=builder.start();
                    if(stopping) { process.destroyForcibly(); break; }
                    readLoop();
                    process.waitFor();
                } catch(IOException failure) {
                    com.example.darkiridium.Darkiridium.LOGGER.debug("Windows media bridge unavailable",failure);
                } catch(InterruptedException interrupted) { Thread.currentThread().interrupt(); break; }
                if(stopping) break;
                try { Thread.sleep(5000); } catch(InterruptedException interrupted) { break; }
            }
            started=false;
            nextStart=System.currentTimeMillis()+5000;
        },"darkiridium-windows-media");
        worker.setDaemon(true); worker.start();
    }

    private static void readLoop() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                parseLine(line);
            }
        } catch (Throwable ignored) {

        }
    }

    private static void parseLine(String line) {
        try {
            if (line == null || !line.stripLeading().startsWith("{")) return;
            JsonObject obj = JsonParser.parseString(line).getAsJsonObject();
            Snapshot parsed = parseSnapshot(obj, latest, System.currentTimeMillis());
            // Пустой ответ моста (нет сессии или временный сбой WinRT) не должен
            // мгновенно гасить HUD — просто ждём следующего валидного чтения.
            latest = parsed.hasTrack() ? parsed : null;
        } catch (Throwable ignored) {

        }
    }

    static Snapshot parseSnapshot(JsonObject obj, Snapshot previous, long receivedAtMs) {
        String title = mediaText(stringValue(obj, "title"));
        String artist = mediaText(stringValue(obj, "artist"));
        String app = mediaText(stringValue(obj, "app"));
        boolean playing = obj.has("playing") && !obj.get("playing").isJsonNull() && obj.get("playing").getAsBoolean();
        long rawPosition = longValue(obj, "posms", -1L);
        long duration = longValue(obj, "durms", -1L);
        long positionSec = longValue(obj, "pos", -1L);
        long durationSec = longValue(obj, "dur", -1L);
        if (rawPosition < 0 && positionSec >= 0) rawPosition = positionSec * 1000L;
        if (duration <= 0 && durationSec > 0) duration = durationSec * 1000L;
        long readAtMs = longValue(obj, "read", receivedAtMs);
        if (readAtMs <= 0 || readAtMs > receivedAtMs) readAtMs = receivedAtMs;
        long timelineMs = longValue(obj, "timeline", -1L);
        if (timelineMs <= 0 || timelineMs > readAtMs + 1000L) timelineMs = -1L;
        double rate = obj.has("rate") && !obj.get("rate").isJsonNull() ? obj.get("rate").getAsDouble() : 1.0;
        if (!Double.isFinite(rate) || rate <= 0 || rate > 16) rate = 1.0;

        boolean sameTrack = previous != null && title.equalsIgnoreCase(previous.title)
                && artist.equalsIgnoreCase(previous.artist) && app.equalsIgnoreCase(previous.app);
        long predicted = sameTrack ? previous.smoothedPositionMs(readAtMs) : -1L;
        boolean newReport = !sameTrack || rawPosition != previous.reportedPositionMs
                || timelineMs != previous.timelineUpdatedAtMs;
        boolean playbackChanged = sameTrack && playing != previous.playing;
        long position;
        if (rawPosition < 0) {
            position = predicted;
        } else if (sameTrack && predicted >= 0 && (!newReport
                || playbackChanged && rawPosition == previous.reportedPositionMs)) {
            // Повторное чтение старого таймлайна не откатывает часы. На паузе фиксируем прогноз.
            position = predicted;
        } else {
            position = rawPosition;
            if (playing && timelineMs > 0) position += Math.round(Math.max(0L, readAtMs - timelineMs) * rate);
            if (sameTrack && predicted >= 0 && playing && previous.playing
                    && rawPosition >= previous.reportedPositionMs && Math.abs(position - predicted) < 750L) {
                long maxBack = Math.min(100L, Math.max(0L, readAtMs - previous.positionReadAtMs));
                position = predicted + Math.max(-maxBack, Math.min(100L, position - predicted));
            }
            if (!sameTrack && previous != null && app.equalsIgnoreCase(previous.app) && timelineMs > 0
                    && timelineMs == previous.timelineUpdatedAtMs && rawPosition == previous.reportedPositionMs) {
                // Название нового трека иногда приходит раньше его таймлайна.
                position = 0L;
            }
        }
        if (duration <= 0 && sameTrack) duration = previous.durationMs;
        if (duration > 0 && position > duration) position = duration;
        return new Snapshot(title, artist, app, playing, stringValue(obj, "thumb"), stringValue(obj, "icon"),
                position, duration, rate, readAtMs, receivedAtMs, rawPosition, timelineMs);
    }

    private static String mediaText(String value) {
        return value.replaceAll("\\p{Cc}", " ").replaceAll("\\s+", " ").strip();
    }

    private static String stringValue(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : "";
    }

    private static long longValue(JsonObject object, String key, long fallback) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsLong() : fallback;
    }

    public static synchronized void shutdown() {
        stopping=true;
        if(process!=null) process.destroyForcibly();
        latest=null;
    }

    public static void sendCommand(String command) {
        Snapshot session=getCurrent();
        if(stopping || !started || session==null || !java.util.Set.of("next","prev","stop","playpause").contains(command)) return;
        JsonObject request=new JsonObject();
        request.addProperty("command",command); request.addProperty("app",session.app);
        try {
            Path pending=TEMP_DIR.resolve("cmd.pending");
            Files.writeString(pending,request.toString(),StandardCharsets.UTF_8);
            Files.move(pending,TEMP_DIR.resolve("cmd.txt"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException failure) { com.example.darkiridium.Darkiridium.LOGGER.debug("Media command failed",failure); }
    }

    public static void optimisticTogglePlaying() {
        Snapshot s = latest;
        if (s == null) return;
        long now = System.currentTimeMillis();
        latest = new Snapshot(s.title, s.artist, s.app, !s.playing,
                s.thumbPath, s.iconPath, s.smoothedPositionMs(now), s.durationMs, s.playbackRate,
                now, s.updatedAtMs, s.reportedPositionMs, s.timelineUpdatedAtMs);
    }

    public static Snapshot getCurrent() {
        Snapshot snap = latest;
        if (snap == null) return null;
        if (System.currentTimeMillis() - snap.updatedAtMs > STALE_TIMEOUT_MS) return null;
        if (!snap.hasTrack()) return null;
        return snap;
    }

}
