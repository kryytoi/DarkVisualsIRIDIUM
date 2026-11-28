package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.client.feature.ClientFeature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiStoreTest {
    @TempDir Path directory;
    private ClickGuiStore store() { return new ClickGuiStore(directory.resolve("clickgui")); }

    @Test void reloadsCustomThemesAndWorldScopedMarkersWithoutTouchingAccounts() throws IOException {
        Files.writeString(directory.resolve("accounts.json"), "original-account-data");
        var theme = GuiTheme.custom("Моя тема", "#8034ED", "#121218");
        var marker = WorldMarker.create("Дом", "local:world-a", "minecraft:overworld", 10, 64, -30, theme.accent());
        var preferences = new ClickGuiStore.Preferences(new ClickGuiStore.Configuration(Map.of("future-feature", true), theme.id()),
                List.of(theme), List.of(marker));
        store().save(preferences);
        assertEquals(preferences, store().load());
        assertTrue(marker.belongsTo("local:world-a", "minecraft:overworld"));
        assertFalse(marker.belongsTo("local:world-b", "minecraft:overworld"));
        assertFalse(marker.belongsTo("local:world-a", "minecraft:the_nether"));
        assertFalse(marker.toggle().visible());
        assertEquals("original-account-data", Files.readString(directory.resolve("accounts.json")));
        try (var files = Files.list(directory.resolve("clickgui"))) { assertEquals(1, files.count()); }
    }

    @Test void configsSaveLoadAndDeleteIndependentlyFromCurrentPreferences() throws IOException {
        store().save(ClickGuiStore.Preferences.defaults());
        var config = new ClickGuiStore.Configuration(Map.of("future-feature", true), "frost");
        store().saveConfig("Тест 1", config);
        assertEquals(List.of("Тест 1"), store().configs());
        assertEquals(config, store().loadConfig("Тест 1"));
        assertEquals(ClickGuiStore.Preferences.defaults(), store().load());
        store().deleteConfig("Тест 1");
        assertTrue(store().configs().isEmpty());
        assertThrows(IOException.class, () -> store().loadConfig("Тест 1"));
    }

    @Test void rejectsPathsReservedNamesAndCorruptData() throws IOException {
        for (String name : new String[]{"../outside", "a/b", "a\\b", "CON", "nul", "a.", "", "a".repeat(33)}) {
            assertFalse(ClickGuiStore.validName(name), name);
            assertThrows(IllegalArgumentException.class, () -> store().saveConfig(name, ClickGuiStore.Preferences.defaults().current()));
        }
        Files.createDirectories(directory.resolve("clickgui"));
        Path file = directory.resolve("clickgui/preferences.json");
        for (String data : new String[]{"{broken", "null", "{}", "{\"current\":{\"features\":{},\"theme\":\"iridium\"},\"themes\":null,\"markers\":[]}"}) {
            Files.writeString(file, data);
            assertThrows(IOException.class, () -> store().load());
        }
        Files.writeString(file, "x".repeat(262_145));
        assertThrows(IOException.class, () -> store().load());
    }

    @Test void failedPreferenceWriteRollsBackFeatureStatesDuringConfigLoad() throws IOException {
        var manager = new ClickGuiManager(store()); manager.initialize();
        var feature = new TestFeature("visual-test"); manager.register(feature);
        store().saveConfig("Enabled", new ClickGuiStore.Configuration(Map.of(feature.id(), true), "frost"));
        Files.createDirectory(directory.resolve("clickgui/preferences.json"));
        Files.writeString(directory.resolve("clickgui/preferences.json/keep.txt"), "preserve");
        assertThrows(IOException.class, () -> manager.loadConfig("Enabled"));
        assertFalse(feature.isEnabled());
        assertEquals("iridium", manager.theme().id());
    }

    @Test void managerRestoresRegisteredFeaturesAndKeepsMarkersWhenLoadingConfigs() throws IOException {
        var theme = GuiTheme.custom("Custom", "#50CCAA", "#101014");
        var marker = WorldMarker.create("Home", "world", "minecraft:overworld", 0, 64, 0, theme.accent());
        store().save(new ClickGuiStore.Preferences(new ClickGuiStore.Configuration(Map.of("visual-test", true), theme.id()),
                List.of(theme), List.of(marker)));
        var manager = new ClickGuiManager(store()); manager.initialize();
        var feature = new TestFeature("visual-test"); manager.register(feature);
        assertTrue(feature.isEnabled());
        manager.saveConfig("Enabled"); manager.toggle(feature); assertFalse(feature.isEnabled());
        manager.selectTheme(GuiTheme.BUILTINS.getFirst());
        manager.loadConfig("Enabled");
        assertTrue(feature.isEnabled()); assertEquals(theme, manager.theme()); assertEquals(List.of(marker), manager.markers());
        manager.deleteTheme(theme); assertEquals("iridium", manager.theme().id());
        assertThrows(IllegalArgumentException.class, () -> manager.deleteTheme(GuiTheme.BUILTINS.getFirst()));
    }

    @Test void invalidPreferencesArePreservedAndBlockSubsequentWrites() throws IOException {
        Files.createDirectories(directory.resolve("clickgui"));
        Path path = directory.resolve("clickgui/preferences.json");
        Files.writeString(path, "broken-original-data");
        var manager = new ClickGuiManager(store()); manager.initialize();
        assertTrue(manager.loadFailed());
        assertThrows(IOException.class, () -> manager.selectTheme(GuiTheme.BUILTINS.get(1)));
        assertEquals("broken-original-data", Files.readString(path));
    }

    @Test void stylesAndCosmeticsSurviveThemeChangesConfigLoadingAndRestart() throws IOException {
        var manager=new ClickGuiManager(store()); manager.initialize();
        manager.selectStyle(GuiStyle.LIQUID_GLASS); manager.toggleGlasses();
        manager.selectTheme(GuiTheme.BUILTINS.get(2));
        var custom=GuiTheme.custom("Purple","#8034ED","#101018"); manager.addTheme(custom); manager.deleteTheme(custom);
        assertEquals(GuiStyle.LIQUID_GLASS,manager.style()); assertTrue(manager.glassesEnabled());
        manager.saveConfig("Glass"); manager.selectStyle(GuiStyle.DEFAULT); manager.toggleGlasses();
        manager.loadConfig("Glass");
        var restarted=new ClickGuiManager(store()); restarted.initialize();
        assertEquals(GuiStyle.LIQUID_GLASS,restarted.style()); assertTrue(restarted.glassesEnabled());
    }
    @Test void oldPreferencesAndConfigsDefaultToTheOriginalStyle() throws IOException {
        Files.createDirectories(directory.resolve("clickgui/configs"));
        Files.writeString(directory.resolve("clickgui/preferences.json"),"{\"current\":{\"features\":{},\"theme\":\"frost\"},\"themes\":[],\"markers\":[]}");
        Files.writeString(directory.resolve("clickgui/configs/Old.json"),"{\"features\":{},\"theme\":\"iridium\"}");
        var manager=new ClickGuiManager(store()); manager.initialize();
        assertFalse(manager.loadFailed()); assertEquals(GuiStyle.DEFAULT,manager.style()); assertFalse(manager.glassesEnabled());
        manager.selectStyle(GuiStyle.LIQUID_GLASS); manager.toggleGlasses(); manager.loadConfig("Old");
        assertEquals(GuiStyle.DEFAULT,manager.style()); assertFalse(manager.glassesEnabled());
    }
    @Test void failedWritesKeepThePreviousStyleAndCosmetic() throws IOException {
        var manager=new ClickGuiManager(store()); manager.initialize();
        Files.createDirectories(directory.resolve("clickgui/preferences.json"));
        Files.writeString(directory.resolve("clickgui/preferences.json/keep.txt"),"preserve");
        assertThrows(IOException.class,()->manager.selectStyle(GuiStyle.LIQUID_GLASS));
        assertThrows(IOException.class,manager::toggleGlasses);
        assertEquals(GuiStyle.DEFAULT,manager.style()); assertFalse(manager.glassesEnabled());
    }
    @Test void bindsSettingsAndCoordinatesSurviveConfigAndThemeChanges() throws IOException {
        var manager=new ClickGuiManager(store());
        var feature=new SettingsFeature(); manager.register(feature); manager.initialize();
        assertTrue(feature.isEnabled());
        manager.setBind(feature,75);
        manager.setSetting(feature,feature.scale,new com.google.gson.JsonPrimitive(1.4));
        manager.selectStyle(GuiStyle.LIQUID_GLASS); manager.selectTheme(GuiTheme.BUILTINS.get(1));
        manager.saveConfig("HUD"); manager.setBind(feature,80);
        manager.setSetting(feature,feature.scale,new com.google.gson.JsonPrimitive(.7));
        manager.loadConfig("HUD");
        var restarted=new ClickGuiManager(store()); var restored=new SettingsFeature();
        restarted.register(restored); restarted.initialize();
        assertEquals(75,restarted.bind(restored)); assertEquals(1.4,restored.scale.number());
    }
    @Test void keybindListTracksOnlySuccessfulTogglesThroughBinds() throws IOException {
        var manager=new ClickGuiManager(store()); manager.initialize();
        var feature=new TestFeature("bound-feature"); manager.register(feature); manager.setBind(feature,75);
        manager.toggle(feature); assertTrue(manager.activeBinds().isEmpty());
        manager.toggleFromBind(feature); assertTrue(manager.activeBinds().isEmpty());
        manager.toggleFromBind(feature); assertEquals(List.of(feature),manager.activeBinds());
        manager.toggle(feature); assertTrue(manager.activeBinds().isEmpty());
    }
    @Test void failedConfigWriteRestoresSettingsAndBind() throws IOException {
        var manager=new ClickGuiManager(store()); var feature=new SettingsFeature();
        manager.register(feature); manager.initialize(); manager.setBind(feature,70);
        store().saveConfig("Changed",new ClickGuiStore.Configuration(Map.of(feature.id(),false),"frost",GuiStyle.DEFAULT,false,
                Map.of(feature.id(),80),Map.of(feature.id(),Map.of("scale",new com.google.gson.JsonPrimitive(1.8)))));
        Files.delete(directory.resolve("clickgui/preferences.json"));
        Files.createDirectory(directory.resolve("clickgui/preferences.json"));
        Files.writeString(directory.resolve("clickgui/preferences.json/keep.txt"),"preserve");
        assertThrows(IOException.class,()->manager.loadConfig("Changed"));
        assertTrue(feature.isEnabled()); assertEquals(1,feature.scale.number()); assertEquals(70,manager.bind(feature));
    }
    private static final class SettingsFeature extends com.example.darkiridium.client.feature.BaseFeature {
        final com.example.darkiridium.client.feature.FeatureSetting scale;
        SettingsFeature() {
            super("hud-test",Category.VISUALS,true);
            scale=setting(com.example.darkiridium.client.feature.FeatureSetting.number("scale","Scale",1,.5,2,.1));
        }
    }
    private static final class TestFeature implements ClientFeature {
        private final String id;
        private boolean enabled;
        TestFeature(String id) { this.id = id; }
        @Override public String id() { return id; }
        @Override public Category category() { return Category.VISUALS; }
        @Override public boolean isEnabled() { return enabled; }
        @Override public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }
}
