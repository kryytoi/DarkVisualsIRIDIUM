package dev.darkvisuals.compat;

import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

public final class Textures {
    private Textures() {}
    public static int id(AbstractTexture texture) { return TextureIds.id(texture.getTextureView()); }
    public record Asset(Identifier id) implements ClientAsset.Texture {
        public Identifier texturePath() { return id; }
    }
}
