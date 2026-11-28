package com.example.darkiridium.client.ui;

final class MainMenuStyle {
    static final int BACKGROUND = 0xFF121019;
    static final int SURFACE = 0xFF1C1826;
    static final int RAISED = 0xFF282136;
    static final int DIVIDER = 0xFF443954;
    static final int TEXT = 0xFFF2EEFA;
    static final int SECONDARY = 0xFFB9AEC9;
    static final int VIOLET = 0xFFB397F5;
    static final int BACKGROUND_TOP = IridiumUi.blend(BACKGROUND, SURFACE, .65f);

    record Layout(int left, int top, int width, int row, int gap, int group, int header, int logo, int footer) {
        int actionY(int action) {
            return top + header + action * (row + gap) + (action >= 3 ? group : 0);
        }
    }

    static Layout layout(int width, int height) {
        int left = Math.max(12, Math.round(width * .075f / 4) * 4);
        int span = Math.max(1, Math.min(216, width / 2 - left));
        int gap = height >= 300 ? 8 : height >= 225 ? 6 : 4;
        int group = gap + 2;
        int logo = height >= 300 ? 26 : 20;
        int header = height >= 300 ? 60 : height >= 225 ? 48 : 40;
        int footer = height - (height >= 300 ? 22 : 15);
        int available = footer - 12;
        int row = Math.max(10, Math.min(30, (available - 8 - header - 5 * gap - group) / 6));
        int blockHeight = header + row * 6 + gap * 5 + group;
        int top = Math.max(4, (available - blockHeight) / 2);
        return new Layout(left, top, span, row, gap, group, header, logo, footer);
    }

    private MainMenuStyle() {}
}
