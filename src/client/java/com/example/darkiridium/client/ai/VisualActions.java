package com.example.darkiridium.client.ai;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;
import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.example.darkiridium.client.hud.HudFeature;
import com.example.darkiridium.client.hud.HudRenderer;
import com.example.darkiridium.client.visual.CustomVisuals;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Typed operations available to the model. Identifiers and values are checked again on the client thread. */
public final class VisualActions {
    public record Snapshot(String themeId, GuiStyle style, Map<String, Boolean> enabled,
                           Map<String, Map<String, JsonElement>> settings) {
        public static Snapshot capture() {
            var manager = ClickGuiManager.get();
            var enabled = new LinkedHashMap<String, Boolean>();
            var settings = new LinkedHashMap<String, Map<String, JsonElement>>();
            for (var feature : manager.features().features()) {
                if (feature.category() != ClientFeature.Category.VISUALS) continue;
                enabled.put(feature.id(), feature.isEnabled());
                var values = new LinkedHashMap<String, JsonElement>();
                for (var s : feature.settings()) {
                    if (writable(s)) values.put(s.id(), s.json());
                }
                settings.put(feature.id(), values);
            }
            return new Snapshot(manager.theme().id(), manager.style(), enabled, settings);
        }

        public void restore() throws IOException {
            var manager = ClickGuiManager.get();
            manager.themes().stream().filter(t -> t.id().equals(themeId)).findFirst()
                    .ifPresent(t -> { try { manager.selectTheme(t); } catch (IOException ignored) {} });
            manager.selectStyle(style);
            for (var feature : manager.features().features()) {
                if (feature.category() != ClientFeature.Category.VISUALS) continue;
                Boolean wasEnabled = enabled.get(feature.id());
                if (wasEnabled != null && feature.isEnabled() != wasEnabled) {
                    manager.toggle(feature);
                }
                Map<String, JsonElement> savedSettings = settings.get(feature.id());
                if (savedSettings != null) {
                    for (var s : feature.settings()) {
                        JsonElement val = savedSettings.get(s.id());
                        if (val != null && writable(s)) manager.setSetting(feature, s, val);
                    }
                }
            }
        }
    }

    private VisualActions() {}

    public static String prompt(List<String> history) {
        var manager = ClickGuiManager.get();
        var prompt = new StringBuilder("""
                You are Iridium AI, the in-game appearance assistant. Reply in the player's language.
                You can only change client visuals using the following JSON protocol. Never call tools, read files, or run commands.
                Return exactly one JSON object {"reply":"...", "actions":[]}. Actions, at most four:
                {"op":"enable","id":"feature-id","enabled":true}
                {"op":"setting","id":"feature-id","key":"setting-id","value":123}
                {"op":"theme","id":"theme-id"}
                {"op":"create_theme","name":"Theme Name","accent":"#B397F5","background":"#121019"}
                {"op":"style","id":"DEFAULT"} or "LIQUID_GLASS"
                {"op":"hud_preset","mode":"pvp|minimal|full"}
                {"op":"create","id":"unique-ascii-id","name":"display name","shape":"RING|ORBITS|SPARKS|TRAIL","color":"#A68ADF","radius":2,"amount":24}
                Use exact IDs and setting choices. For color settings pass signed ARGB integer. For create/create_theme use six-digit hex colors.
                """);
        var mc = Minecraft.getInstance();
        if (mc != null && mc.level != null) {
            long time = mc.level.getDayTime() % 24000L;
            String period = time < 12000L ? "day" : "night";
            prompt.append("World context: dimension=").append(mc.level.dimension().identifier())
                    .append(", time=").append(period).append('\n');
        }
        var activeHud = new ArrayList<String>();
        for (var e : HudFeature.Element.values()) {
            if (HudRenderer.FEATURE.visible(e)) activeHud.add(e.id);
        }
        prompt.append("Active HUD elements: ").append(activeHud)
                .append(", scale=").append(HudRenderer.FEATURE.scale.number())
                .append(", opacity=").append(HudRenderer.FEATURE.opacity.number()).append('\n');
        prompt.append("Themes: ").append(manager.themes().stream().map(t -> t.id() + "=" + t.name()).toList()).append('\n');
        for (var f : manager.features().features()) {
            if (f.category() != ClientFeature.Category.VISUALS) continue;
            prompt.append(f.id()).append(" (").append(Component.translatable(f.nameKey()).getString()).append(") ")
                    .append(f.isEnabled() ? "on" : "off").append(' ');
            for (var s : f.settings()) if (writable(s)) {
                prompt.append(s.id());
                if (s.kind() == FeatureSetting.Kind.CHOICE) prompt.append(s.choices());
                else if (s.kind() == FeatureSetting.Kind.NUMBER) prompt.append('[').append(s.minimum()).append("..").append(s.maximum()).append(']');
                else prompt.append(':').append(s.kind().name().toLowerCase(Locale.ROOT));
                prompt.append(',');
            }
            prompt.append('\n');
        }
        prompt.append("Conversation (last entry is the user's request):\n");
        for (String line : history) prompt.append(line).append('\n');
        return prompt.toString();
    }

