package dev.darkvisuals.client.util.notify;
public record Notify(NotifyIcon icon,String message,long delay) {
    public String getNotify() { return message; }
}
