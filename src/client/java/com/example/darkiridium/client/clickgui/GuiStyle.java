package com.example.darkiridium.client.clickgui;

public enum GuiStyle {
    DEFAULT("Default"), LIQUID_GLASS("Liquid Glass");
    private final String label;
    GuiStyle(String label) { this.label = label; }
    public String label() { return label; }
}
