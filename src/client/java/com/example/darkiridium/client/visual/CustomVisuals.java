package com.example.darkiridium.client.visual;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.util.renderer.Render3D;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CustomVisuals {
    private enum Shape { RING, ORBITS, SPARKS, TRAIL }
    private record Definition(String id, String name, Shape shape, int color, double radius, int amount) {}
    private static final List<GeneratedVisual> VISUALS = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private CustomVisuals() {}
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("darkiridium/custom-visuals.json"); }

    public static void restore() {
        if (!Files.isRegularFile(file())) return;
        try {
            if (Files.size(file()) > 65536) throw new IOException("Visual catalog is too large");
            var stored = JsonParser.parseString(Files.readString(file())).getAsJsonArray();
            if (stored.size() > 16) throw new IOException("Too many custom visuals");
            var definitions = new ArrayList<Definition>();
            for (var value : stored) {
                var o = value.getAsJsonObject();
                var d = parse(o);
                if (definitions.stream().anyMatch(existing -> existing.id().equals(d.id()))) throw new IOException("Duplicate custom visual");
                definitions.add(d);
            }
            for (var d : definitions) install(d);
        } catch (Exception failure) { Darkiridium.LOGGER.warn("Ignoring unreadable custom visuals", failure); }
    }

    private static Definition parse(JsonObject o) {
        String id = o.get("id").getAsString();
        String name = o.get("name").getAsString().strip();
        Shape shape = Shape.valueOf(o.get("shape").getAsString().toUpperCase(Locale.ROOT));
        String rgb = o.get("color").getAsString();
        int amount = o.get("amount").getAsInt();
        double radius = o.get("radius").getAsDouble();
        if (!id.matches("[a-z][a-z0-9-]{0,35}") || name.isEmpty() || name.length() > 56
                || name.codePoints().anyMatch(Character::isISOControl)
                || !rgb.matches("#[0-9A-Fa-f]{6}") || !Double.isFinite(radius) || radius < .3 || radius > 6
                || amount < 4 || amount > 48) throw new IllegalArgumentException("Invalid visual definition");
        return new Definition(id, name, shape, 0xFF000000 | Integer.parseInt(rgb.substring(1), 16), radius, amount);
    }

    private static JsonObject json(Definition d) {
        var value = new JsonObject();
        value.addProperty("id", d.id());
        value.addProperty("name", d.name());
        value.addProperty("shape", d.shape().name());
        value.addProperty("color", String.format(Locale.ROOT, "#%06X", d.color() & 0xFFFFFF));
        value.addProperty("radius", d.radius());
        value.addProperty("amount", d.amount());
        return value;
    }

    public static String create(JsonObject request) throws IOException {
        Definition definition = parse(request);
        if (VISUALS.size() >= 16) throw new IOException("16 custom visuals already exist");
        if (VISUALS.stream().anyMatch(v -> v.definition.id().equals(definition.id()))) throw new IOException("Duplicate visual id");
        var all = new JsonArray();
        VISUALS.forEach(v -> all.add(json(v.definition)));
        all.add(json(definition));
        Path path = file();
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "visuals-", ".tmp");
        try {
            Files.writeString(temp, GSON.toJson(all));
            try { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
        install(definition);
        return "ai-" + definition.id();
    }

    private static void install(Definition definition) {
        var visual = new GeneratedVisual(definition);
        ClickGuiManager.get().register(visual);
        VISUALS.add(visual);
    }

    public static void draw(PoseStack pose) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        var origin = client.player.position();
        double time = System.nanoTime() / 1e9;
        for (var visual : VISUALS) if (visual.isEnabled()) visual.draw(pose, origin, client.player.getDeltaMovement(), time);
    }

    private static final class GeneratedVisual extends BaseFeature {
        final Definition definition;
        final FeatureSetting radius, amount, color;
        GeneratedVisual(Definition definition) {
            super("ai-" + definition.id(), Category.VISUALS, true);
            this.definition = definition;
            radius = setting(FeatureSetting.number("radius", "darkiridium.ai.radius", definition.radius(), .3, 6, .1));
            amount = setting(FeatureSetting.number("amount", "darkiridium.ai.amount", definition.amount(), 4, 48, 1));
            color = setting(FeatureSetting.color("color", "darkiridium.ai.color", definition.color()));
        }
        @Override public String nameKey() { return definition.name(); }
        @Override public String descriptionKey() { return "darkiridium.ai.custom_visual"; }
        void draw(PoseStack pose, Vec3 origin, Vec3 velocity, double time) {
            int n = (int) amount.number(), rgb = color.color() & 0xFFFFFF;
            double r = radius.number();
            for (int i = 0; i < n; i++) {
                double f = (double)i / n, angle = f * Math.PI * 2 + time * 1.7;
                double x = Math.cos(angle) * r, z = Math.sin(angle) * r, y = .13;
                switch (definition.shape()) {
                    case ORBITS -> y = 1.05 + Math.sin(angle * 2) * .68;
                    case SPARKS -> { y += f * 2.15; x *= .4 + f; z *= .4 + f; }
                    case TRAIL -> { x = -velocity.x * f * r * 6 + x * .06; z = -velocity.z * f * r * 6 + z * .06; y += f * .7; }
                    case RING -> { }
                }
                var p = origin.add(x,y,z);
                var shade = new Color(0xAA000000 | rgb, true);
                Render3D.renderBox(pose, new AABB(p.subtract(.035,.035,.035), p.add(.035,.035,.035)), shade);
            }
        }
    }
}