    public record Answer(String text, List<String> outcomes) {}

    public static Answer apply(String message) {
        String trimmed = message.strip();
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('\n'), end = trimmed.lastIndexOf("```");
            if (start >= 0 && end > start) trimmed = trimmed.substring(start + 1, end).strip();
        }
        JsonObject reply;
        try { reply = JsonParser.parseString(trimmed).getAsJsonObject(); }
        catch (RuntimeException e) { return new Answer(message, List.of()); }
        try {
            String text = reply.has("reply") ? reply.get("reply").getAsString() : "";
            var results = new ArrayList<String>();
            if (reply.has("actions")) {
                var actions = reply.getAsJsonArray("actions");
                if (actions.size() > 4) return new Answer(text, List.of("× Too many actions"));
                for (var value : actions) {
                    try { results.add("✓ " + perform(value.getAsJsonObject())); }
                    catch (Exception e) { results.add("× " + (e.getMessage() == null ? "Invalid visual action" : e.getMessage())); }
                }
            }
            return new Answer(text, List.copyOf(results));
        } catch (RuntimeException e) { return new Answer(message, List.of("× Invalid visual response")); }
    }

    private static String perform(JsonObject action) throws Exception {
        var manager = ClickGuiManager.get();
        String op = action.get("op").getAsString();
        return switch (op) {
            case "theme" -> {
                String id = action.get("id").getAsString();
                manager.selectTheme(manager.themes().stream().filter(t -> t.id().equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown theme: " + id)));
                yield id;
            }
            case "create_theme" -> {
                String name = action.get("name").getAsString();
                String accent = action.get("accent").getAsString();
                String bg = action.get("background").getAsString();
                GuiTheme created = GuiTheme.custom(name, accent, bg);
                manager.addTheme(created);
                yield "theme · " + created.name();
            }
            case "style" -> {
                String id = action.get("id").getAsString();
                manager.selectStyle(GuiStyle.valueOf(id));
                yield id;
            }
            case "hud_preset" -> {
                String mode = action.get("mode").getAsString().toLowerCase(Locale.ROOT);
                Set<HudFeature.Element> enabled = switch (mode) {
                    case "pvp" -> Set.of(HudFeature.Element.WATERMARK, HudFeature.Element.POTIONS,
                            HudFeature.Element.KEYBINDS, HudFeature.Element.COOLDOWNS,
                            HudFeature.Element.TARGET, HudFeature.Element.ARMOR);
                    case "minimal" -> Set.of(HudFeature.Element.WATERMARK, HudFeature.Element.ARMOR);
                    case "full" -> Set.of(HudFeature.Element.values());
                    default -> throw new IllegalArgumentException("Unknown HUD preset: " + mode);
                };
                if (!HudRenderer.FEATURE.isEnabled()) manager.toggle(HudRenderer.FEATURE);
                for (var element : HudFeature.Element.values()) {
                    var setting = HudRenderer.FEATURE.settings().stream()
                            .filter(s -> s.id().equals(element.id)).findFirst().orElse(null);
                    if (setting != null) manager.setSetting(HudRenderer.FEATURE, setting, new JsonPrimitive(enabled.contains(element)));
                }
                yield "hud · " + mode;
            }
            case "create" -> {
                if (manager.loadFailed()) throw new IllegalStateException("Visual preferences unavailable");
                yield CustomVisuals.create(action);
            }
            case "enable", "setting" -> {
                String id = action.get("id").getAsString();
                var feature = manager.features().features().stream().filter(f -> f.category() == ClientFeature.Category.VISUALS && f.id().equals(id))
                        .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown Visuals feature: " + id));
                if (op.equals("enable")) {
                    var enabled = action.get("enabled").getAsJsonPrimitive();
                    if (!enabled.isBoolean()) throw new IllegalArgumentException("Expected boolean");
                    if (feature.isEnabled() != enabled.getAsBoolean()) manager.toggle(feature);
                    yield id + (feature.isEnabled() ? " on" : " off");
                }
                String key = action.get("key").getAsString();
                var setting = feature.settings().stream().filter(s -> writable(s) && s.id().equals(key)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown visual setting: " + key));
                manager.setSetting(feature, setting, action.get("value"));
                yield id + " · " + key;
            }
            default -> throw new IllegalArgumentException("Unsupported visual action");
        };
    }

    private static boolean writable(FeatureSetting setting) {
        return !setting.isHidden() && switch (setting.kind()) {
            case BOOLEAN, COLOR, CHOICE, NUMBER -> true;
            default -> false;
        };
    }
}
