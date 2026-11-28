package com.example.darkiridium.client.feature;

/** Features own their behavior; the GUI, settings and binds share their persistent state. */
public interface ClientFeature {
    enum Category { VISUALS, UTILITY }
    String id();
    Category category();
    boolean isEnabled();
    void setEnabled(boolean enabled);
    default boolean defaultEnabled() { return false; }
    default int defaultBind() { return -1; }
    default java.util.List<FeatureSetting> settings() { return java.util.List.of(); }
    default String nameKey() { return "darkiridium.feature." + id() + ".name"; }
    default String descriptionKey() { return "darkiridium.feature." + id() + ".description"; }
}
