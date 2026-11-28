package dev.darkvisuals.client.managers;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiTheme;
import java.awt.Color;
import java.util.*;

public final class ThemeManager {
    private static final ThemeManager INSTANCE=new ThemeManager();
    private final Set<ThemeChangeListener> listeners=new LinkedHashSet<>();
    private GuiTheme previous;
    public static ThemeManager getInstance() { return INSTANCE; }
    public interface Theme {
        Color getBackgroundColor(); Color getBorderColor(); Color getTextColor();
        Color getAccentColor(); Color getSecondaryBackgroundColor(); String getName();
    }
    public interface ThemeChangeListener { void onThemeChanged(Theme theme); }
    private record CurrentTheme(GuiTheme theme) implements Theme {
        public Color getBackgroundColor() { return new Color(theme.accent(),true); }
        public Color getBorderColor() { return new Color(theme.outline(),true); }
        public Color getTextColor() { return new Color(theme.text(),true); }
        public Color getAccentColor() { return new Color(theme.accent(),true); }
        public Color getSecondaryBackgroundColor() { return new Color(theme.surface(),true); }
        public String getName() { return theme.name(); }
    }
    public Theme getCurrentTheme() { return new CurrentTheme(ClickGuiManager.get().theme()); }
    public Color getThemeColor() { return getCurrentTheme().getAccentColor(); }
    public void addThemeChangeListener(ThemeChangeListener listener) { listeners.add(listener); }
    public void removeThemeChangeListener(ThemeChangeListener listener) { listeners.remove(listener); }
    public void tick() {
        GuiTheme selected=ClickGuiManager.get().theme();
        if(selected.equals(previous)) return;
        previous=selected; Theme current=new CurrentTheme(selected);
        List.copyOf(listeners).forEach(listener->listener.onThemeChanged(current));
        dev.darkvisuals.darkvisuals.post(new dev.darkvisuals.client.events.impl.EventThemeChanged(current));
    }
}
