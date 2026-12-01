package com.example.darkiridium.client.hud;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;
import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.clickgui.MarkerWorld;
import com.example.darkiridium.client.clickgui.WorldMarker;
import com.example.darkiridium.client.feature.FeatureBinds;
import com.example.darkiridium.client.media.MediaArtwork;
import com.example.darkiridium.client.media.NowPlayingBridge;
import com.example.darkiridium.client.mixin.CooldownInstanceAccessor;
import com.example.darkiridium.client.mixin.ItemCooldownsAccessor;
import com.example.darkiridium.client.render.GlassPipeline;
import com.example.darkiridium.client.ui.GuiMesh;
import com.example.darkiridium.client.ui.IridiumUi;
import com.example.darkiridium.client.ui.IridiumUi.Face;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public final class HudRenderer {
    public record Rect(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private enum Icon {
        ACTIVITY, SIGNAL, EFFECTS, PERSON, DIRECTION, KEYS, TIMER, BELL, TARGET,
        SHIELD, HEAD, BODY, LEGS, BOOTS, GRID, NOTE, PREVIOUS, STOP, NEXT;

        final Identifier texture = Darkiridium.id("textures/gui/hud/" + name().toLowerCase(Locale.ROOT) + ".png");
    }

    private record Notice(Component text, long time) {}
    private record Cooldown(ItemStack item, int remaining, int duration) {}
    private record Gear(EquipmentSlot slot, Icon icon) {}

    public static final HudFeature FEATURE = new HudFeature();
    private static final Map<HudFeature.Element, Rect> BOUNDS = new EnumMap<>(HudFeature.Element.class);
    private static final Map<String, Rect> MUSIC_BUTTONS = new LinkedHashMap<>();
    private static final Map<Rect, Component> ITEM_DETAILS = new LinkedHashMap<>();
    private static final Deque<Notice> NOTICES = new ArrayDeque<>();
    private static final List<Gear> ARMOR = List.of(new Gear(EquipmentSlot.HEAD, Icon.HEAD),
            new Gear(EquipmentSlot.CHEST, Icon.BODY), new Gear(EquipmentSlot.LEGS, Icon.LEGS),
            new Gear(EquipmentSlot.FEET, Icon.BOOTS));
    private static final List<String> MEDIA_COMMANDS = List.of("prev", "stop", "next");
    private static final List<Icon> MEDIA_ICONS = List.of(Icon.PREVIOUS, Icon.STOP, Icon.NEXT);
    private static final Minecraft MC = Minecraft.getInstance();

    private static final int DEFAULT_SURFACE = 0xFF1C1826;
    private static final int DEFAULT_RAISED = 0xFF282136;
    private static final int DEFAULT_DIVIDER = 0xFF443954;
    private static final int DEFAULT_TEXT = 0xFFF2EEFA;
    private static final int DEFAULT_SECONDARY = 0xFFB9AEC9;
    private static final int DEFAULT_VIOLET = 0xFFB397F5;
    private static final int SUCCESS = 0xFF9AC5A7;
    private static final int ERROR = 0xFFF2A1B7;

    private static final int INSET = 10;
    private static final int HEADER = 27;
    private static final int ROW = 18;
    private static final float BODY_SIZE = .92f;
    private static final float DETAIL_SIZE = .80f;
    private static float unit, baseUnit;
    private static int viewportWidth, viewportHeight;

    private HudRenderer() {}

    public static void notify(String message) { addNotice(IridiumUi.text(message)); }

    private static void addNotice(Component message) {
        NOTICES.addLast(new Notice(message, System.nanoTime()));
        while (NOTICES.size() > 4) NOTICES.removeFirst();
    }

    public static void register() {
        var manager = ClickGuiManager.get();
        manager.register(FEATURE);
        manager.onToggle((feature, enabled) -> addNotice(IridiumUi.tr(
                enabled ? "darkiridium.hud.enabled" : "darkiridium.hud.disabled", Component.translatable(feature.nameKey()))));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Darkiridium.id("hud"), (graphics, delta) -> {
            if (MC.player == null || MC.level == null || MC.options.hideGui || !FEATURE.isEnabled()) return;
            if (MC.screen != null && !(MC.screen instanceof ChatScreen)) return;
            render(graphics, delta.getGameTimeDeltaPartialTick(false), false);
        });
    }

    public static Map<HudFeature.Element, Rect> bounds() { return Map.copyOf(BOUNDS); }

    public static boolean replacesVanillaEffects() {
        if (!FEATURE.visible(HudFeature.Element.POTIONS) || MC.player == null) return false;
        if (MC.screen instanceof HudEditorScreen) return true;
        return FEATURE.isEnabled() && (MC.screen == null || MC.screen instanceof ChatScreen);
    }

    public static void render(GuiGraphics graphics, float partial, boolean editor) {
        BOUNDS.clear();
        MUSIC_BUTTONS.clear();
        ITEM_DETAILS.clear();
        viewportWidth = graphics.guiWidth();
        viewportHeight = graphics.guiHeight();
        baseUnit = (float) FEATURE.scale.number() * .90f * Math.min(1, viewportWidth / 600f);
        for (var element : HudFeature.Element.values()) {
            if (!FEATURE.visible(element)) continue;
            switch (element) {
                case WATERMARK -> watermark(graphics);
                case POTIONS -> potions(graphics, editor);
                case NEAR -> nearby(graphics, editor);
                case KEYBINDS -> keybinds(graphics, editor);
                case COOLDOWNS -> cooldowns(graphics, partial, editor);
                case NOTIFICATIONS -> notifications(graphics, editor);
                case TARGET -> target(graphics, editor);
                case ARMOR -> armor(graphics, editor);
                case MUSIC -> music(graphics, editor);
                case INVENTORY -> inventory(graphics, editor);
                case PEARL_CAM -> pearlCam(graphics, editor);
                case RADAR -> radar(graphics);
            }
        }
    }

    private static boolean isDefaultTheme() {
        return "iridium".equals(ClickGuiManager.get().theme().id());
    }

    private static int surfaceColor() {
        return isDefaultTheme() ? DEFAULT_SURFACE : ClickGuiManager.get().theme().surface();
    }

    private static int raisedColor() {
        if (isDefaultTheme()) return DEFAULT_RAISED;
        GuiTheme t = ClickGuiManager.get().theme();
        return GuiTheme.blend(t.surface(), t.text(), .08f);
    }

    private static int borderColor() {
        return isDefaultTheme() ? DEFAULT_DIVIDER : ClickGuiManager.get().theme().outline();
    }

    private static int textColor() {
        return isDefaultTheme() ? DEFAULT_TEXT : ClickGuiManager.get().theme().text();
    }

    private static int secondaryColor() {
        return isDefaultTheme() ? DEFAULT_SECONDARY : ClickGuiManager.get().theme().secondary();
    }

    private static int accent() {
        return isDefaultTheme() ? DEFAULT_VIOLET : ClickGuiManager.get().theme().accent();
    }

    private static Rect begin(GuiGraphics g, HudFeature.Element element, int width, int height) {
        unit = Math.min(baseUnit, Math.min(Math.max(1, viewportWidth - 8) / (float) width,
                Math.max(1, viewportHeight - 8) / (float) height));
        int w = Math.max(1, Math.round(width * unit)), h = Math.max(1, Math.round(height * unit));
        int x = 4 + (int) Math.round(FEATURE.x(element) * Math.max(0, viewportWidth - w - 8));
        int y = 4 + (int) Math.round(FEATURE.y(element) * Math.max(0, viewportHeight - h - 8));
        var rect = new Rect(x, y, w, h);
        BOUNDS.put(element, rect);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(unit, unit);
        float opacity = (float) FEATURE.opacity.number();
        boolean glass = ClickGuiManager.get().style() == GuiStyle.LIQUID_GLASS && GlassPipeline.available();
        int surface = surfaceColor();
        if (glass) {
            GlassPipeline.request(x, y, w, h, 7 * unit, opacity * .72f, IridiumUi.opacity(surface, .9f), 1, 1, 0, 1);
        }
        var mesh = new GuiMesh(g, -2, -2, width + 4, height + 4);
        if (!glass) mesh.roundedRect(0, 0, width, height, 7f, IridiumUi.opacity(surface, opacity));
        mesh.roundedOutline(0, 0, width, height, 7f, 1f, IridiumUi.opacity(borderColor(), Math.min(1f, opacity + .12f)));
        mesh.submit(g);
        return rect;
    }

    private static void pill(GuiGraphics g, float x, float y, float width, float height, float radius, int fill, int outline) {
        var mesh = new GuiMesh(g, Math.round(x) - 2, Math.round(y) - 2, Math.round(width) + 4, Math.round(height) + 4);
        if ((fill >>> 24) != 0) mesh.roundedRect(x, y, width, height, radius, fill);
        if ((outline >>> 24) != 0) mesh.roundedOutline(x, y, width, height, radius, 1f, outline);
        mesh.submit(g);
    }

    private static void icon(GuiGraphics g, Icon icon, int x, int y, int size, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, icon.texture, x, y, 0, 0,
                size, size, 128, 128, 128, 128, color);
    }

    private static void line(GuiGraphics g, String text, float x, float centerY, float size, int color, Face face) {
        var component = IridiumUi.text(text);
        float y = centerY - IridiumUi.bounds(component, face).height() * size / 2;
        IridiumUi.label(g, component, x, y, size, color, face);
    }

    private static float span(String text, float size, Face face) {
        return IridiumUi.bounds(IridiumUi.text(text), face).width() * size;
    }

    private static void centered(GuiGraphics g, String text, float centerX, float centerY, float size, int color) {
        line(g, text, centerX - span(text, size, Face.REGULAR) / 2, centerY, size, color, Face.REGULAR);
    }

    private static void right(GuiGraphics g, String text, int right, float centerY, float size, int color) {
        line(g, text, right - span(text, size, Face.REGULAR), centerY, size, color, Face.REGULAR);
    }

    private static String fit(String text, float space, float size, Face face) {
        if (span(text, size, face) <= space) return text;
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String candidate = text.substring(0, end).stripTrailing() + "…";
            if (span(candidate, size, face) <= space) return candidate;
        }
        return "";
    }

    private static void heading(GuiGraphics g, Icon glyph, String title, int width) {
        pill(g, INSET, 5, 16, 16, 4.5f, raisedColor(), IridiumUi.opacity(borderColor(), .7f));
        icon(g, glyph, INSET + 3, 8, 10, accent());
        line(g, fit(title, width - 44, BODY_SIZE, Face.BOLD), INSET + 22, 13f, BODY_SIZE, textColor(), Face.BOLD);
        g.fill(INSET, 24, width - INSET, 25, IridiumUi.opacity(borderColor(), .65f));
    }

    private static String label(HudFeature.Element element) { return IridiumUi.tr(element.label()).getString(); }

    private static void empty(GuiGraphics g, String key, int width) {
        line(g, fit(IridiumUi.tr(key).getString(), width - 2 * INSET, DETAIL_SIZE, Face.REGULAR), INSET,
                HEADER + ROW / 2f, DETAIL_SIZE, secondaryColor(), Face.REGULAR);
    }

    private static void bar(GuiGraphics g, int x, int y, int width, int height, double fraction, int color) {
        var mesh = new GuiMesh(g, x - 1, y - 1, width + 2, height + 2);
        float radius = height / 2f;
        mesh.roundedRect(x, y, width, height, radius, raisedColor());
        float fill = (float) (width * Math.clamp(fraction, 0, 1));
        if (fill >= 1f) mesh.roundedRect(x, y, Math.max(height, fill), height, radius, color);
        mesh.submit(g);
    }

    private static void watermark(GuiGraphics g) {
        var connection = MC.getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(MC.player.getUUID());
        String title = "Dark Iridium";
        String fps = MC.getFps() + " fps";
        int ping = info == null ? -1 : info.getLatency();
        String latency = ping < 0 ? "—" : ping + " ms";
        int pingColor = ping < 0 ? secondaryColor() : ping < 90 ? SUCCESS : ping < 180 ? accent() : ERROR;

        int fpsPillW = (int) Math.ceil(span(fps, DETAIL_SIZE, Face.REGULAR)) + 22;
        int pingPillW = (int) Math.ceil(span(latency, DETAIL_SIZE, Face.REGULAR)) + 22;
        int titleX = 28;
        int fpsX = (int) Math.ceil(titleX + span(title, BODY_SIZE, Face.BOLD)) + 10;
        int pingX = fpsX + fpsPillW + 5;
        int width = pingX + pingPillW + 8;

        begin(g, HudFeature.Element.WATERMARK, width, 28);
        pill(g, 7, 6, 16, 16, 4.5f, raisedColor(), IridiumUi.opacity(accent(), .45f));
        IridiumUi.logo(g, 9, 8, 12, accent());
        line(g, title, titleX, 14f, BODY_SIZE, textColor(), Face.BOLD);

        pill(g, fpsX, 6, fpsPillW, 16, 4.5f, raisedColor(), IridiumUi.opacity(borderColor(), .7f));
        icon(g, Icon.ACTIVITY, fpsX + 5, 9, 10, accent());
        line(g, fps, fpsX + 17, 14f, DETAIL_SIZE, textColor(), Face.REGULAR);

        pill(g, pingX, 6, pingPillW, 16, 4.5f, raisedColor(), IridiumUi.opacity(borderColor(), .7f));
        icon(g, Icon.SIGNAL, pingX + 5, 9, 10, pingColor);
        line(g, latency, pingX + 17, 14f, DETAIL_SIZE, textColor(), Face.REGULAR);
        g.pose().popMatrix();
    }

    private static void potions(GuiGraphics g, boolean editor) {
        var effects = MC.player.getActiveEffects().stream()
                .sorted(Comparator.comparingInt(MobEffectInstance::getDuration)).limit(12).toList();
        if (effects.isEmpty() && !editor) return;
        int width = 168;
        begin(g, HudFeature.Element.POTIONS, width, HEADER + Math.max(1, effects.size()) * ROW + 5);
        heading(g, Icon.EFFECTS, label(HudFeature.Element.POTIONS), width);
        if (effects.isEmpty()) empty(g, "darkiridium.hud.empty.potions", width);
        int y = HEADER + 9;
        for (var effect : effects) {
            String name = effect.getEffect().value().getDisplayName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            String time = effect.isInfiniteDuration() ? "∞" : HudMath.time((effect.getDuration() + 19) / 20);
            int pillW = (int) Math.ceil(span(time, DETAIL_SIZE, Face.REGULAR)) + 10;
            int pillX = width - INSET - pillW;
            boolean low = !effect.isInfiniteDuration() && effect.getDuration() < 200;
            pill(g, pillX, y - 6, pillW, 12, 3.5f, raisedColor(), IridiumUi.opacity(low ? ERROR : borderColor(), .75f));
            centered(g, time, pillX + pillW / 2f, y, DETAIL_SIZE, low ? ERROR : secondaryColor());
            float available = pillX - INSET - 6;
            line(g, fit(name, available, BODY_SIZE, Face.REGULAR), INSET, y, BODY_SIZE, textColor(), Face.REGULAR);
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void nearby(GuiGraphics g, boolean editor) {
        var players = MC.level.players().stream().filter(p -> p != MC.player && !p.isSpectator() && p.isAlive()
                        && HudMath.nearby(p.distanceToSqr(MC.player)))
                .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(MC.player))).limit(8).toList();
        if (players.isEmpty() && !editor) return;
        int width = 172;
        begin(g, HudFeature.Element.NEAR, width, HEADER + Math.max(1, players.size()) * ROW + 5);
        heading(g, Icon.PERSON, label(HudFeature.Element.NEAR), width);
        if (players.isEmpty()) empty(g, "darkiridium.hud.empty.near", width);
        int y = HEADER + 9;
        for (var player : players) {
            double dist = player.distanceTo(MC.player);
            String distance = Math.round(dist) + " m";
            int pillW = (int) Math.ceil(span(distance, DETAIL_SIZE, Face.REGULAR)) + 8;
            int pillX = width - 25 - pillW;
            pill(g, pillX, y - 6, pillW, 12, 3.5f, raisedColor(), IridiumUi.opacity(borderColor(), .65f));
            centered(g, distance, pillX + pillW / 2f, y, DETAIL_SIZE, dist <= 16 ? accent() : secondaryColor());
            line(g, fit(player.getName().getString(), pillX - INSET - 6, BODY_SIZE, Face.REGULAR),
                    INSET, y, BODY_SIZE, textColor(), Face.REGULAR);
            double angle = HudMath.bearing(player.getX() - MC.player.getX(), player.getZ() - MC.player.getZ(), MC.player.getYRot());
            g.pose().pushMatrix();
            g.pose().translate(width - 15, y);
            g.pose().rotate((float) angle);
            icon(g, Icon.DIRECTION, -5, -5, 10, dist <= 16 ? accent() : secondaryColor());
            g.pose().popMatrix();
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void keybinds(GuiGraphics g, boolean editor) {
        var active = ClickGuiManager.get().activeBinds().stream().limit(10).toList();
        if (active.isEmpty() && !editor) return;
        int width = 160;
        begin(g, HudFeature.Element.KEYBINDS, width, HEADER + Math.max(1, active.size()) * ROW + 6);
        heading(g, Icon.KEYS, label(HudFeature.Element.KEYBINDS), width);
        if (active.isEmpty()) empty(g, "darkiridium.hud.empty.keybinds", width);
        int y = HEADER + 9;
        for (var feature : active) {
            String key = fit(FeatureBinds.keyName(ClickGuiManager.get().bind(feature)).getString(), 46, DETAIL_SIZE, Face.REGULAR);
            String name = Component.translatable(feature.nameKey()).getString();
            int right = width - INSET, capsule = (int) Math.ceil(span(key, DETAIL_SIZE, Face.REGULAR)) + 10;
            pill(g, right - capsule, y - 6, capsule, 12, 3.5f, raisedColor(), IridiumUi.opacity(accent(), .45f));
            centered(g, key, right - capsule / 2f, y, DETAIL_SIZE, accent());
            line(g, fit(name, right - capsule - INSET - 6, BODY_SIZE, Face.REGULAR), INSET, y, BODY_SIZE, textColor(), Face.REGULAR);
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void cooldowns(GuiGraphics g, float partial, boolean editor) {
        var access = (ItemCooldownsAccessor) MC.player.getCooldowns();
        var cooldowns = new ArrayList<Cooldown>();
        access.darkiridium$cooldowns().forEach((group, data) -> {
            var timing = (CooldownInstanceAccessor) data;
            int remaining = timing.darkiridium$endTime() - access.darkiridium$tickCount();
            if (remaining <= 0) return;
            ItemStack representative = ItemStack.EMPTY;
            for (var stack : MC.player.getInventory().getNonEquipmentItems()) {
                if (!stack.isEmpty() && MC.player.getCooldowns().getCooldownGroup(stack).equals(group)) {
                    representative = stack;
                    break;
                }
            }
            if (representative.isEmpty()) {
                var type = BuiltInRegistries.ITEM.getOptional(group);
                if (type.isPresent()) representative = type.get().getDefaultInstance();
            }
            if (!representative.isEmpty()) cooldowns.add(new Cooldown(representative, remaining,
                    timing.darkiridium$endTime() - timing.darkiridium$startTime()));
        });
        cooldowns.sort(Comparator.comparingInt(Cooldown::remaining));
        if (cooldowns.isEmpty() && !editor) return;
        int width = 172;
        begin(g, HudFeature.Element.COOLDOWNS, width, HEADER + Math.max(1, Math.min(8, cooldowns.size())) * 24 + 4);
        heading(g, Icon.TIMER, label(HudFeature.Element.COOLDOWNS), width);
        if (cooldowns.isEmpty()) empty(g, "darkiridium.hud.empty.cooldowns", width);
        int y = HEADER + 9;
        for (var cooldown : cooldowns.stream().limit(8).toList()) {
            String seconds = String.format(Locale.ROOT, "%.1f s", Math.max(0, cooldown.remaining() - partial) / 20f);
            g.pose().pushMatrix();
            g.pose().translate(INSET, y - 6);
            g.pose().scale(.75f, .75f);
            g.renderItem(cooldown.item(), 0, 0);
            g.pose().popMatrix();

            float available = width - INSET * 2 - 16 - 8 - span(seconds, DETAIL_SIZE, Face.REGULAR);
            line(g, fit(cooldown.item().getHoverName().getString(), available, BODY_SIZE, Face.REGULAR),
                    INSET + 16, y, BODY_SIZE, textColor(), Face.REGULAR);
            right(g, seconds, width - INSET, y, DETAIL_SIZE, secondaryColor());
            bar(g, INSET, y + 8, width - 2 * INSET, 3, cooldown.remaining() / (double) Math.max(1, cooldown.duration()), accent());
            y += 24;
        }
        g.pose().popMatrix();
    }

    private static void notifications(GuiGraphics g, boolean editor) {
        long now = System.nanoTime();
        NOTICES.removeIf(notice -> now - notice.time() > 4_000_000_000L);
        if (NOTICES.isEmpty() && !editor) return;
        int width = 190, y = 13;
        begin(g, HudFeature.Element.NOTIFICATIONS, width, 8 + Math.max(1, NOTICES.size()) * ROW);
        pill(g, 5, 5, 2, 8 + Math.max(1, NOTICES.size()) * ROW - 10, 1f, accent(), 0);
        if (NOTICES.isEmpty()) {
            icon(g, Icon.BELL, INSET + 2, 7, 11, accent());
            line(g, label(HudFeature.Element.NOTIFICATIONS), INSET + 18, y, BODY_SIZE, secondaryColor(), Face.REGULAR);
        }
        for (var notice : NOTICES) {
            float alpha = Math.clamp((4_000_000_000L - (now - notice.time())) / 350_000_000f, 0, 1);
            icon(g, Icon.BELL, INSET + 2, y - 5, 11, IridiumUi.opacity(accent(), alpha));
            line(g, fit(notice.text().getString(), width - INSET - 26, BODY_SIZE, Face.REGULAR),
                    INSET + 18, y, BODY_SIZE, IridiumUi.opacity(textColor(), alpha), Face.REGULAR);
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void target(GuiGraphics g, boolean editor) {
        AbstractClientPlayer player = MC.crosshairPickEntity instanceof AbstractClientPlayer other && other.isAlive() ? other : null;
        if (player == null) {
            if (!editor) return;
            player = MC.player;
        }
        int width = 176;
        Rect rect = begin(g, HudFeature.Element.TARGET, width, 70);

        PlayerSkin skin = player.getSkin();
        if (skin == null && MC.getConnection() != null) {
            var info = MC.getConnection().getPlayerInfo(player.getUUID());
            if (info != null) skin = info.getSkin();
        }
        if (skin == null) skin = DefaultPlayerSkin.get(player.getGameProfile());
        pill(g, INSET, 6, 16, 16, 4f, raisedColor(), IridiumUi.opacity(borderColor(), .75f));
        PlayerFaceRenderer.draw(g, skin, INSET + 1, 7, 14, 0xFFFFFFFF);

        float hp = player.getHealth() + player.getAbsorptionAmount();
        float maxHp = Math.max(1, player.getMaxHealth());
        double hpRatio = Math.clamp(hp / maxHp, 0, 1);
        int hpColor = hpRatio > .6 ? SUCCESS : hpRatio > .3 ? accent() : ERROR;
        String health = String.format(Locale.ROOT, "%.1f / %.1f", hp, player.getMaxHealth());
        int hpPillW = (int) Math.ceil(span(health, DETAIL_SIZE, Face.REGULAR)) + 10;
        int hpPillX = width - INSET - hpPillW;
        pill(g, hpPillX, 7, hpPillW, 14, 4f, raisedColor(), IridiumUi.opacity(hpColor, .5f));
        centered(g, health, hpPillX + hpPillW / 2f, 14, DETAIL_SIZE, hpColor);

        line(g, fit(player.getName().getString(), hpPillX - INSET - 24, BODY_SIZE, Face.BOLD),
                INSET + 21, 14, BODY_SIZE, textColor(), Face.BOLD);

        bar(g, INSET, 28, width - 2 * INSET, 4, hpRatio, hpColor);
        g.fill(INSET, 37, width - INSET, 38, IridiumUi.opacity(borderColor(), .5f));

        int x = INSET;
        for (var gear : ARMOR) {
            var stack = player.getItemBySlot(gear.slot());
            itemCell(g, rect, stack, gear.icon(), x, 43, 18, 18, false, editor);
            x += 21;
        }
        itemCell(g, rect, player.getOffhandItem(), Icon.SHIELD, width - INSET - 40, 43, 18, 18, false, editor);
        itemCell(g, rect, player.getMainHandItem(), Icon.TARGET, width - INSET - 18, 43, 18, 18, false, editor);
        g.pose().popMatrix();
    }

    private static void armor(GuiGraphics g, boolean editor) {
        int width = 128;
        Rect rect = begin(g, HudFeature.Element.ARMOR, width, 63);
        heading(g, Icon.SHIELD, label(HudFeature.Element.ARMOR), width);
        int x = INSET;
        for (var gear : ARMOR) {
            var stack = MC.player.getItemBySlot(gear.slot());
            pill(g, x, 29, 24, 27, 4.5f, raisedColor(), IridiumUi.opacity(borderColor(), .7f));
            if (!stack.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(x + 6, 31);
                g.pose().scale(.75f, .75f);
                g.renderItem(stack, 0, 0);
                g.pose().popMatrix();
                rememberItem(rect, stack, x, 29, 24, 27, editor);
            } else {
                icon(g, gear.icon(), x + 7, 33, 10, IridiumUi.opacity(secondaryColor(), .45f));
            }
            int pct = stack.isEmpty() ? -1 : HudMath.durability(stack.getMaxDamage(), stack.getDamageValue());
            String durability = pct < 0 ? "—" : pct + "%";
            int color = pct < 0 ? secondaryColor() : pct >= 60 ? SUCCESS : pct >= 25 ? textColor() : ERROR;
            centered(g, durability, x + 12, 49, DETAIL_SIZE, color);
            x += 28;
        }
        g.pose().popMatrix();
    }

    private static void pearlCam(GuiGraphics g, boolean editor) {
        if (!PearlCam.available(MC) && !editor) return;
        begin(g, HudFeature.Element.PEARL_CAM, 176, 98);
        heading(g, Icon.TARGET, label(HudFeature.Element.PEARL_CAM), 176);
        PearlCam.draw(g, accent(), secondaryColor());
        g.pose().popMatrix();
    }

    private static void radar(GuiGraphics g) {
        int width = 104, height = 118;
        begin(g, HudFeature.Element.RADAR, width, height);
        heading(g, Icon.DIRECTION, label(HudFeature.Element.RADAR), width);
        float cx = width / 2f, cy = HEADER + (height - HEADER) / 2f;
        float radius = 38f;
        double range = 56.0;

        var mesh = new GuiMesh(g, 4, HEADER, width - 8, height - HEADER - 4);
        mesh.roundedRect(cx - radius - 2, cy - radius - 2, (radius + 2) * 2, (radius + 2) * 2, radius + 2, raisedColor());
        mesh.ring(cx, cy, radius, 1f, IridiumUi.opacity(borderColor(), .85f));
        mesh.ring(cx, cy, radius * .5f, .85f, IridiumUi.opacity(borderColor(), .45f));
        mesh.rect(cx - radius, cy - .4f, radius * 2, .8f, IridiumUi.opacity(borderColor(), .35f));
        mesh.rect(cx - .4f, cy - radius, .8f, radius * 2, IridiumUi.opacity(borderColor(), .35f));

        String world = MarkerWorld.current(MC);
        String dim = MarkerWorld.dimension(MC);
        float yaw = MC.player.getYRot();
        double px = MC.player.getX(), pz = MC.player.getZ();

        if (world != null) {
            for (WorldMarker marker : ClickGuiManager.get().markers()) {
                if (!marker.visible() || !marker.belongsTo(world, dim)) continue;
                var pt = HudMath.radarPoint(marker.x() + 0.5 - px, marker.z() + 0.5 - pz, yaw, range, radius - 2);
                int mc = marker.color() != 0 ? marker.color() : SUCCESS;
                mesh.disc(cx + pt.x(), cy + pt.y(), pt.clamped() ? 2.8f : 3.2f, mc);
            }
        }

        for (var other : MC.level.players()) {
            if (other == MC.player || other.isSpectator() || !other.isAlive()) continue;
            if (!HudMath.nearby(other.distanceToSqr(MC.player))) continue;
            var pt = HudMath.radarPoint(other.getX() - px, other.getZ() - pz, yaw, range, radius - 2);
            mesh.disc(cx + pt.x(), cy + pt.y(), 2.8f, ERROR);
        }

        // Player center chevron pointing forward (up).
        mesh.triangle(cx, cy - 3.6f, cx - 2.6f, cy + 2.6f, cx + 2.6f, cy + 2.6f,
                textColor(), textColor(), textColor());
        mesh.submit(g);
        g.pose().popMatrix();
    }

    private static void inventory(GuiGraphics g, boolean editor) {
        int width = 196;
        Rect rect = begin(g, HudFeature.Element.INVENTORY, width, 120);
        heading(g, Icon.GRID, label(HudFeature.Element.INVENTORY), width);
        for (int slot = 0; slot < 36; slot++) {
            int row = slot < 9 ? 3 : (slot - 9) / 9, col = slot % 9;
            int x = 9 + col * 20, y = 30 + row * 20 + (row == 3 ? 4 : 0);
            itemCell(g, rect, MC.player.getInventory().getItem(slot), null, x, y, 18, 18, row == 3, editor);
        }
        g.pose().popMatrix();
    }

    private static void itemCell(GuiGraphics g, Rect panel, ItemStack stack, Icon fallbackIcon, int x, int y,
                                 int width, int height, boolean quickAccess, boolean editor) {
        int border = quickAccess ? IridiumUi.opacity(accent(), .42f) : IridiumUi.opacity(borderColor(), .55f);
        pill(g, x, y, width, height, 3.5f, raisedColor(), border);
        if (stack.isEmpty()) {
            if (fallbackIcon != null) {
                icon(g, fallbackIcon, x + (width - 10) / 2, y + (height - 10) / 2, 10,
                        IridiumUi.opacity(secondaryColor(), .4f));
            }
            return;
        }
        int ix = x + (width - 16) / 2;
        int iy = y + (height - 16) / 2;
        g.renderItem(stack, ix, iy);
        g.renderItemDecorations(MC.font, stack, ix, iy);
        rememberItem(panel, stack, x, y, width, height, editor);
    }

    private static void rememberItem(Rect panel, ItemStack stack, int x, int y, int width, int height, boolean editor) {
        if (editor && !stack.isEmpty()) ITEM_DETAILS.put(screenRect(panel, x, y, width, height),
                IridiumUi.styled(stack.getHoverName()));
    }

    private static Rect screenRect(Rect panel, int x, int y, int width, int height) {
        return new Rect(panel.x() + Math.round(x * unit), panel.y() + Math.round(y * unit),
                Math.round(width * unit), Math.round(height * unit));
    }

    static void showDetails(GuiGraphics graphics, int x, int y) {
        for (var entry : ITEM_DETAILS.entrySet()) {
            if (entry.getKey().contains(x, y)) {
                graphics.setTooltipForNextFrame(entry.getValue(), x, y);
                return;
            }
        }
    }

    private static void music(GuiGraphics g, boolean editor) {
        NowPlayingBridge.ensureStarted();
        var current = NowPlayingBridge.getCurrent();
        if (current == null && !editor) return;
        int width = 192;
        Rect rect = begin(g, HudFeature.Element.MUSIC, width, 80);
        var cover = MediaArtwork.get(current);
        pill(g, INSET, 9, 30, 30, 5f, raisedColor(), IridiumUi.opacity(borderColor(), .8f));
        if (cover != null) g.blit(RenderPipelines.GUI_TEXTURED, cover, INSET + 1, 10, 0, 0, 28, 28, 40, 40, 40, 40);
        else icon(g, Icon.NOTE, INSET + 8, 17, 14, accent());
        String title = current == null ? IridiumUi.tr("darkiridium.hud.empty.music").getString() : current.title;
        String artist = current == null ? "Windows Media" : current.artist.isBlank() ? current.app : current.artist;
        line(g, fit(title, width - 60, BODY_SIZE, Face.BOLD), 48, 16, BODY_SIZE, textColor(), Face.BOLD);
        line(g, fit(artist, width - 60, DETAIL_SIZE, Face.REGULAR), 48, 30, DETAIL_SIZE, secondaryColor(), Face.REGULAR);
        String position = current == null ? "—" : HudMath.time(current.smoothedPositionSec());
        String duration = current == null ? "—" : HudMath.time(current.durationSec);
        line(g, position, INSET, 49, DETAIL_SIZE, secondaryColor(), Face.REGULAR);
        right(g, duration, width - INSET, 49, DETAIL_SIZE, secondaryColor());
        double progress = current != null && current.durationMs > 0 ? current.smoothedPositionMs() / (double) current.durationMs : 0;
        bar(g, 42, 47, width - 84, 4, progress, accent());
        for (int i = 0; i < MEDIA_ICONS.size(); i++) {
            int x = 62 + i * 24, y = 57;
            pill(g, x, y, 20, 16, 4.5f, raisedColor(), IridiumUi.opacity(borderColor(), .7f));
            icon(g, MEDIA_ICONS.get(i), x + 5, y + 3, 10, textColor());
            MUSIC_BUTTONS.put(MEDIA_COMMANDS.get(i), screenRect(rect, x, y, 20, 16));
        }
        g.pose().popMatrix();
    }

    public static boolean mediaClick(double x, double y, int button) {
        if (button != 0 || !FEATURE.isEnabled() || !FEATURE.visible(HudFeature.Element.MUSIC)) return false;
        for (var entry : MUSIC_BUTTONS.entrySet()) {
            if (entry.getValue().contains(x, y)) {
                NowPlayingBridge.sendCommand(entry.getKey());
                return true;
            }
        }
        return false;
    }
}
