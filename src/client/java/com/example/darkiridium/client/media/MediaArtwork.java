package com.example.darkiridium.client.media;

import com.example.darkiridium.Darkiridium;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** File decoding happens on a worker; texture upload is queued on the game thread. */
public final class MediaArtwork {
    private static final Identifier ID=Darkiridium.id("windows_media_cover");
    private static volatile boolean pending;
    private static String loaded="";
    private static Identifier current;
    private static long generation;
    private MediaArtwork() {}
    public static Identifier get(NowPlayingBridge.Snapshot snapshot) {
        if(snapshot==null || snapshot.thumbPath.isBlank()) { current=null; return null; }
        String key=snapshot.app+"|"+snapshot.title+"|"+snapshot.artist;
        if(!key.equals(loaded) && !pending) {
            pending=true;
            long request=++generation;
            CompletableFuture.runAsync(()-> {
                NativeImage decoded=null;
                try(var stream=Files.newInputStream(Path.of(snapshot.thumbPath))) { decoded=NativeImage.read(stream); }
                catch(Exception failure) { Darkiridium.LOGGER.debug("Could not decode media cover",failure); }
                NativeImage image=decoded;
                Minecraft.getInstance().execute(()-> {
                    if(request!=generation) { if(image!=null) image.close(); return; }
                    Minecraft.getInstance().getTextureManager().release(ID);
                    current=null; loaded=key; pending=false;
                    if(image!=null) {
                        Minecraft.getInstance().getTextureManager().register(ID,new DynamicTexture(()->"Windows media cover",image));
                        current=ID;
                    }
                });
            });
        }
        return key.equals(loaded)?current:null;
    }
    public static void close() {
        generation++; pending=false; current=null;
        Minecraft.getInstance().getTextureManager().release(ID);
    }
}
