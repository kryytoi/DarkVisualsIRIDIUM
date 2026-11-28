package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.events.impl.EventKey;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.GraffityManager;
import dev.darkvisuals.client.ui.graffity.GraffityEditorScreen;
import dev.darkvisuals.client.ui.graffity.GraffityWheelScreen;
import dev.darkvisuals.client.util.perf.Perf;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.api.Bind;
import dev.darkvisuals.modules.settings.impl.BindSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class Graffity extends Module {

    public static final class Decal {
        public final Vec3 pos;
        public final Direction side;
        public final Identifier texture;
        public final long placedAt;

        public Decal(Vec3 pos, Direction side, Identifier texture) {
            this.pos = pos;
            this.side = side;
            this.texture = texture;
            this.placedAt = System.currentTimeMillis();
        }

        public boolean isExpired(long ttlMillis) {
            return System.currentTimeMillis() - placedAt > ttlMillis;
        }
    }

    private final List<Decal> decals = new ArrayList<>();

    private static final long TTL_MILLIS = TimeUnit.MINUTES.toMillis(20);

    private final BindSetting editorBind = new BindSetting("Graffity editor bind", new Bind(GLFW.GLFW_KEY_H, false));
    private final BindSetting wheelBind = new BindSetting("Бинды круга", new Bind(GLFW.GLFW_KEY_G, false));

    private final NumberSetting size = new NumberSetting("Размер", 2.0f, 0.5f, 8.0f, 0.25f);

    public Graffity() {
        super("Graffity", Category.Render, I18n.get("module.graffity.description"));
        getSettings().add(wheelBind);
        getSettings().add(editorBind);
        getSettings().add(size);
    }

    public BindSetting getWheelBind() {
        return wheelBind;
    }

    public BindSetting getEditorBind() {
        return editorBind;
    }

    public List<Decal> getDecals() {
        return decals;
    }

    @Override
    public void onDisable() {
        super.onDisable();

    }

    @EventHandler
    public void onKey(EventKey e) {
        if (fullNullCheck()) return;
        if (mc.screen != null) return;

        Bind bind = wheelBind.getValue();
        if (bind == null || bind.isEmpty() || bind.isMouse()) return;
        if (e.getKey() != bind.getKey()) return;
        if (e.getAction() != GLFW.GLFW_PRESS) return;

        if (GraffityManager.count() == 0) {
            if (mc.player != null) {
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.nullToEmpty(
                        "Нет граффити. Положи квадратные PNG в assets/darkvisuals/grafi/"), false);
            }
            return;
        }

        mc.setScreen(new GraffityWheelScreen(this));
    }

    @EventHandler
    public void onEditorKey(EventKey e) {
        if (fullNullCheck()) return;
        if (mc.screen != null) return;

        Bind eBind = editorBind.getValue();
        if (eBind == null || eBind.isEmpty() || eBind.isMouse()) return;
        if (e.getKey() != eBind.getKey()) return;
        if (e.getAction() != GLFW.GLFW_PRESS) return;

        mc.setScreen(new GraffityEditorScreen());
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;

        Perf.scopeCpu("graffity");

        synchronized (decals) {
            if (!decals.isEmpty()) {
                Iterator<Decal> it = decals.iterator();
                while (it.hasNext()) {
                    if (it.next().isExpired(TTL_MILLIS)) it.remove();
                }
            }

            if (decals.isEmpty()) return;

            float drawSize = size.getValue();
            Color white = new Color(255, 255, 255, 255);

            for (Decal d : decals) {
                Render3D.drawDecalTexture(e.getMatrices(), d.pos, d.side, drawSize, d.texture, white);
            }
        }
    }

    public void placeSelected(int index) {
        if (fullNullCheck()) return;

        Identifier tex = GraffityManager.getTexture(index);
        if (tex == null) return;

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            mc.player.displayClientMessage(Component.nullToEmpty("Наведись на блок, чтобы поставить граффити"), false);
            return;
        }

        Direction side = hit.getDirection();

        Vec3 pos = hit.getLocation();

        Vec3 offset = Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.02);
        pos = pos.add(offset);

        synchronized (decals) {
            decals.add(new Decal(pos, side, tex));
        }
    }

    public void clearAll() {
        synchronized (decals) {
            decals.clear();
        }
    }
}
