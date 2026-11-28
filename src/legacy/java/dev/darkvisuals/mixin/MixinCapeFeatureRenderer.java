package dev.darkvisuals.mixin;

import com.mojang.authlib.GameProfile;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.utility.Cape;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerInfo.class, priority = 2000)
public class MixinCapeFeatureRenderer {

    private static final Identifier CUSTOM_CAPE = Identifier.fromNamespaceAndPath("darkvisuals", "textures/newcape.png");

    @Shadow @Final private GameProfile profile;

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    public void onGetSkinTextures(CallbackInfoReturnable<PlayerSkin> cir) {
        if (darkvisuals.getInstance().getModuleManager().getModule(Cape.class).isToggled()) {
        PlayerSkin original = cir.getReturnValue();
        cir.setReturnValue(new PlayerSkin(
                original.body(),
                new dev.darkvisuals.compat.Textures.Asset(CUSTOM_CAPE),
                original.elytra(),
                original.model(),
                original.secure()
        ));
    }
    }
}

