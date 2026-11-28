package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.FriendsManager;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.util.renderer.Render3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import dev.darkvisuals.client.util.perf.Perf;

public class Trails extends Module implements ThemeManager.ThemeChangeListener {

    private final NumberSetting length = new NumberSetting("setting.trails.length", 20, 5, 200, 1);
    private final BooleanSetting showFriends = new BooleanSetting("setting.showFriends", true);

    private record TrailPoint(Vec3 pos, long timeMs) {}

    private static final long DEFAULT_LIFETIME_MS = 500L;

    private final ThemeManager themeManager;
    private final Map<Player, Deque<TrailPoint>> trails = new IdentityHashMap<>();

    public Trails() {
        super("Trails", Category.Render, I18n.get("module.trails.description"));
        getSettings().add(length);
        getSettings().add(showFriends);
        this.themeManager = ThemeManager.getInstance();
        themeManager.addThemeChangeListener(this);
    }

    public BooleanSetting getShowFriends() {
        return showFriends;
    }

    @Override
    public void onThemeChanged(ThemeManager.Theme theme) { }

    @EventHandler
    public void onRender3D(EventRender3D.Game e) {
        if (fullNullCheck()) return;
        try (var __ = Perf.scopeCpu("Trails.onRender3D")) {
            float tickDelta = Render3D.getTickDelta();

            Color accent = ThemeManager.getInstance().getCurrentTheme().getAccentColor();
            Color base = ThemeManager.getInstance().getCurrentTheme().getBackgroundColor();
            int maxPoints = length.getValue().intValue();
            float edgeWidth = Math.max(0.5f, Math.min(6.0f, 0.5f * 0.4f));

            long now = System.currentTimeMillis();

            trails.keySet().removeIf(p -> p.isRemoved() || !mc.level.players().contains(p));

            for (Player p : mc.level.players()) {
                boolean isSelf = p == mc.player;

                if (isSelf) {

                    if (mc.options.getCameraType().isFirstPerson()) continue;
                } else {

                    if (!showFriends.getValue() || !FriendsManager.checkFriend(p.getGameProfile().name())) {
                        trails.remove(p);
                        continue;
                    }
                }

                Deque<TrailPoint> q = trails.computeIfAbsent(p, k -> new ArrayDeque<>());

                while (!q.isEmpty() && now - q.peekFirst().timeMs > DEFAULT_LIFETIME_MS) q.removeFirst();

                double h = p.getEyeHeight(p.getPose());
                Vec3 origin = p.getPosition(tickDelta);
                Vec3 originTop = origin.add(0.0, h, 0.0);

                if (q.isEmpty() || q.getLast().pos.distanceToSqr(origin) > 0.0001) {
                    q.addLast(new TrailPoint(origin, now));
                    while (q.size() > maxPoints) q.removeFirst();
                }

                if (q.size() >= 2) {
                    List<TrailPoint> list = new ArrayList<>(q);
                    int sz = list.size();

                    for (int i = 0; i < sz - 1; i++) {
                        TrailPoint a = list.get(i);
                        TrailPoint b = list.get(i + 1);

                        float tA = (float) i / (float) (sz - 1);
                        float tB = (float) (i + 1) / (float) (sz - 1);
                        Color ca = trailColor(accent, base, tA);
                        Color cb = trailColor(accent, base, tB);

                        addQuadVertical(a.pos, b.pos, originTop.subtract(origin), ca, cb);
                    }

                    for (int i = 0; i < sz - 1; i++) {
                        TrailPoint a = list.get(i);
                        TrailPoint b = list.get(i + 1);
                        float t = (float) i / (float) (sz - 1);
                        int rgba = trailColor(accent, base, t).getRGB();
                        Render3D.drawLine(a.pos, b.pos, rgba, edgeWidth);
                        Render3D.drawLine(a.pos.add(0, h, 0), b.pos.add(0, h, 0), rgba, edgeWidth);
                    }
                }
            }
        }
    }

    private static Color trailColor(Color accent, Color base, float t) {
        float fade = t * t;
        int r = (int) (base.getRed() + (accent.getRed() - base.getRed()) * fade);
        int g = (int) (base.getGreen() + (accent.getGreen() - base.getGreen()) * fade);
        int b = (int) (base.getBlue() + (accent.getBlue() - base.getBlue()) * fade);
        int a = (int) (60 + 165 * fade);
        return new Color(r, g, b, a);
    }

    private void addQuadVertical(Vec3 aBottom, Vec3 bBottom, Vec3 up, Color ca, Color cb) {
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 aB = aBottom.subtract(cam);
        Vec3 aT = aBottom.add(up).subtract(cam);
        Vec3 bB = bBottom.subtract(cam);
        Vec3 bT = bBottom.add(up).subtract(cam);

        var matrices = new com.mojang.blaze3d.vertex.PoseStack();
        var matrix = matrices.last().pose();
        Render3D.Vertex[] vertices = {
                new Render3D.Vertex(matrix, (float) aB.x, (float) aB.y, (float) aB.z, ca.getRGB()),
                new Render3D.Vertex(matrix, (float) aT.x, (float) aT.y, (float) aT.z, ca.getRGB()),
                new Render3D.Vertex(matrix, (float) bT.x, (float) bT.y, (float) bT.z, cb.getRGB()),
                new Render3D.Vertex(matrix, (float) bB.x, (float) bB.y, (float) bB.z, cb.getRGB())
        };
        Render3D.QUADS.add(new Render3D.VertexCollection(vertices));
    }

    @Override
    public void onDisable() {
        trails.clear();
        super.onDisable();
    }
}
