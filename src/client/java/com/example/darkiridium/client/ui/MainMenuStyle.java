package com.example.darkiridium.client.ui;

final class MainMenuStyle {
    static final int BACKGROUND = 0xFF121019;
    static final int SURFACE = 0xFF1C1826;
    static final int RAISED = 0xFF282136;
    static final int DIVIDER = 0xFF443954;
    static final int CONTROL_BORDER = 0xFF7E6F92;
    static final int TEXT = 0xFFF2EEFA;
    static final int SECONDARY = 0xFFB9AEC9;
    static final int VIOLET = 0xFFB397F5;
    static final int SUCCESS = 0xFF9AC5A7;
    static final int ERROR = 0xFFF2A1B7;
    static final int BACKGROUND_TOP = IridiumUi.blend(BACKGROUND, SURFACE, .65f);

    record Layout(int left, int top, int width, int row, int gap, int group, int header, int logo, int footer,
                  boolean showScene, int secondaryStart, int exitStart) {
        int actionY(int action) {
            int extra = (secondaryStart > 0 && action >= secondaryStart ? group : 0)
                    + (exitStart > 0 && action >= exitStart ? group : 0);
            return top + header + action * (row + gap) + extra;
        }

        int dividerY(int beforeAction) {
            return actionY(beforeAction) - (gap + group) / 2;
        }
    }

    static Layout layout(int width, int height) {
        return layout(width, height, 6, 3, -1);
    }

    static Layout layout(int width, int height, int actions, int secondaryStart, int exitStart) {
        int leftBase = Math.max(12, Math.round(width * .075f / 4) * 4);
        int sceneSpan = Math.max(1, Math.min(216, width / 2 - leftBase));
        boolean showScene = width - (leftBase + sceneSpan + 24) >= 64;
        int span = showScene ? sceneSpan : Math.max(1, Math.min(216, width - 24));
        int left = showScene ? leftBase : Math.max(12, (width - span) / 2);

        int gap = height >= 300 ? 8 : height >= 225 ? 5 : 3;
        int group = gap + 2;
        int logo = height >= 300 ? 26 : 20;
        int header = height >= 300 ? 60 : height >= 225 ? 46 : 38;
        int footer = height - (height >= 300 ? 22 : 15);
        int available = footer - 12;
        int gaps = Math.max(0, actions - 1) * gap;
        int groups = (secondaryStart > 0 && secondaryStart < actions ? group : 0)
                + (exitStart > 0 && exitStart < actions ? group : 0);
        int row = Math.max(10, Math.min(30, (available - 8 - header - gaps - groups) / Math.max(1, actions)));
        int blockHeight = header + row * actions + gaps + groups;
        int top = Math.max(4, (available - blockHeight) / 2);
        return new Layout(left, top, span, row, gap, group, header, logo, footer, showScene, secondaryStart, exitStart);
    }

    private MainMenuStyle() {}
}
