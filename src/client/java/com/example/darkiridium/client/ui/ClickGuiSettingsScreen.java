package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.GuiStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import java.io.IOException;

final class ClickGuiSettingsScreen extends AnimatedClickGuiScreen {
    private final ClickGuiScreen parent;
    private ClickGuiLayout.Rect panel;
    private float unit;
    private boolean closeGame;
    private String error;
    ClickGuiSettingsScreen(ClickGuiScreen parent) {
        super(IridiumUi.tr("darkiridium.clickgui.settings")); this.parent=parent;
    }
    @Override protected void init() {
        float w=Math.min(360,Math.min(width*.76f,height*.76f*360/208)); unit=w/360;
        panel=new ClickGuiLayout.Rect((width-w)/2,(height-208*unit)/2,w,208*unit); motionBounds(panel);
        for(int i=0;i<GuiStyle.values().length;i++) {
            var style=GuiStyle.values()[i];
            var rect=new ClickGuiLayout.Rect(panel.x()+(20+i*164)*unit,panel.y()+76*unit,156*unit,36*unit);
            var button=new ClickGuiButton(rect.ix(),rect.iy(),rect.iw(),rect.ih(),IridiumUi.text(style.label()),null,
                    parent.manager()::theme,()->parent.manager().style()==style,false,()->select(style))
                    .reference(rect,unit*1.75f,ClickGuiButton.Presentation.ROW);
            button.active=!parent.manager().loadFailed(); addRenderableWidget(button);
        }
        var close=new ClickGuiLayout.Rect(panel.right()-48*unit,panel.y()+16*unit,28*unit,28*unit);
        var back=addRenderableWidget(new ClickGuiButton(close.ix(),close.iy(),close.iw(),close.ih(),IridiumUi.tr("gui.back"),"back",
                parent.manager()::theme,()->false,false,this::onClose).reference(close,unit*1.75f,ClickGuiButton.Presentation.ICON));
        back.setTooltip(Tooltip.create(back.getMessage()));
    }
    private void select(GuiStyle style) {
        try { parent.manager().selectStyle(style); error=null; }
        catch(IOException failure) { error="darkiridium.clickgui.write_error"; Darkiridium.LOGGER.warn("Could not save ClickGUI style",failure); }
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta) {
        renderFrame(graphics,mouseX,mouseY,(mx,my)-> {
            var theme=parent.manager().theme();
            ClickGuiDrawing.rounded(graphics,panel,unit*1.2f,"window",theme.background(),theme.frameOutline());
            ClickGuiText.label(graphics,title,panel.x()+20*unit,panel.y()+23*unit,13*unit,ClickGuiText.Face.SEMIBOLD,theme.text());
            ClickGuiText.label(graphics,IridiumUi.tr("darkiridium.clickgui.style"),panel.x()+20*unit,panel.y()+55*unit,
                    10*unit,ClickGuiText.Face.REGULAR,theme.secondary());
            String description=parent.manager().style()==GuiStyle.LIQUID_GLASS
                    ? (com.example.darkiridium.client.render.GlassPipeline.available()?"glass":"glass_unavailable") : "default";
            ClickGuiText.label(graphics,IridiumUi.tr("darkiridium.clickgui.style."+description),panel.x()+20*unit,panel.y()+130*unit,
                    9*unit,ClickGuiText.Face.REGULAR,theme.secondary());
            String message=parent.manager().loadFailed()?"darkiridium.clickgui.read_error":error==null?"darkiridium.clickgui.autosaved":error;
            ClickGuiText.label(graphics,IridiumUi.tr(message),panel.x()+20*unit,panel.y()+172*unit,9*unit,
                    ClickGuiText.Face.REGULAR,error==null?theme.secondary():IridiumUi.ERROR);
            super.render(graphics,mx,my,delta);
        });
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if(ClickGuiKeybind.matches(event)) { closeGame=true; onClose(); return true; }
        return super.keyPressed(event);
    }
    @Override protected void afterClose() { if(closeGame) parent.closeFromChild(); else minecraft.setScreen(parent); }
}
