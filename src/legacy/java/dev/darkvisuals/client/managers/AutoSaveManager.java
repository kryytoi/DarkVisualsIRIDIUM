package dev.darkvisuals.client.managers;

public final class AutoSaveManager {
    public void scheduleAutoSave() {
        net.minecraft.client.Minecraft.getInstance().execute(()-> {
            try { com.example.darkiridium.client.clickgui.ClickGuiManager.get().saveSettings(); }
            catch(java.io.IOException failure) { com.example.darkiridium.Darkiridium.LOGGER.warn("Could not save module settings",failure); }
        });
    }
}
