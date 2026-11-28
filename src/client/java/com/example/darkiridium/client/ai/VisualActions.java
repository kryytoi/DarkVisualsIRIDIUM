package com.example.darkiridium.client.ai;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;
import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.example.darkiridium.client.visual.CustomVisuals;
import com.google.gson.*;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Typed operations available to the model. Identifiers and values are checked again on the client thread. */
public final class VisualActions {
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
                {"op":"style","id":"DEFAULT"} or "LIQUID_GLASS"
                {"op":"create","id":"unique-ascii-id","name":"display name","shape":"RING|ORBITS|SPARKS|TRAIL","color":"#A68ADF","radius":2,"amount":24}
                Use exact IDs and setting choices. For color settings pass signed ARGB integer. For a custom visual use a six-digit hex color.
                """);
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
        String id = action.get("id").getAsString();
        return switch (action.get("op").getAsString()) {
            case "theme" -> {
                manager.selectTheme(manager.themes().stream().filter(t -> t.id().equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown theme: " + id)));
                yield id;
            }
            case "style" -> { manager.selectStyle(GuiStyle.valueOf(id)); yield id; }
            case "create" -> {
                if (manager.loadFailed()) throw new IllegalStateException("Visual preferences unavailable");
                yield CustomVisuals.create(action);
            }
            case "enable", "setting" -> {
                var feature = manager.features().features().stream().filter(f -> f.category() == ClientFeature.Category.VISUALS && f.id().equals(id))
                        .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown Visuals feature: " + id));
                if (action.get("op").getAsString().equals("enable")) {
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
