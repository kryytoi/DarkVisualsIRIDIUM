package com.example.darkiridium.client.feature;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FeatureRegistry {
    private final Map<String, ClientFeature> features = new LinkedHashMap<>();

    public void register(ClientFeature feature) {
        Objects.requireNonNull(feature);
        if (!feature.id().matches("[a-z][a-z0-9_.-]{0,63}") || feature.category() == null) {
            throw new IllegalArgumentException("Invalid feature metadata");
        }
        if (features.putIfAbsent(feature.id(), feature) != null) {
            throw new IllegalArgumentException("Duplicate feature: " + feature.id());
        }
    }

    public List<ClientFeature> features() { return List.copyOf(features.values()); }

    public Map<String, Boolean> snapshot() {
        Map<String, Boolean> states = new LinkedHashMap<>();
        features.forEach((id, feature) -> states.put(id, feature.isEnabled()));
        return states;
    }

    public void apply(Map<String, Boolean> states) {
        Map<String, Boolean> before = snapshot();
        try {
            features.forEach((id, feature) -> feature.setEnabled(states.getOrDefault(id,feature.defaultEnabled())));
        } catch (RuntimeException failure) {
            features.forEach((id, feature) -> {
                try { feature.setEnabled(before.get(id)); }
                catch (RuntimeException rollback) { failure.addSuppressed(rollback); }
            });
            throw failure;
        }
    }

    public Map<String,Map<String,com.google.gson.JsonElement>> snapshotSettings() {
        var result=new LinkedHashMap<String,Map<String,com.google.gson.JsonElement>>();
        features.forEach((id,feature)-> {
            var values=new LinkedHashMap<String,com.google.gson.JsonElement>();
            feature.settings().stream().filter(s->s.kind()!=FeatureSetting.Kind.ACTION).forEach(s->values.put(s.id(),s.json()));
            if(!values.isEmpty()) result.put(id,values);
        });
        return result;
    }
    public void applySettings(Map<String,Map<String,com.google.gson.JsonElement>> values) {
        var before=snapshotSettings();
        try { restoreSettings(values,true); }
        catch(RuntimeException failure) { restoreSettings(before,false); throw failure; }
    }
    private void restoreSettings(Map<String,Map<String,com.google.gson.JsonElement>> values,boolean resetMissing) {
        features.forEach((id,feature)->feature.settings().forEach(setting-> {
            var saved=values.get(id);
            try {
                if(saved!=null && saved.containsKey(setting.id())) setting.set(saved.get(setting.id()));
                else if(resetMissing) setting.reset();
            } catch (RuntimeException failure) {
                throw new IllegalArgumentException("Cannot restore "+id+"/"+setting.id()
                        +" value="+setting.json()+" choices="+setting.choices(),failure);
            }
        }));
    }
}
