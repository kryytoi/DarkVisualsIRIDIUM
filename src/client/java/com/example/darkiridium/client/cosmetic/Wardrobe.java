package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

import static com.example.darkiridium.client.render.SceneMesh.*;

/** A client-side wardrobe with separate head and back attachments. */
public final class Wardrobe extends BaseFeature {
    public enum Shape {
        BAND, ANTENNA, VISOR, MONO, CROWN, CAP, EARS, HORNS, HALO, PACK, WINGS, SCARF,
        SANTA, GIFT, ANTLERS, TOP, TREE, STAR
    }
    public record Item(String id, Shape shape, int rgb, boolean seasonal, int variation) {
        public String label() { return "darkiridium.wardrobe.item." + id; }
        public boolean body() { return switch (shape) { case PACK, WINGS, SCARF, GIFT -> true; default -> false; }; }
    }

    public static final List<Item> CATALOG = List.of(
            new Item("orbit", Shape.BAND, SAGE, false, 0),
            new Item("copper", Shape.BAND, ORANGE, false, 1),
            new Item("antenna", Shape.ANTENNA, GRAY, false, 2),
            new Item("beacon", Shape.ANTENNA, ORANGE, false, 3),
            new Item("visor", Shape.VISOR, ORANGE, false, 4),
            new Item("visor-ice", Shape.VISOR, BLUE, false, 5),
            new Item("mono", Shape.MONO, ORANGE, false, 6),
            new Item("gear", Shape.MONO, GRAY, false, 7),
            new Item("crown", Shape.CROWN, SAGE, false, 8),
            new Item("crown-sun", Shape.CROWN, ORANGE, false, 9),
            new Item("cap", Shape.CAP, INK, false, 10),
            new Item("cap-lake", Shape.CAP, BLUE, false, 11),
            new Item("ears", Shape.EARS, ORANGE, false, 12),
            new Item("horns", Shape.HORNS, INK, false, 13),
            new Item("halo", Shape.HALO, CREAM, false, 14),
            new Item("pack", Shape.PACK, SAGE, false, 15),
            new Item("cell", Shape.PACK, INK, false, 16),
            new Item("wings", Shape.WINGS, BLUE, false, 17),
            new Item("wings-moth", Shape.WINGS, ORANGE, false, 18),
            new Item("scarf", Shape.SCARF, ORANGE, false, 19),
            new Item("santa", Shape.SANTA, ORANGE, true, 20),
            new Item("gift", Shape.GIFT, ORANGE, true, 21),
            new Item("gift-ice", Shape.GIFT, BLUE, true, 22),
            new Item("antlers", Shape.ANTLERS, ORANGE, true, 23),
            new Item("snow", Shape.TOP, INK, true, 24),
            new Item("spruce", Shape.TREE, SAGE, true, 25),
            new Item("star", Shape.STAR, CREAM, true, 26),
            new Item("winter-scarf", Shape.SCARF, BLUE, true, 27),
            new Item("snowflake", Shape.BAND, BLUE, true, 28),
            new Item("festive-halo", Shape.HALO, SAGE, true, 29)
    );
    private static final Wardrobe INSTANCE = new Wardrobe();
    private static Item preview;
    private final FeatureSetting head = setting(choice("head", false));
    private final FeatureSetting back = setting(choice("back", true));

    private Wardrobe() { super("wardrobe", Category.VISUALS, true); }
    private static FeatureSetting choice(String id, boolean body) {
        return FeatureSetting.choice(id, "darkiridium.wardrobe." + id, "none",
                Stream.concat(Stream.of("none"), CATALOG.stream().filter(i -> i.body() == body).map(Item::id)).toList()).hidden();
    }
    public static void register() { ClickGuiManager.get().register(INSTANCE); WardrobeLayer.register(); }
    public static Item head() { return find(INSTANCE.head); }
    public static Item back() { return find(INSTANCE.back); }
    private static Item find(FeatureSetting s) {
        if (!INSTANCE.isEnabled()) return null;
        return CATALOG.stream().filter(i -> i.id().equals(s.text())).findFirst().orElse(null);
    }
    public static boolean equipped(Item item) { return item == (item.body() ? back() : head()); }
    public static void toggle(Item item) throws IOException {
        ClickGuiManager.get().setSetting(INSTANCE, item.body() ? INSTANCE.back : INSTANCE.head,
                new JsonPrimitive(equipped(item) ? "none" : item.id()));
    }
    public static Item preview() { return preview; }
    public static void preview(Item item, Runnable draw) {
        Item previous = preview;
        preview = item;
        try { GlassesPreview.extract(1, draw); } finally { preview = previous; }
    }
}
