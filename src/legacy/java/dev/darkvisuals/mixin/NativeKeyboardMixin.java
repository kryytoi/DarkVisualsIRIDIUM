package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventKey;
import dev.darkvisuals.modules.impl.render.*;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(KeyboardHandler.class)
public class NativeKeyboardMixin {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void key(long window,int action,KeyEvent key,CallbackInfo ci) {
        var modules=darkvisuals.getInstance().getModuleManager();
        var view=modules.getModule(ViewModel.class);
        if(view!=null && view.isConfiguring()) {
            if(key.key()==GLFW.GLFW_KEY_ESCAPE && action==GLFW.GLFW_PRESS) { view.closeConfig(); ci.cancel(); return; }
            if(key.key()==GLFW.GLFW_KEY_TAB && action==GLFW.GLFW_PRESS) { view.toggleEditedHand(); ci.cancel(); return; }
            if(view.isBlockedMovementKey(key.key(),key.scancode())) { ci.cancel(); return; }
        }
        if(net.minecraft.client.Minecraft.getInstance().screen==null)
            darkvisuals.post(new EventKey(key.key(),action,key.modifiers()));
        var better=modules.getModule(BetterMinecraft.class);
        if(better!=null && better.isToggled()) {
            if(key.key()==GLFW.GLFW_KEY_F5 && action==GLFW.GLFW_PRESS) better.getThirdPersonAnimation().reset();
            if(key.key()==GLFW.GLFW_KEY_TAB && better.smoothTab.getValue()) {
                better.setTabPressed(action!=GLFW.GLFW_RELEASE); better.getTabOpenAnimation().reset();
                better.getTabOpenAnimation().update(action!=GLFW.GLFW_RELEASE);
            }
        }
    }
}
