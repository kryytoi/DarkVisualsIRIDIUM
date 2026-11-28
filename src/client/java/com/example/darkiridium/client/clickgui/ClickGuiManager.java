package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureRegistry;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class ClickGuiManager {
    private static final class Instance {
        static final ClickGuiManager VALUE = new ClickGuiManager(new ClickGuiStore(
                FabricLoader.getInstance().getConfigDir().resolve("darkiridium/clickgui")));
    }
    private final ClickGuiStore store;
    private final FeatureRegistry features = new FeatureRegistry();
    private ClickGuiStore.Preferences preferences = ClickGuiStore.Preferences.defaults();
    private boolean initialized, loadFailed;
    private final java.util.Set<String> activatedByBind=new java.util.LinkedHashSet<>();
    private final List<java.util.function.BiConsumer<ClientFeature,Boolean>> toggleListeners=new ArrayList<>();

    public ClickGuiManager(ClickGuiStore store) { this.store = store; }
    public static ClickGuiManager get() { return Instance.VALUE; }
    public FeatureRegistry features() { return features; }
    public boolean loadFailed() { return loadFailed; }

    public void initialize() {
        if (initialized) return;
        initialized = true;
        var previousSettings=features.snapshotSettings();
        var previousStates=features.snapshot();
        try {
            var loaded = store.load();
            features.applySettings(loaded.current().settings());
            features.apply(loaded.current().features());
            preferences = loaded;
        } catch (IOException | RuntimeException failure) {
            try { features.applySettings(previousSettings); features.apply(previousStates); }
            catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            loadFailed = true;
            Darkiridium.LOGGER.warn("Could not load ClickGUI preferences", failure);
        }
    }

    public void register(ClientFeature feature) {
        features.register(feature);
        if (initialized) {
            var saved=preferences.current().settings().get(feature.id());
            if(saved!=null) feature.settings().forEach(s->{ if(saved.containsKey(s.id())) s.set(saved.get(s.id())); });
            feature.setEnabled(preferences.current().features().getOrDefault(feature.id(),feature.defaultEnabled()));
        }
    }

    public List<GuiTheme> themes() {
        List<GuiTheme> themes = new ArrayList<>(GuiTheme.BUILTINS);
        themes.addAll(preferences.themes());
        return List.copyOf(themes);
    }
    public GuiTheme theme() { return themes().stream().filter(t -> t.id().equals(preferences.current().theme()))
            .findFirst().orElse(GuiTheme.BUILTINS.getFirst()); }
    public List<WorldMarker> markers() { return preferences.markers(); }
    public GuiStyle style() { return preferences.current().style(); }
    public boolean glassesEnabled() { return preferences.current().glasses(); }
    public List<String> configs() throws IOException { return store.configs(); }

    private ClickGuiStore.Configuration snapshot() {
        var states = new LinkedHashMap<>(preferences.current().features());
        states.putAll(features.snapshot());
        var settings=new LinkedHashMap<>(preferences.current().settings());
        settings.putAll(features.snapshotSettings());
        return new ClickGuiStore.Configuration(states, preferences.current().theme(), style(), glassesEnabled(),
                preferences.current().binds(),settings);
    }
    private void writable() throws IOException { if (loadFailed) throw new IOException("Repair preferences.json before saving"); }
    private void commit(ClickGuiStore.Preferences next) throws IOException {
        writable(); store.save(next); preferences = next;
    }
    public void saveConfig(String name) throws IOException { writable(); store.saveConfig(name, snapshot()); }
    public void deleteConfig(String name) throws IOException { store.deleteConfig(name); }
    public void loadConfig(String name) throws IOException {
        writable();
        var loaded = store.loadConfig(name);
        var before = features.snapshot();
        var previousSettings=features.snapshotSettings();
        try {
            features.applySettings(loaded.settings());
            features.apply(loaded.features());
            commit(new ClickGuiStore.Preferences(loaded, preferences.themes(), preferences.markers()));
        }
        catch (IOException|RuntimeException failure) {
            try { features.applySettings(previousSettings); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            try { features.apply(before); } catch (RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
        activatedByBind.clear();
    }
    public void toggle(ClientFeature feature) throws IOException {
        toggle(feature,false);
    }
    public void toggleFromBind(ClientFeature feature) throws IOException { toggle(feature,true); }
    private void toggle(ClientFeature feature,boolean fromBind) throws IOException {
        writable();
        boolean before = feature.isEnabled();
        try {
            feature.setEnabled(!before);
            commit(new ClickGuiStore.Preferences(snapshot(), preferences.themes(), preferences.markers()));
        } catch (IOException | RuntimeException failure) {
            try { feature.setEnabled(before); } catch (RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
        if(fromBind && feature.isEnabled()) activatedByBind.add(feature.id()); else activatedByBind.remove(feature.id());
        toggleListeners.forEach(listener->{
            try { listener.accept(feature,feature.isEnabled()); }
            catch(RuntimeException failure) { Darkiridium.LOGGER.warn("Feature toggle listener failed",failure); }
        });
    }
    public void onToggle(java.util.function.BiConsumer<ClientFeature,Boolean> listener) { toggleListeners.add(listener); }
    public int bind(ClientFeature feature) { return preferences.current().binds().getOrDefault(feature.id(),feature.defaultBind()); }
    public List<ClientFeature> activeBinds() { return features.features().stream()
            .filter(f->f.isEnabled() && bind(f)>=0 && activatedByBind.contains(f.id())).toList(); }
    public void setBind(ClientFeature feature,int key) throws IOException {
        if(key < -1 || key > 348) throw new IllegalArgumentException("Invalid key");
        if(!features.features().contains(feature)) throw new IllegalArgumentException("Unregistered feature");
        var current=snapshot(); var binds=new LinkedHashMap<>(current.binds());
        binds.put(feature.id(),key);
        commit(new ClickGuiStore.Preferences(new ClickGuiStore.Configuration(current.features(),current.theme(),current.style(),
                current.glasses(),binds,current.settings()),preferences.themes(),preferences.markers()));
    }
    public void setSetting(ClientFeature feature,com.example.darkiridium.client.feature.FeatureSetting setting,
                           com.google.gson.JsonElement value) throws IOException {
        if(!feature.settings().contains(setting)) throw new IllegalArgumentException("Unknown setting");
        var previous=setting.json();
        try { setting.set(value); commit(new ClickGuiStore.Preferences(snapshot(),preferences.themes(),preferences.markers())); }
        catch(IOException|RuntimeException failure) { setting.set(previous); throw failure; }
    }
    public void saveSettings() throws IOException { commit(new ClickGuiStore.Preferences(snapshot(),preferences.themes(),preferences.markers())); }
    public void selectTheme(GuiTheme theme) throws IOException {
        if (themes().stream().noneMatch(t -> t.equals(theme))) throw new IllegalArgumentException("Unknown theme");
        commit(new ClickGuiStore.Preferences(snapshot().withTheme(theme.id()),
                preferences.themes(), preferences.markers()));
    }
    public void addTheme(GuiTheme theme) throws IOException {
        var themes = new ArrayList<>(preferences.themes()); themes.add(theme);
        commit(new ClickGuiStore.Preferences(snapshot().withTheme(theme.id()),
                themes, preferences.markers()));
    }
    public void deleteTheme(GuiTheme theme) throws IOException {
        if (theme.builtin()) throw new IllegalArgumentException("Built-in themes cannot be deleted");
        var themes = new ArrayList<>(preferences.themes()); themes.remove(theme);
        String selected = preferences.current().theme().equals(theme.id()) ? "iridium" : preferences.current().theme();
        commit(new ClickGuiStore.Preferences(snapshot().withTheme(selected), themes, preferences.markers()));
    }
    public void selectStyle(GuiStyle style) throws IOException {
        if (style == null) throw new IllegalArgumentException("Missing style");
        commit(new ClickGuiStore.Preferences(snapshot().withStyle(style),
                preferences.themes(), preferences.markers()));
    }
    public void toggleGlasses() throws IOException {
        commit(new ClickGuiStore.Preferences(snapshot().withGlasses(!glassesEnabled()),
                preferences.themes(), preferences.markers()));
    }
    public void addMarker(WorldMarker marker) throws IOException {
        var markers = new ArrayList<>(preferences.markers()); markers.add(marker);
        commit(new ClickGuiStore.Preferences(snapshot(), preferences.themes(), markers));
    }
    public void toggleMarker(WorldMarker marker) throws IOException {
        var markers = new ArrayList<>(preferences.markers());
        int index = markers.indexOf(marker);
        if (index < 0) throw new IllegalArgumentException("Unknown marker");
        markers.set(index, marker.toggle());
        commit(new ClickGuiStore.Preferences(snapshot(), preferences.themes(), markers));
    }
    public void deleteMarker(WorldMarker marker) throws IOException {
        var markers = new ArrayList<>(preferences.markers()); markers.remove(marker);
        commit(new ClickGuiStore.Preferences(snapshot(), preferences.themes(), markers));
    }
}
