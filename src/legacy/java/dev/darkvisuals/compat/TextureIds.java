package dev.darkvisuals.compat;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.*;

/** Compatibility handles only; these are never OpenGL texture IDs. */
public final class TextureIds {
    private static final Map<Integer,GpuTextureView> VIEWS=new HashMap<>();
    public static int id(GpuTextureView view) {
        if(view==null) return 0;
        for(var entry:VIEWS.entrySet()) if(entry.getValue()==view) return entry.getKey();
        int id=VIEWS.size()+1; VIEWS.put(id,view); return id;
    }
    public static GpuTextureView view(int id) { return VIEWS.get(id); }
    public static void clear() { VIEWS.clear(); }
}
