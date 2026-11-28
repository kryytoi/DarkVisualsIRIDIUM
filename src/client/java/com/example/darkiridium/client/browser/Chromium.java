package com.example.darkiridium.client.browser;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public final class Chromium implements AutoCloseable {
    private static final Chromium INSTANCE = new Chromium();
    private static final Gson GSON = new Gson();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ExecutorService queue = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("Iridium Chromium").factory());
    private Process process;
    private String endpoint;
    private Tab lastCaptured;

    public record Frame(byte[] png, int width, int height) {}
    public static Chromium get() { return INSTANCE; }

    public CompletableFuture<Tab> open(String address) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                start();
                JsonObject target = request("/json/new?about%3Ablank", "PUT").getAsJsonObject();
                URI socket = URI.create(target.get("webSocketDebuggerUrl").getAsString());
                if (!"ws".equals(socket.getScheme()) || !"127.0.0.1".equals(socket.getHost()))
                    throw new IOException("Chromium returned a non-local endpoint");
                var tab = new Tab(target.get("id").getAsString(), socket);
                tab.navigate(address);
                return tab;
            } catch (Exception failure) { throw new CompletionException(failure); }
        }, queue);
    }

    private void start() throws Exception {
        if (process != null && process.isAlive() && endpoint != null) return;
        Path profile = FabricLoader.getInstance().getConfigDir().resolve("darkiridium/iridium-browser").toAbsolutePath();
        Files.createDirectories(profile);
        Path discovery = profile.resolve("DevToolsActivePort");
        Files.deleteIfExists(discovery);
        process = new ProcessBuilder(executable(), "--headless=new", "--remote-debugging-port=0",
                "--remote-debugging-address=127.0.0.1", "--user-data-dir=" + profile, "--disable-gpu",
                "--no-first-run", "--no-default-browser-check", "about:blank")
                .redirectError(ProcessBuilder.Redirect.DISCARD).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        for (int wait=0;wait<110;wait++) {
            if (Files.isRegularFile(discovery)) {
                List<String> info = Files.readAllLines(discovery);
                if (!info.isEmpty() && info.getFirst().matches("[0-9]+")) {
                    endpoint="http://127.0.0.1:"+Integer.parseInt(info.getFirst());
                    return;
                }
            }
            if (!process.isAlive()) break;
            Thread.sleep(100);
        }
        throw new IOException("Chromium did not expose its local session");
    }

    private JsonElement request(String path,String method) throws Exception {
        var req=HttpRequest.newBuilder(URI.create(endpoint+path)).timeout(Duration.ofSeconds(5))
                .method(method,HttpRequest.BodyPublishers.noBody()).build();
        var response=http.send(req,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200) throw new IOException("Chromium returned "+response.statusCode());
        return response.body().startsWith("{") || response.body().startsWith("[") ? JsonParser.parseString(response.body()) : JsonNull.INSTANCE;
    }

    private static String executable() throws IOException {
        String configured=System.getenv("IRIDIUM_CHROMIUM");
        if(configured!=null&&!configured.isBlank()) return configured;
        var paths=new java.util.ArrayList<Path>();
        for(String variable:List.of("LOCALAPPDATA","ProgramFiles","ProgramFiles(x86)")){
            String p=System.getenv(variable); if(p==null) continue;
            paths.add(Path.of(p,"Google","Chrome","Application","chrome.exe"));
            paths.add(Path.of(p,"Microsoft","Edge","Application","msedge.exe"));
        }
        for(String p:List.of("/usr/bin/chromium","/usr/bin/chromium-browser","/usr/bin/google-chrome",
                "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")) paths.add(Path.of(p));
        return paths.stream().filter(Files::isRegularFile).map(Path::toString).findFirst()
                .orElseThrow(()->new IOException("Chromium/Chrome/Edge was not found. Set IRIDIUM_CHROMIUM to its executable."));
    }

    public static String address(String input) {
        String text=input.strip();
        if (text.isEmpty() || text.equals("about:blank")) return "about:blank";
        if(text.matches("(?i)^[a-z][a-z0-9+.-]*://.*") || text.matches("(?i)^https?:.*")) {
            URI uri=URI.create(text);
            if (!List.of("http","https").contains(uri.getScheme().toLowerCase(Locale.ROOT)) || uri.getHost()==null)
                throw new IllegalArgumentException("Use an HTTP(S) address");
            return uri.toASCIIString();
        }
        if(text.matches("[^ /]+\\.[^ /]+.*") && !text.contains(" ")) return address("https://" + text);
        return "https://duckduckgo.com/?q="+URLEncoder.encode(text,StandardCharsets.UTF_8);
    }

    public final class Tab {
        private final String id;
        private final Wire wire=new Wire();
        private final WebSocket socket;
        private CompletableFuture<Void> sent=CompletableFuture.completedFuture(null);
        private volatile String url="about:blank", title="";
        private int lastWidth,lastHeight;

        private Tab(String id,URI uri) throws Exception {
            this.id=id;
            socket=http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(6)).buildAsync(uri,wire).get(7,TimeUnit.SECONDS);
            command("Page.enable",Map.of());
        }
        public String url(){return url;}
        public String title(){return title.isBlank()?url:title;}

        private synchronized CompletableFuture<JsonObject> command(String method,Map<String,?> params) {
            long rid=wire.serial.incrementAndGet();
            var reply=new CompletableFuture<JsonObject>();
            wire.pending.put(rid,reply);
            String payload=GSON.toJson(Map.of("id",rid,"method",method,"params",params));
            sent=sent.handle((v,f)->null).thenCompose(v->socket.sendText(payload,true)).thenAccept(v->{});
            sent.exceptionally(f->{ reply.completeExceptionally(f);return null; });
            reply.orTimeout(8,TimeUnit.SECONDS).whenComplete((v,f)->wire.pending.remove(rid));
            return reply;
        }

        public void navigate(String value) {
            String safe=address(value);
            command("Page.navigate",Map.of("url",safe));
            url=safe;
            title="";
        }

        public void back(int direction) {
            command("Page.getNavigationHistory",Map.of()).thenAccept(history->{
                var entries=history.getAsJsonArray("entries");
                int index=history.get("currentIndex").getAsInt()+direction;
                if (index>=0 && index<entries.size()) {
                    int entry=entries.get(index).getAsJsonObject().get("id").getAsInt();
                    command("Page.navigateToHistoryEntry",Map.of("entryId",entry));
                }
            }).exceptionally(e->null);
        }
        public void reload() { command("Page.reload",Map.of()); }
        public CompletableFuture<Frame> frame(int width,int height) {
            int w=Math.clamp(width,160,1100), h=Math.clamp(height,120,720);
            CompletableFuture<JsonObject> ready = CompletableFuture.completedFuture(null);
            if (lastCaptured != this) {
                lastCaptured = this;
                ready = command("Page.bringToFront",Map.of());
            }
            if (lastWidth!=w || lastHeight!=h) {
                lastWidth=w; lastHeight=h;
                ready=ready.thenCompose(v->command("Emulation.setDeviceMetricsOverride",Map.of("width",w,"height",h,"deviceScaleFactor",1,"mobile",false)));
            }
            return ready.thenCompose(v->command("Page.captureScreenshot",Map.of("format","png","fromSurface",true))).thenApply(data->{
                return new Frame(Base64.getDecoder().decode(data.get("data").getAsString()),w,h);
            }).whenComplete((frame,error)->{
                if (error!=null) { lastWidth=0; lastHeight=0; if (lastCaptured==this) lastCaptured=null; }
            });
        }
        public void currentAddress() {
            command("Page.getNavigationHistory", Map.of()).thenAccept(data->{
                var entry=data.getAsJsonArray("entries").get(data.get("currentIndex").getAsInt()).getAsJsonObject();
                url=entry.get("url").getAsString(); title=entry.get("title").getAsString();
            }).exceptionally(e->null);
        }
        public void mouse(String action,double x,double y,int button,int buttons,int count,double dx,double dy) {
            String name=switch(button){case 0->"left";case 1->"right";case 2->"middle";default->"none";};
            command("Input.dispatchMouseEvent",Map.of("type",action,"x",x,"y",y,"button",name,
                    "buttons",buttons,"clickCount",count,"deltaX",dx,"deltaY",dy));
        }
        public void key(String type,String key,String code,int virtualKey,int modifiers) {
            command("Input.dispatchKeyEvent",Map.of("type",type,"key",key,"code",code,
                    "windowsVirtualKeyCode",virtualKey,"modifiers",modifiers));
        }
        public void text(String text) { command("Input.insertText",Map.of("text",text)); }
        public void close() {
            socket.sendClose(WebSocket.NORMAL_CLOSURE,"");
            CompletableFuture.runAsync(()->{ try { request("/json/close/"+id,"GET"); } catch(Exception ignored){} },queue);
        }
    }

    private static final class Wire implements WebSocket.Listener {
        final AtomicLong serial=new AtomicLong();
        final Map<Long,CompletableFuture<JsonObject>> pending=new ConcurrentHashMap<>();
        private final StringBuilder buffer=new StringBuilder();
        @Override public void onOpen(WebSocket socket) { socket.request(1); }
        @Override public CompletionStage<?> onText(WebSocket socket,CharSequence data,boolean last) {
            buffer.append(data);
            if(last){
                try {
                    JsonObject event=JsonParser.parseString(buffer.toString()).getAsJsonObject();
                    if(event.has("id")){
                        var reply=pending.remove(event.get("id").getAsLong());
                        if(reply!=null) {
                            if(event.has("error")) reply.completeExceptionally(new IOException(event.get("error").toString()));
                            else reply.complete(event.getAsJsonObject("result"));
                        }
                    }
                } catch(RuntimeException ignored) { }
                finally { buffer.setLength(0); }
            }
            socket.request(1);
            return null;
        }
        @Override public void onError(WebSocket socket,Throwable failure){ pending.values().forEach(f->f.completeExceptionally(failure)); }
    }

    @Override public void close() {
        queue.shutdownNow();
        if(process!=null) { process.descendants().forEach(ProcessHandle::destroy); process.destroy(); }
    }
}
