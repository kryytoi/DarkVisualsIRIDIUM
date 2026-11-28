package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventMouse;
import dev.darkvisuals.modules.impl.render.ViewModel;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(MouseHandler.class)
public class NativeMouseMixin {
    @Inject(method="onButton",at=@At("HEAD"),cancellable=true)
    private void button(long window,MouseButtonInfo button,int action,CallbackInfo ci) {
        if(net.minecraft.client.Minecraft.getInstance().screen==null) darkvisuals.post(new EventMouse(button.button(),action));
        var view=darkvisuals.getInstance().getModuleManager().getModule(ViewModel.class);
        if(view!=null && view.isConfiguring()) { view.handleMouseButton(button.button(),action); ci.cancel(); }
    }
    @Inject(method="onMove",at=@At("HEAD"),cancellable=true)
    private void move(long window,double x,double y,CallbackInfo ci) {
        var view=darkvisuals.getInstance().getModuleManager().getModule(ViewModel.class);
        if(view!=null && view.isConfiguring()) { view.handleCursorPos(x,y); ci.cancel(); }
    }
    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void scroll(long window,double x,double y,CallbackInfo ci) {
        var view=darkvisuals.getInstance().getModuleManager().getModule(ViewModel.class);
        if(view!=null && view.isConfiguring()) { view.handleScroll(y); ci.cancel(); }
    }
}
