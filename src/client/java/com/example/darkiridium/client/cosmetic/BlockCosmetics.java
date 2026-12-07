package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.example.darkiridium.client.ui.IridiumUi;

import java.util.List;
import java.util.stream.Stream;

/** Client-side skins for crafting tables and furnaces, painted over the vanilla blocks. */
public final class BlockCosmetics extends BaseFeature {
    private static final String NONE = "none";

    public record Variant(String id, String name) {}

    /** Mirrors the ids written by the Blender export in {@code assets/darkiridium/block_cosmetics.json}. */
    public static final List<Variant> VARIANTS = List.of(
            new Variant("bone", "Костяной"),
            new Variant("nether", "Адский"),
            new Variant("ice", "Ледяной"),
            new Variant("iridium", "Иридиевый"),
            new Variant("forest", "Лесной"),
            new Variant("royal", "Королевский"),
            new Variant("ender", "Эндер"),
            new Variant("newyear", "Новогодний"),
            new Variant("steampunk", "Стимпанк"),
            new Variant("pumpkin", "Тыквенный"));

    private static final BlockCosmetics INSTANCE = new BlockCosmetics();

    private final FeatureSetting workbench = setting(choose("workbench", "darkiridium.blocks.workbench"));
    private final FeatureSetting furnace = setting(choose("furnace", "darkiridium.blocks.furnace"));

    private BlockCosmetics() {
        super("block-cosmetics", Category.VISUALS, false);
    }

    private static FeatureSetting choose(String id, String label) {
        return FeatureSetting.choice(id, label, NONE,
                        Stream.concat(Stream.of(NONE), VARIANTS.stream().map(Variant::id)).toList())
                .choiceLabels(BlockCosmetics::label);
    }

    private static String label(String value) {
        return IridiumUi.tr(NONE.equals(value) ? "darkiridium.blocks.none" : "darkiridium.blocks.variant." + value)
                .getString();
    }

    public static void register() {
        ClickGuiManager.get().register(INSTANCE);
    }

    /** The variant skinned onto crafting tables, or null when the skin is off. */
    public static Variant workbench() {
        return find(INSTANCE.workbench);
    }

    /** The variant skinned onto furnaces, or null when the skin is off. */
    public static Variant furnace() {
        return find(INSTANCE.furnace);
    }

    private static Variant find(FeatureSetting setting) {
        if (!INSTANCE.isEnabled()) return null;
        String value = setting.text();
        if (NONE.equals(value)) return null;
        return VARIANTS.stream().filter(v -> v.id().equals(value)).findFirst().orElse(null);
    }
}
