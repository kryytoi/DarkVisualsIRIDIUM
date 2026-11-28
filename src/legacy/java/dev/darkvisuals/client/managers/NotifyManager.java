package dev.darkvisuals.client.managers;
public final class NotifyManager {
    public void add(dev.darkvisuals.client.util.notify.Notify notification) {
        com.example.darkiridium.client.hud.HudRenderer.notify(notification.getNotify());
    }
}
