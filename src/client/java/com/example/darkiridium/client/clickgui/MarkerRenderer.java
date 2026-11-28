package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.ui.IridiumUi;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;

public final class MarkerRenderer {
    private MarkerRenderer() {}
    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Darkiridium.id("markers"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null || client.screen != null) return;
            String world = MarkerWorld.current(client);
            if (world == null) return;
            var camera = client.gameRenderer.getMainCamera();
            if (!camera.isInitialized()) return;
            var position = camera.position();
            ClickGuiManager.get().markers().stream()
                    .filter(marker -> marker.visible() && marker.belongsTo(world, MarkerWorld.dimension(client)))
                    .sorted(Comparator.comparingDouble(marker -> point(marker).distanceToSqr(position))).limit(32)
                    .forEach(marker -> {
                        var target = point(marker);
                        double distance = target.distanceTo(position);
                        if (distance > 2048 || target.subtract(position).toVector3f().dot(camera.forwardVector()) <= 0.05f) return;
                        var projected = client.gameRenderer.projectPointToScreen(target);
                        if (!Double.isFinite(projected.x) || !Double.isFinite(projected.y)
                                || Math.abs(projected.x) > 0.95 || Math.abs(projected.y) > 0.90) return;
                        float x = (float) ((projected.x + 1) * graphics.guiWidth() / 2);
                        float y = (float) ((1 - projected.y) * graphics.guiHeight() / 2);
                        var label = IridiumUi.text(marker.name() + " · " + Math.round(distance) + " m");
                        float scale = 0.75f;
                        float textWidth = IridiumUi.bounds(label).width() * scale;
                        x = Math.clamp(x, textWidth / 2 + 8, graphics.guiWidth() - textWidth / 2 - 8);
                        graphics.fill(Math.round(x - 3), Math.round(y - 3), Math.round(x + 3), Math.round(y + 3), marker.color());
                        IridiumUi.surface(graphics, Math.round(x - textWidth / 2 - 6), Math.round(y + 7),
                                Math.round(textWidth + 12), 16, 0xDA101016);
                        IridiumUi.centered(graphics, label, x, y + 11, scale, IridiumUi.TEXT);
                    });
        });
    }
    private static Vec3 point(WorldMarker marker) { return new Vec3(marker.x() + 0.5, marker.y() + 1, marker.z() + 0.5); }
}
