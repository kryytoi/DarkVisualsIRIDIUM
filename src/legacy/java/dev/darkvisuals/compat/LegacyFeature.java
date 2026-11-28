package dev.darkvisuals.compat;

import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import dev.darkvisuals.modules.api.Module;
import java.util.List;

/** Keeps the original module API separate from the new GUI's feature API. */
public record LegacyFeature(Module module) implements ClientFeature {
    public String id() { return module.id(); }
    public Category category() { return module.category(); }
    public boolean isEnabled() { return module.isEnabled(); }
    public void setEnabled(boolean value) { module.setEnabled(value); }
    public String nameKey() { return module.nameKey(); }
    public String descriptionKey() { return module.descriptionKey(); }
    public int defaultBind() { return module.defaultBind(); }
    public List<FeatureSetting> settings() { return module.settings(); }
}
