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
        SANTA, GIFT, ANTLERS, TOP, TREE, STAR,
        BERET, MASK, FLOWER, EARPHONES, JETPACK, PANEL_WINGS, TAIL, SWORD, LANTERN, BEANIE, WREATH, CANDLE
    }
    public record Item(String id, Shape shape, int rgb, boolean seasonal, int variation) {
        public String label() { return "darkiridium.wardrobe.item." + id; }
        public boolean body() { return switch (shape) {
            case PACK, WINGS, SCARF, GIFT, JETPACK, PANEL_WINGS, TAIL, SWORD, LANTERN -> true;
            default -> false;
        }; }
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
            new Item("festive-halo", Shape.HALO, SAGE, true, 29),
            new Item("beret-rose", Shape.BERET, 0xA94C63, false, 30),
            new Item("beret-ink", Shape.BERET, INK, false, 31),
            new Item("beret-mint", Shape.BERET, SAGE, false, 32),
            new Item("beret-sand", Shape.BERET, 0xD6B970, false, 33),
            new Item("beret-slate", Shape.BERET, 0x7E6F92, false, 34),
            new Item("mask-onyx", Shape.MASK, 0x282136, false, 35),
            new Item("mask-ember", Shape.MASK, ORANGE, false, 36),
            new Item("mask-frost", Shape.MASK, 0xA8D9EC, false, 37),
            new Item("mask-violet", Shape.MASK, 0xB397F5, false, 38),
            new Item("mask-sage", Shape.MASK, SAGE, false, 39),
            new Item("bloom-violet", Shape.FLOWER, 0xB397F5, false, 40),
            new Item("bloom-rose", Shape.FLOWER, 0xA94C63, false, 41),
            new Item("bloom-gold", Shape.FLOWER, 0xD6B970, false, 42),
            new Item("bloom-ice", Shape.FLOWER, 0xA8D9EC, false, 43),
            new Item("bloom-sage", Shape.FLOWER, SAGE, false, 44),
            new Item("bloom-cream", Shape.FLOWER, PAPER, false, 45),
            new Item("phones-ink", Shape.EARPHONES, INK, false, 46),
            new Item("phones-violet", Shape.EARPHONES, 0xB397F5, false, 47),
            new Item("phones-steel", Shape.EARPHONES, GRAY, false, 48),
            new Item("phones-ember", Shape.EARPHONES, ORANGE, false, 49),
            new Item("jet-ember", Shape.JETPACK, ORANGE, false, 50),
            new Item("jet-violet", Shape.JETPACK, 0xB397F5, false, 51),
            new Item("jet-ice", Shape.JETPACK, 0xA8D9EC, false, 52),
            new Item("jet-gold", Shape.JETPACK, 0xD6B970, false, 53),
            new Item("panel-night", Shape.PANEL_WINGS, INK, false, 54),
            new Item("panel-violet", Shape.PANEL_WINGS, 0xB397F5, false, 55),
            new Item("panel-emerald", Shape.PANEL_WINGS, 0x52775C, false, 56),
            new Item("panel-frost", Shape.PANEL_WINGS, 0xA8D9EC, false, 57),
            new Item("panel-gold", Shape.PANEL_WINGS, 0xD6B970, false, 58),
            new Item("tail-fox", Shape.TAIL, ORANGE, false, 59),
            new Item("tail-wolf", Shape.TAIL, 0x7E6F92, false, 60),
            new Item("tail-ember", Shape.TAIL, 0xA94C63, false, 61),
            new Item("tail-violet", Shape.TAIL, 0xB397F5, false, 62),
            new Item("blade-night", Shape.SWORD, 0x282136, false, 63),
            new Item("blade-gold", Shape.SWORD, 0xD6B970, false, 64),
            new Item("blade-frost", Shape.SWORD, 0xA8D9EC, false, 65),
            new Item("blade-ember", Shape.SWORD, ORANGE, false, 66),
            new Item("lantern-amber", Shape.LANTERN, 0xD6B970, false, 67),
            new Item("lantern-violet", Shape.LANTERN, 0xB397F5, false, 68),
            new Item("lantern-sage", Shape.LANTERN, SAGE, false, 69),
            new Item("beanie-frost", Shape.BEANIE, 0xA8D9EC, true, 70),
            new Item("beanie-rose", Shape.BEANIE, 0xA94C63, true, 71),
            new Item("beanie-pine", Shape.BEANIE, 0x52775C, true, 72),
            new Item("wreath-holly", Shape.WREATH, 0x52775C, true, 73),
            new Item("wreath-ivory", Shape.WREATH, PAPER, true, 74),
            new Item("wreath-gold", Shape.WREATH, 0xD6B970, true, 75),
            new Item("candle-cream", Shape.CANDLE, PAPER, true, 76),
            new Item("candle-violet", Shape.CANDLE, 0xB397F5, true, 77),
            new Item("candle-amber", Shape.CANDLE, 0xD6B970, true, 78),
            new Item("candle-ice", Shape.CANDLE, 0xA8D9EC, true, 79)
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
