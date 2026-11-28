package com.example.darkiridium.client.hud;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;
import com.example.darkiridium.client.feature.FeatureBinds;
import com.example.darkiridium.client.media.MediaArtwork;
import com.example.darkiridium.client.media.NowPlayingBridge;
import com.example.darkiridium.client.mixin.CooldownInstanceAccessor;
import com.example.darkiridium.client.mixin.ItemCooldownsAccessor;
import com.example.darkiridium.client.render.GlassPipeline;
import com.example.darkiridium.client.ui.IridiumUi;
import com.example.darkiridium.client.ui.IridiumUi.Face;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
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

    private static final Identifier PANEL_SPRITE = Darkiridium.id("hud_panel");
    private static final int PANEL = 0xFF171719;
    private static final int TEXT = 0xFFF2F0F2;
    private static final int MUTED = 0xFFB5B2BD;
    private static final int RULE = 0x23D4CDDD;
    private static final int CONTROL = 0xFF252429;
    private static final int INSET = 10;
    private static final int HEADER = 25;
    private static final int ROW = 17;
    private static final float BODY_SIZE = .93f;
    private static final float DETAIL_SIZE = .82f;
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
                case ARMOR -> armor(graphics);
                case MUSIC -> music(graphics, editor);
                case INVENTORY -> inventory(graphics, editor);
                case PEARL_CAM -> pearlCam(graphics, editor);
            }
        }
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
        if (ClickGuiManager.get().style() == GuiStyle.LIQUID_GLASS && GlassPipeline.available()) {
            GlassPipeline.request(x, y, w, h, 6 * unit, opacity * .7f, IridiumUi.opacity(PANEL, .9f), 1, 1, 0, 1);
        } else {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL_SPRITE, 0, 0, width, height, IridiumUi.opacity(PANEL, opacity));
        }
        return rect;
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
        icon(g, glyph, INSET, 6, 12, MUTED);
        line(g, fit(title, width - 39, BODY_SIZE, Face.BOLD), 28, 12.5f, BODY_SIZE, TEXT, Face.BOLD);
        g.fill(INSET, 22, width - INSET, 23, RULE);
    }

    private static String label(HudFeature.Element element) { return IridiumUi.tr(element.label()).getString(); }

    private static void empty(GuiGraphics g, String key, int width) {
        line(g, fit(IridiumUi.tr(key).getString(), width - 2 * INSET, DETAIL_SIZE, Face.REGULAR), INSET,
                HEADER + ROW / 2f, DETAIL_SIZE, MUTED, Face.REGULAR);
    }

    private static int accent() { return ClickGuiManager.get().theme().accent(); }

    private static void bar(GuiGraphics g, int x, int y, int width, double fraction) {
        g.fill(x, y, x + width, y + 2, RULE);
        int fill = (int) Math.round(width * Math.clamp(fraction, 0, 1));
        if (fill > 0) g.fill(x, y, x + fill, y + 2, accent());
    }

    private static void watermark(GuiGraphics g) {
        var connection = MC.getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(MC.player.getUUID());
        String title = "Dark Iridium";
        String fps = MC.getFps() + " fps";
        String latency = info == null ? "—" : info.getLatency() + " ms";
        int divider = (int) Math.ceil(26 + span(title, BODY_SIZE, Face.BOLD)) + INSET;
        int pingIcon = (int) Math.ceil(divider + 26 + span(fps, DETAIL_SIZE, Face.REGULAR));
        int width = (int) Math.ceil(pingIcon + 28 + span(latency, DETAIL_SIZE, Face.REGULAR));
        begin(g, HudFeature.Element.WATERMARK, width, 27);
        IridiumUi.logo(g, 8, 7, 13);
        line(g, title, 26, 13.5f, BODY_SIZE, TEXT, Face.BOLD);
        g.fill(divider, 7, divider + 1, 20, RULE);
        icon(g, Icon.ACTIVITY, divider + 7, 8, 11, MUTED);
        line(g, fps, divider + 21, 13.5f, DETAIL_SIZE, TEXT, Face.REGULAR);
        icon(g, Icon.SIGNAL, pingIcon, 8, 11, MUTED);
        line(g, latency, pingIcon + 15, 13.5f, DETAIL_SIZE, TEXT, Face.REGULAR);
        g.pose().popMatrix();
    }

    private static void potions(GuiGraphics g, boolean editor) {
        var effects = MC.player.getActiveEffects().stream()
                .sorted(Comparator.comparingInt(MobEffectInstance::getDuration)).limit(12).toList();
        if (effects.isEmpty() && !editor) return;
        int width = 162;
        begin(g, HudFeature.Element.POTIONS, width, HEADER + Math.max(1, effects.size()) * ROW + 4);
        heading(g, Icon.EFFECTS, label(HudFeature.Element.POTIONS), width);
        if (effects.isEmpty()) empty(g, "darkiridium.hud.empty.potions", width);
        int y = HEADER + 8;
        for (var effect : effects) {
            String name = effect.getEffect().value().getDisplayName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            String time = effect.isInfiniteDuration() ? "∞" : HudMath.time((effect.getDuration() + 19) / 20);
            float available = width - 2 * INSET - 8 - span(time, DETAIL_SIZE, Face.REGULAR);
            line(g, fit(name, available, BODY_SIZE, Face.REGULAR), INSET, y, BODY_SIZE, TEXT, Face.REGULAR);
            right(g, time, width - INSET, y, DETAIL_SIZE, MUTED);
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void nearby(GuiGraphics g, boolean editor) {
        var players = MC.level.players().stream().filter(p -> p != MC.player && !p.isSpectator() && p.isAlive()
                        && HudMath.nearby(p.distanceToSqr(MC.player)))
                .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(MC.player))).limit(8).toList();
        if (players.isEmpty() && !editor) return;
        int width = 166;
        begin(g, HudFeature.Element.NEAR, width, HEADER + Math.max(1, players.size()) * ROW + 4);
        heading(g, Icon.PERSON, label(HudFeature.Element.NEAR), width);
        if (players.isEmpty()) empty(g, "darkiridium.hud.empty.near", width);
        int y = HEADER + 8;
        for (var player : players) {
            String distance = Math.round(player.distanceTo(MC.player)) + " m";
            int right = width - 28;
            float available = right - INSET - 8 - span(distance, DETAIL_SIZE, Face.REGULAR);
            line(g, fit(player.getName().getString(), available, BODY_SIZE, Face.REGULAR), INSET, y, BODY_SIZE, TEXT, Face.REGULAR);
            right(g, distance, right, y, DETAIL_SIZE, MUTED);
            double angle = HudMath.bearing(player.getX() - MC.player.getX(), player.getZ() - MC.player.getZ(), MC.player.getYRot());
            g.pose().pushMatrix();
            g.pose().translate(width - 15, y);
            g.pose().rotate((float) angle);
            icon(g, Icon.DIRECTION, -5, -5, 10, MUTED);
            g.pose().popMatrix();
            y += ROW;
        }
        g.pose().popMatrix();
    }

    private static void keybinds(GuiGraphics g, boolean editor) {
        var active = ClickGuiManager.get().activeBinds().stream().limit(10).toList();
        if (active.isEmpty() && !editor) return;
        int width = 152;
        begin(g, HudFeature.Element.KEYBINDS, width, HEADER + Math.max(1, active.size()) * ROW + 6);
        heading(g, Icon.KEYS, label(HudFeature.Element.KEYBINDS), width);
        if (active.isEmpty()) empty(g, "darkiridium.hud.empty.keybinds", width);
        int y = HEADER + 8;
        for (var feature : active) {
            String key = fit(FeatureBinds.keyName(ClickGuiManager.get().bind(feature)).getString(), 44, DETAIL_SIZE, Face.REGULAR);
            String name = Component.translatable(feature.nameKey()).getString();
            int right = width - INSET, capsule = (int) Math.ceil(span(key, DETAIL_SIZE, Face.REGULAR)) + 10;
            g.fill(right - capsule, y - 6, right, y + 6, CONTROL);
            centered(g, key, right - capsule / 2f, y, DETAIL_SIZE, TEXT);
            line(g, fit(name, right - capsule - INSET - 6, BODY_SIZE, Face.REGULAR), INSET, y, BODY_SIZE, TEXT, Face.REGULAR);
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
        int width = 164;
        begin(g, HudFeature.Element.COOLDOWNS, width, HEADER + Math.max(1, Math.min(8, cooldowns.size())) * 23 + 4);
        heading(g, Icon.TIMER, label(HudFeature.Element.COOLDOWNS), width);
        if (cooldowns.isEmpty()) empty(g, "darkiridium.hud.empty.cooldowns", width);
        int y = HEADER + 7;
        for (var cooldown : cooldowns.stream().limit(8).toList()) {
            String seconds = String.format(Locale.ROOT, "%.1f s", Math.max(0, cooldown.remaining() - partial) / 20f);
            float available = width - 2 * INSET - 8 - span(seconds, DETAIL_SIZE, Face.REGULAR);
            line(g, fit(cooldown.item().getHoverName().getString(), available, BODY_SIZE, Face.REGULAR),
                    INSET, y, BODY_SIZE, TEXT, Face.REGULAR);
            right(g, seconds, width - INSET, y, DETAIL_SIZE, MUTED);
            bar(g, INSET, y + 8, width - 2 * INSET, cooldown.remaining() / (double) Math.max(1, cooldown.duration()));
            y += 23;
        }
        g.pose().popMatrix();
    }

    private static void notifications(GuiGraphics g, boolean editor) {
        long now = System.nanoTime();
        NOTICES.removeIf(notice -> now - notice.time() > 4_000_000_000L);
        if (NOTICES.isEmpty() && !editor) return;
        int width = 182, y = 12;
        begin(g, HudFeature.Element.NOTIFICATIONS, width, 8 + Math.max(1, NOTICES.size()) * ROW);
        if (NOTICES.isEmpty()) {
            icon(g, Icon.BELL, INSET, 6, 12, MUTED);
            line(g, label(HudFeature.Element.NOTIFICATIONS), 28, y, BODY_SIZE, MUTED, Face.REGULAR);
        }
        for (var notice : NOTICES) {
            float alpha = Math.clamp((4_000_000_000L - (now - notice.time())) / 350_000_000f, 0, 1);
            icon(g, Icon.BELL, INSET, y - 6, 12, IridiumUi.opacity(MUTED, alpha));
            line(g, fit(notice.text().getString(), width - 38, BODY_SIZE, Face.REGULAR),
                    28, y, BODY_SIZE, IridiumUi.opacity(TEXT, alpha), Face.REGULAR);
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
        int width = 160;
        Rect rect = begin(g, HudFeature.Element.TARGET, width, 64);
        heading(g, Icon.TARGET, player.getName().getString(), width);
        float hp = player.getHealth() + player.getAbsorptionAmount();
        String health = String.format(Locale.ROOT, "%.1f / %.1f", hp, player.getMaxHealth());
        int healthWidth = (int) Math.ceil(span(health, DETAIL_SIZE, Face.REGULAR));
        right(g, health, width - INSET, 32, DETAIL_SIZE, TEXT);
        bar(g, INSET, 31, width - 2 * INSET - healthWidth - 8, hp / Math.max(1, player.getMaxHealth()));
        int x = INSET;
        for (var gear : ARMOR) {
            var stack = player.getItemBySlot(gear.slot());
            icon(g, gear.icon(), x + 3, 44, 12, stack.isEmpty() ? RULE : MUTED);
            rememberItem(rect, stack, x, 43, 18, 16, editor);
            x += 19;
        }
        itemCell(g, rect, player.getOffhandItem(), 108, 43, 19, 16, false, editor);
        itemCell(g, rect, player.getMainHandItem(), 131, 43, 19, 16, false, editor);
        g.pose().popMatrix();
    }

    private static void armor(GuiGraphics g) {
        int width = 120;
        begin(g, HudFeature.Element.ARMOR, width, 51);
        heading(g, Icon.SHIELD, label(HudFeature.Element.ARMOR), width);
        int x = INSET;
        for (var gear : ARMOR) {
            var stack = MC.player.getItemBySlot(gear.slot());
            icon(g, gear.icon(), x + 6, 27, 11, stack.isEmpty() ? MUTED : TEXT);
            String durability = stack.isEmpty() ? "—" : HudMath.durability(stack.getMaxDamage(), stack.getDamageValue()) + "%";
            centered(g, durability, x + 12, 43, DETAIL_SIZE, MUTED);
            x += 25;
        }
        g.pose().popMatrix();
    }

    private static void pearlCam(GuiGraphics g, boolean editor) {
        if (!PearlCam.available(MC) && !editor) return;
        begin(g, HudFeature.Element.PEARL_CAM, 176, 96);
        heading(g, Icon.TARGET, label(HudFeature.Element.PEARL_CAM), 176);
        PearlCam.draw(g, accent(), MUTED);
        g.pose().popMatrix();
    }

    private static void inventory(GuiGraphics g, boolean editor) {
        int width = 187;
        Rect rect = begin(g, HudFeature.Element.INVENTORY, width, 119);
        heading(g, Icon.GRID, label(HudFeature.Element.INVENTORY), width);
        for (int slot = 0; slot < 36; slot++) {
            int row = slot < 9 ? 3 : (slot - 9) / 9, col = slot % 9;
            int x = 9 + col * 19, y = 28 + row * 20 + (row == 3 ? 3 : 0);
            itemCell(g, rect, MC.player.getInventory().getItem(slot), x, y, 17, 18, row == 3, editor);
        }
        g.pose().popMatrix();
    }

    private static void itemCell(GuiGraphics g, Rect panel, ItemStack stack, int x, int y, int width, int height,
                                 boolean quickAccess, boolean editor) {
        g.fill(x, y, x + width, y + height, CONTROL);
        if (quickAccess) g.fill(x, y + height - 1, x + width, y + height, RULE);
        if (stack.isEmpty()) return;
        String name = stack.getHoverName().getString();
        String token = initials(name);
        float size = Math.min(.73f, (width - 2) / Math.max(1, span(token, 1, Face.REGULAR)));
        boolean stacked = stack.getCount() > 1;
        centered(g, token, x + width / 2f, y + height * (stacked ? .28f : .48f), size, TEXT);
        if (stacked) centered(g, Integer.toString(stack.getCount()), x + width / 2f, y + height * .72f, .71f, MUTED);
        rememberItem(panel, stack, x, y, width, height, editor);
    }

    private static String initials(String name) {
        var letters = new StringBuilder();
        boolean wordStart = true;
        for (int i = 0; i < name.length() && letters.length() < 2;) {
            int cp = name.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp)) {
                if (wordStart) letters.appendCodePoint(Character.toUpperCase(cp));
                wordStart = false;
            } else wordStart = true;
        }
        if (letters.codePointCount(0, letters.length()) == 1) {
            int[] prefix = name.codePoints().filter(Character::isLetterOrDigit).limit(2).toArray();
            if (prefix.length == 2) letters.appendCodePoint(Character.toUpperCase(prefix[1]));
        }
        return letters.toString();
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
        int width = 185;
        Rect rect = begin(g, HudFeature.Element.MUSIC, width, 77);
        var cover = MediaArtwork.get(current);
        g.fill(INSET, 9, INSET + 29, 38, CONTROL);
        if (cover != null) g.blit(RenderPipelines.GUI_TEXTURED, cover, INSET, 9, 0, 0, 29, 29, 40, 40, 40, 40);
        else icon(g, Icon.NOTE, INSET + 7, 16, 15, MUTED);
        String title = current == null ? IridiumUi.tr("darkiridium.hud.empty.music").getString() : current.title;
        String artist = current == null ? "Windows Media" : current.artist.isBlank() ? current.app : current.artist;
        line(g, fit(title, width - 57, BODY_SIZE, Face.BOLD), 47, 15, BODY_SIZE, TEXT, Face.BOLD);
        line(g, fit(artist, width - 57, DETAIL_SIZE, Face.REGULAR), 47, 30, DETAIL_SIZE, MUTED, Face.REGULAR);
        String position = current == null ? "—" : HudMath.time(current.smoothedPositionSec());
        String duration = current == null ? "—" : HudMath.time(current.durationSec);
        line(g, position, INSET, 48, DETAIL_SIZE, MUTED, Face.REGULAR);
        right(g, duration, width - INSET, 48, DETAIL_SIZE, MUTED);
        double progress = current != null && current.durationMs > 0 ? current.smoothedPositionMs() / (double) current.durationMs : 0;
        bar(g, 42, 47, width - 84, progress);
        for (int i = 0; i < MEDIA_ICONS.size(); i++) {
            int x = 60 + i * 22, y = 56;
            g.fill(x, y, x + 20, y + 15, CONTROL);
            icon(g, MEDIA_ICONS.get(i), x + 5, y + 2, 11, TEXT);
            MUSIC_BUTTONS.put(MEDIA_COMMANDS.get(i), screenRect(rect, x, y, 20, 15));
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
