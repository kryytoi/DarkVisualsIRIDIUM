package com.example.darkiridium.client.cosmetic;

public interface GlassesState {
    Wardrobe.Item darkiridium$headItem();
    Wardrobe.Item darkiridium$backItem();
    void darkiridium$wardrobe(Wardrobe.Item head, Wardrobe.Item back);
    boolean darkiridium$glasses();
    void darkiridium$glasses(boolean visible);
    float darkiridium$previewAlpha();
    void darkiridium$previewAlpha(float alpha);
}
