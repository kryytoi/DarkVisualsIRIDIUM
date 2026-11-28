package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.api.Nameable;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.EnumSetting;
import meteordevelopment.orbit.EventHandler;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.component.CustomModelData;
import java.util.List;

/**
 * Custom Hammer — заменяет ванильную булаву (mace) на кастомные 3D модели:
 * Молот Тора / Молоток / Кувалда. Работает по той же схеме, что и CustomSwords:
 * встроенный ресурспак + CustomModelData (строка) в select-модели mace.
 */
public class CustomHammer extends Module {

    public enum Hammer implements Nameable {
        THOR("Молот Тора"),
        MALLET("Молоток"),
        SLEDGE("Кувалда");

        private final String ru;

        Hammer(String ru) { this.ru = ru; }

        @Override
        public String getName() { return ru; }
    }

    private final EnumSetting<Hammer> hammer =
            new EnumSetting<>("Молот", Hammer.THOR);

    private final BooleanSetting selfOnly =
            new BooleanSetting("Только своя рука", true);

    private static final Identifier PACK_ID = Identifier.fromNamespaceAndPath("darkvisuals", "darkvisuals_hammers");
    private static boolean packRegistered = false;

    public CustomHammer() {
        super("CustomHammer", Category.Render, "Заменяет булаву (mace) на свои 3D модели молотов");
        getSettings().add(hammer);
        getSettings().add(selfOnly);
        registerPackOnce();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        applyToHand();
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            ItemStack stack = mc.player.getMainHandItem();
            if (isMace(stack)) {
                stack.remove(DataComponents.CUSTOM_MODEL_DATA);
            }
        }
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        applyToHand();
    }

    private void applyToHand() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        ItemStack stack = mc.player.getMainHandItem();
        if (!isMace(stack)) return;

        String key = hammer.getValue().getName();
        CustomModelData data = new CustomModelData(
                List.of(), List.of(), List.of(key), List.of());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, data);
    }

    private boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.getItem() instanceof MaceItem;
    }

    private static synchronized void registerPackOnce() {
        if (packRegistered) return;
        packRegistered = true;

        var container = FabricLoader.getInstance()
                .getModContainer("darkiridium")
                .orElseThrow(() -> new IllegalStateException("[CustomHammer] Не найден mod container 'darkvisuals'"));

        ResourceManagerHelper.registerBuiltinResourcePack(PACK_ID, container, ResourcePackActivationType.ALWAYS_ENABLED);
    }
}
