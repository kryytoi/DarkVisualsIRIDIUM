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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Typed operations available to the model. Identifiers and values are checked again on the client thread. */
public final class VisualActions {
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\b(\\d+(?:\\.\\d+)?)\\b");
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

    /** Local intent-based fallback used when OpenCode CLI is unavailable, region-blocked, or rate-limited. */
    public static Answer fallback(String userInput) {
        var manager = ClickGuiManager.get();
        String plan = buildFallbackPlan(userInput, manager.features().features(), manager.themes());
        if (!plan.startsWith("{")) {
            return new Answer(plan, List.of());
        }
        return apply(plan);
    }

    static String buildFallbackPlan(String userInput, List<ClientFeature> features, List<GuiTheme> themes) {
        String raw = userInput == null ? "" : userInput.strip();
        boolean ru = hasCyrillic(raw);
        if (raw.isEmpty()) {
            return ru ? "Напиши запрос, например: «включи skeleton esp» или «новогодний режим»."
                    : "Enter a request, e.g. \"enable skeleton esp\" or \"christmas mode\".";
        }

        String lower = raw.toLowerCase(Locale.ROOT);
        boolean disable = containsAny(lower, "выкл", "откл", "убер", "выруби", "disable", "turn off", "hide", "remove");
        boolean enable = !disable && (containsAny(lower, "вкл", "вруби", "покаж", "добав", "сдела", "постав",
                "enable", "turn on", "show", "activate", "use", "set") || !lower.contains("?"));

        List<JsonObject> actions = new ArrayList<>();

        // 1. Style switches
        if (containsAny(lower, "жидк", "стекл", "glass", "liquid")) {
            actions.add(op("style", "id", "LIQUID_GLASS"));
        } else if (containsAny(lower, "графит", "default style", "обычн") && containsAny(lower, "стил", "style")) {
            actions.add(op("style", "id", "DEFAULT"));
        }

        // 2. HUD presets
        if (containsAny(lower, "pvp", "пвп")) {
            actions.add(op("hud_preset", "mode", "pvp"));
        } else if (containsAny(lower, "минимал", "minimal")) {
            actions.add(op("hud_preset", "mode", "minimal"));
        } else if (containsAny(lower, "полный hud", "full hud", "все элементы hud")) {
            actions.add(op("hud_preset", "mode", "full"));
        }

        // 3. Themes (built-in or custom)
        String detectedHex = detectHexOrNamedColor(lower);
        if (containsAny(lower, "тем", "theme", "палитр", "palette")) {
            if (containsAny(lower, "christmas", "новогод", "рождеств", "mary", "merry")) {
                actions.add(op("theme", "id", hasTheme(themes, "christmas") ? "christmas" : "frost"));
            } else if (containsAny(lower, "frost", "мороз", "зим", "winter", "лед", "лёд")) {
                actions.add(op("theme", "id", "frost"));
            } else if (containsAny(lower, "paper", "бумаг", "светл", "light")) {
                actions.add(op("theme", "id", "paper"));
            } else if (containsAny(lower, "iridium", "иридиум", "стандарт")) {
                actions.add(op("theme", "id", "iridium"));
            } else if (detectedHex != null) {
                var obj = new JsonObject();
                obj.addProperty("op", "create_theme");
                obj.addProperty("name", "AI " + detectedHex.substring(1));
                obj.addProperty("accent", detectedHex);
                obj.addProperty("background", "#121019");
                actions.add(obj);
            }
        }

        // 4. Custom visual ring / orbits / sparks / trail
        if (containsAny(lower, "кольц", "ring", "орбит", "orbit", "искр", "spark", "след", "trail")
                && containsAny(lower, "созда", "сдела", "добав", "вокруг", "create", "make", "add", "around")) {
            String shape = containsAny(lower, "орбит", "orbit") ? "ORBITS"
                    : containsAny(lower, "искр", "spark") ? "SPARKS"
                    : containsAny(lower, "след", "trail") ? "TRAIL" : "RING";
            String color = detectedHex != null ? detectedHex : "#B397F5";
            var obj = new JsonObject();
            obj.addProperty("op", "create");
            obj.addProperty("id", "ai-" + shape.toLowerCase(Locale.ROOT) + "-" + Math.abs(raw.hashCode() % 10000));
            obj.addProperty("name", "AI " + shape.charAt(0) + shape.substring(1).toLowerCase(Locale.ROOT));
            obj.addProperty("shape", shape);
            obj.addProperty("color", color);
            obj.addProperty("radius", 2.0);
            obj.addProperty("amount", 24);
            actions.add(obj);
        }

        // 5. Feature matching (New Year, Merry Christmas, Skeleton ESP, Gazjava, Hrumki, etc.)
        if (containsAny(lower, "новогод", "рождеств", "christmas", "mary", "merry")) {
            addFeatureToggle(actions, features, "merry-christmas", !disable);
            addFeatureToggle(actions, features, "new-year", !disable);
            if (!disable && hasTheme(themes, "christmas")) actions.add(op("theme", "id", "christmas"));
        } else if (containsAny(lower, "зима", "зимн", "снег", "new year", "new-year", "winter", "snow")) {
            addFeatureToggle(actions, features, "new-year", !disable);
            Double num = extractNumber(lower);
            if (!disable && num != null && containsAny(lower, "плотн", "density")) {
                var s = op("setting", "id", "new-year");
                s.addProperty("key", "density");
                s.addProperty("value", Math.clamp(num, 8, 90));
                actions.add(s);
            }
        }

        if (containsAny(lower, "skeleton", "скелет", "кост")) {
            addFeatureToggle(actions, features, "skeleton-esp", !disable);
        }
        if (containsAny(lower, "gazjava", "газяв", "газиров", "кола", "сода")) {
            addFeatureToggle(actions, features, "Gazjava", !disable);
        }
        if (containsAny(lower, "hrumki", "хрумк", "чипс", "снек")) {
            addFeatureToggle(actions, features, "Hrumki", !disable);
        }

        // Generic match against any registered VISUALS feature if nothing matched yet
        if (actions.isEmpty()) {
            for (var feature : features) {
                if (feature.category() != ClientFeature.Category.VISUALS) continue;
                String idLower = feature.id().toLowerCase(Locale.ROOT);
                String nameLower = Component.translatable(feature.nameKey()).getString().toLowerCase(Locale.ROOT);
                if (lower.contains(idLower) || lower.contains(idLower.replace('-', ' '))
                        || (!nameLower.isBlank() && lower.contains(nameLower))) {
                    var obj = op("enable", "id", feature.id());
                    obj.addProperty("enabled", enable);
                    actions.add(obj);
                    if (actions.size() >= 4) break;
                }
            }
        }

        if (actions.isEmpty()) {
            return ru
                    ? "OpenCode сейчас недоступен (лимит или регион), но локальный режим работает! Попробуй:\n• «включи skeleton esp»\n• «включи новогодний режим»\n• «включи газяву и хрумки»\n• «создай лиловое кольцо»\n• «тема frost» или «стиль liquid glass»"
                    : "OpenCode is currently unavailable (quota or region), but local mode is active! Try:\n• \"enable skeleton esp\"\n• \"christmas mode\"\n• \"create a violet ring\"\n• \"frost theme\" or \"liquid glass style\"";
        }

        var root = new JsonObject();
        root.addProperty("reply", ru ? "Готово (локальный режим Iridium AI):" : "Done (Iridium AI local mode):");
        var arr = new JsonArray();
        for (int i = 0; i < Math.min(4, actions.size()); i++) arr.add(actions.get(i));
        root.add("actions", arr);
        return root.toString();
    }

