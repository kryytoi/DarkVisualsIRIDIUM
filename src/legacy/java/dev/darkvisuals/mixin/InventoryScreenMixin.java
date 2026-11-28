package dev.darkvisuals.mixin;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.CustomInventory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {
    private InventoryScreenMixin(InventoryMenu handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
    }

    @Inject(method = "renderBg", at = @At("RETURN"))
    private void darkvisuals$drawCustomInventoryPanel(GuiGraphics context, float delta, int mouseX, int mouseY, CallbackInfo ci) {
        if (darkvisuals.getInstance() == null || darkvisuals.getInstance().getModuleManager() == null) return;

        CustomInventory module = darkvisuals.getInstance().getModuleManager().getModule(CustomInventory.class);
        if (module == null || !module.isToggled()) return;

        module.renderInventoryPanel(context, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }
}
