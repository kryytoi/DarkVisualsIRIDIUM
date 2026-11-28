package dev.darkvisuals.client.events.impl;

import dev.darkvisuals.client.events.Event;
import dev.darkvisuals.modules.settings.Setting;

public final class EventSettingChange extends Event {
    private final Setting<?> setting;
    public EventSettingChange(Setting<?> setting) { this.setting=setting; }
    public Setting<?> getSetting() { return setting; }
}
