"""Port the existing Windows media bridge without editing the 1.21.4 project."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = Path('C:/Users/MrDarko/Desktop/DarkVS/DarkVS/src/main/java/dev/darkvisuals/client/util/media/NowPlayingBridge.java')
text = source.read_text(encoding='utf-8')
text = text.replace('package dev.darkvisuals.client.util.media;', 'package com.example.darkiridium.client.media;')
for line in ['import dev.darkvisuals.client.util.renderer.Render2D;','import net.fabricmc.loader.api.FabricLoader;',
             'import net.minecraft.client.texture.AbstractTexture;','import javax.imageio.ImageIO;',
             'import java.awt.image.BufferedImage;','import java.io.File;']:
    text = text.replace(line+'\n','')
start = text.index('    private static String cachedThumbPath')
end = text.index('    private static void readLoop()', start)
text = text[:start]+'''    private static volatile boolean stopping;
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
                    Files.writeString(script,"\\uFEFF"+SCRIPT,StandardCharsets.UTF_8);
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

''' + text[end:]
start = text.index('    private static void watchdogLoop()')
end = text.index('    public static void optimisticTogglePlaying()',start)
text = text[:start]+'''    public static synchronized void shutdown() {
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

''' + text[end:]
text = text[:text.index('    public static AbstractTexture getThumbTexture()')]+'}\n'
text = text.replace('private static Process process;', 'private static volatile Process process;')
text = text.replace('private static final String SCRIPT = String.join("\\n",',
                    'private static final String SCRIPT = String.join("\\n",\n            "param([string]$MediaDirectory)",')
text = text.replace("$tempDir = Join-Path $env:TEMP 'darkvisuals_nowplaying'", '$tempDir = $MediaDirectory')
text = text.replace("$cmd = (Get-Content $cmdPath -Raw).Trim()", '$request = Get-Content -LiteralPath $cmdPath -Raw -Encoding UTF8 | ConvertFrom-Json; $cmd = $request.command')
text = text.replace('$s = $mgr.GetCurrentSession()', "$s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -eq $request.app } | Select-Object -First 1")
text = text.replace('            "            if ($s -ne $null) {",',
                    '            "            if ($s -ne $null) {",\n            "                if ($cmd -eq \'stop\') { if (-not (Await ($s.TryStopAsync()) ([bool]))) { Await ($s.TryPauseAsync()) ([bool]) | Out-Null } }",')
text = text.replace("$trackKey = [string]$props.Title + '|' + [string]$props.Artist", "$trackKey = [string]$appId + '|' + [string]$props.Title + '|' + [string]$props.Artist")
text = text.replace('if (parsed.hasTrack()) latest = parsed;', 'latest = parsed.hasTrack() ? parsed : null;')
target = root/'src/client/java/com/example/darkiridium/client/media/NowPlayingBridge.java'
target.parent.mkdir(parents=True,exist_ok=True)
target.write_text(text,encoding='utf-8')
print(f'Ported Windows media bridge: {target}')
