package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.cosmetic.GlassesState;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements GlassesState {
    @Unique private Wardrobe.Item darkiridium$head, darkiridium$back;
    @Override public Wardrobe.Item darkiridium$headItem() { return darkiridium$head; }
    @Override public Wardrobe.Item darkiridium$backItem() { return darkiridium$back; }
    @Override public void darkiridium$wardrobe(Wardrobe.Item head, Wardrobe.Item back) { darkiridium$head=head; darkiridium$back=back; }
    @Unique private boolean darkiridium$glasses;
    @Unique private float darkiridium$previewAlpha=1;
    @Override public boolean darkiridium$glasses() { return darkiridium$glasses; }
    @Override public void darkiridium$glasses(boolean visible) { darkiridium$glasses=visible; }
    @Override public float darkiridium$previewAlpha() { return darkiridium$previewAlpha; }
    @Override public void darkiridium$previewAlpha(float alpha) { darkiridium$previewAlpha=alpha; }
}
