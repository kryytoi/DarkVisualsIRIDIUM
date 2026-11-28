package com.example.darkiridium.client.feature;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseFeature implements ClientFeature {
    private final String id;
    private final Category category;
    private final boolean defaultEnabled;
    private boolean enabled;
    private final List<FeatureSetting> settings=new ArrayList<>();

    protected BaseFeature(String id,Category category) { this(id,category,false); }
    protected BaseFeature(String id,Category category,boolean defaultEnabled) {
        this.id=id; this.category=category; this.defaultEnabled=defaultEnabled; this.enabled=defaultEnabled;
    }
    protected final FeatureSetting setting(FeatureSetting value) {
        if(settings.stream().anyMatch(s->s.id().equals(value.id()))) throw new IllegalArgumentException("Duplicate setting");
        settings.add(value); return value;
    }
    @Override public final String id() { return id; }
    @Override public final Category category() { return category; }
    @Override public final boolean defaultEnabled() { return defaultEnabled; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public void setEnabled(boolean value) {
        if(enabled==value) return;
        if(value) onEnable(); else onDisable();
        enabled=value;
    }
    @Override public List<FeatureSetting> settings() { return List.copyOf(settings); }
    protected void onEnable() {}
    protected void onDisable() {}
}