    private static JsonObject op(String opName, String key, String value) {
        var obj = new JsonObject();
        obj.addProperty("op", opName);
        obj.addProperty(key, value);
        return obj;
    }

    private static void addFeatureToggle(List<JsonObject> actions, List<ClientFeature> features, String id, boolean enabled) {
        boolean exists = features.stream()
                .anyMatch(f -> f.category() == ClientFeature.Category.VISUALS && f.id().equals(id));
        if (!exists) return;
        for (var existing : actions) {
            if ("enable".equals(existing.get("op").getAsString()) && id.equals(existing.get("id").getAsString())) return;
        }
        var obj = op("enable", "id", id);
        obj.addProperty("enabled", enabled);
        actions.add(obj);
    }

    private static boolean hasTheme(List<GuiTheme> themes, String id) {
        return themes.stream().anyMatch(t -> t.id().equals(id));
    }

    private static boolean hasCyrillic(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.UnicodeBlock.of(text.charAt(i)) == Character.UnicodeBlock.CYRILLIC) return true;
        }
        return false;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }

    private static Double extractNumber(String text) {
        Matcher m = NUMBER_TOKEN.matcher(text);
        return m.find() ? Double.parseDouble(m.group(1)) : null;
    }

    private static String detectHexOrNamedColor(String lower) {
        Matcher m = HEX_COLOR.matcher(lower);
        if (m.find()) return m.group().toUpperCase(Locale.ROOT);
        if (containsAny(lower, "лилов", "фиолет", "violet", "lilac", "purple", "неон", "neon")) return "#B397F5";
        if (containsAny(lower, "красн", "red")) return "#F26B8A";
        if (containsAny(lower, "зелен", "зелён", "green")) return "#7AD99E";
        if (containsAny(lower, "син", "голуб", "blue", "cyan", "ice")) return "#7CC8F8";
        if (containsAny(lower, "золот", "желт", "жёлт", "gold", "yellow")) return "#F5C76B";
        if (containsAny(lower, "розов", "pink")) return "#F2A1B7";
        return null;
    }
}
