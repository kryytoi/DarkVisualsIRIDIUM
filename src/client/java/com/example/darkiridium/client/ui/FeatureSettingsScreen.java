package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import java.io.IOException;
import java.util.List;
import org.lwjgl.glfw.GLFW;

final class FeatureSettingsScreen extends AnimatedClickGuiScreen {
    private final ClickGuiScreen parent;
    private final ClientFeature feature;
    private ClickGuiLayout.Rect panel;
    private float unit;
    private final ClickGuiList list = new ClickGuiList();
    private ClickGuiLayout.Rect listBounds;
    private String error;
    private boolean closeGame;
    private List<FeatureSetting> values;

    FeatureSettingsScreen(ClickGuiScreen parent,ClientFeature feature) {
        super(IridiumUi.tr(feature.nameKey())); this.parent=parent; this.feature=feature;
    }
    @Override protected void init() {
        float w=Math.min(400,Math.min(width*.84f,height*.84f*400/360)); unit=w/400;
        panel=new ClickGuiLayout.Rect((width-w)/2,(height-360*unit)/2,w,360*unit); motionBounds(panel);
        values=feature.settings().stream().filter(FeatureSetting::isVisible).toList();
        list.clear();
        listBounds = new ClickGuiLayout.Rect(panel.x() + 16 * unit, panel.y() + 70 * unit, 374 * unit, 258 * unit);
        list.configure(listBounds, values.isEmpty() ? 0 : (values.size() * 31 - 1) * unit);
        control(350,14,30,30,IridiumUi.tr("gui.back"),"back",this::onClose,ClickGuiButton.Presentation.ICON);
        for(int row=0;row<values.size();row++) {
            var setting=values.get(row); float y=75+row*31;
            String value=switch(setting.kind()) {
                case BOOLEAN -> IridiumUi.tr(setting.bool()?"options.on":"options.off").getString();
                case NUMBER -> format(setting.number());
                case KEY -> mouseBinding(setting)?"Mouse "+((int)setting.number()+1):com.example.darkiridium.client.feature.FeatureBinds.keyName((int)setting.number()).getString();
                case COLOR -> String.format("#%06X", setting.color() & 0xFFFFFF);
                case CHOICE -> setting.choiceLabel(setting.text());
                case ACTION -> "›";
                default -> setting.text();
            };
            if(setting.kind()==FeatureSetting.Kind.NUMBER) {
                control(255,y,27,25,IridiumUi.text("−"),null,()->change(setting,new JsonPrimitive(setting.number()-setting.step())),ClickGuiButton.Presentation.ROW);
                control(285,y,65,25,IridiumUi.text(value),null,()->minecraft.setScreen(new ValueScreen(setting)),ClickGuiButton.Presentation.ROW);
                control(353,y,27,25,IridiumUi.text("+"),null,()->change(setting,new JsonPrimitive(setting.number()+setting.step())),ClickGuiButton.Presentation.ROW);
            } else {
                var button=control(255,y,125,25,IridiumUi.text(value),null,()-> {
                    switch(setting.kind()) {
                        case BOOLEAN -> change(setting,new JsonPrimitive(!setting.bool()));
                        case CHOICE -> change(setting,new JsonPrimitive(setting.choices().get((setting.choices().indexOf(setting.text())+1)%setting.choices().size())));
                        case ACTION -> {
                            setting.invoke();
                            try { parent.manager().saveSettings(); }
                            catch(IOException failure) { error="darkiridium.clickgui.write_error"; }
                        }
                        case KEY -> minecraft.setScreen(new SettingBindScreen(setting));
                        case COLOR -> minecraft.setScreen(new ColorPaletteScreen(FeatureSettingsScreen.this, parent, feature, setting));
                        default -> minecraft.setScreen(new ValueScreen(setting));
                    }
                },ClickGuiButton.Presentation.ROW);
                button.setTooltip(Tooltip.create(IridiumUi.text(value)));
            }
        }
    }
    private ClickGuiButton control(float x,float y,float w,float h,net.minecraft.network.chat.Component label,String icon,Runnable action,ClickGuiButton.Presentation presentation) {
        var rect=new ClickGuiLayout.Rect(panel.x()+x*unit,panel.y()+y*unit,w*unit,h*unit);
        var button = new ClickGuiButton(rect.ix(),rect.iy(),rect.iw(),rect.ih(),label,icon,parent.manager()::theme,
                ()->false,false,action).reference(rect,unit*1.65f,presentation);
        if (y >= 75) { addWidget(button); list.add(button); }
        else addRenderableWidget(button);
        return button;
    }
    private static String format(double value) {
        return value==Math.rint(value)?Long.toString((long)value):String.format(java.util.Locale.ROOT,"%.2f",value);
    }
    private void change(FeatureSetting setting,com.google.gson.JsonElement value) {
        try { parent.manager().setSetting(feature,setting,value); error=null; rebuildWidgets(); }
        catch(IOException|RuntimeException failure) { error="darkiridium.clickgui.write_error"; Darkiridium.LOGGER.warn("Could not save feature setting",failure); }
    }
    private boolean mouseBinding(FeatureSetting setting) {
        return feature.settings().stream().filter(s->s.id().equals(setting.id()+".device")).anyMatch(s->s.text().equals("Mouse"));
    }
    private final class SettingBindScreen extends AnimatedClickGuiScreen {
        private final FeatureSetting setting;
        private ClickGuiLayout.Rect bounds;
        private float scale;
        SettingBindScreen(FeatureSetting setting) { super(IridiumUi.tr(setting.label())); this.setting=setting; }
        @Override protected void init() {
            float w=Math.min(340,width*.84f); scale=w/340;
            bounds=new ClickGuiLayout.Rect((width-w)/2,(height-140*scale)/2,w,140*scale); motionBounds(bounds);
            var r=new ClickGuiLayout.Rect(bounds.x()+110*scale,bounds.y()+92*scale,120*scale,27*scale);
            addRenderableWidget(new ClickGuiButton(r.ix(),r.iy(),r.iw(),r.ih(),IridiumUi.tr("darkiridium.feature.clear_bind"),null,
                    parent.manager()::theme,()->false,false,()->submit(-1)).reference(r,scale*1.6f,ClickGuiButton.Presentation.ROW));
        }
        private void submit(int code) {
            try { parent.manager().setSetting(feature,setting,new JsonPrimitive(code)); onClose(); }
            catch(IOException|RuntimeException failure) { error="darkiridium.clickgui.write_error"; }
        }
        @Override public boolean keyPressed(KeyEvent event) {
            if(event.key()==GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
            if(!mouseBinding(setting) && event.key()>=0 && event.key()<=348) { submit(event.key()); return true; }
            return true;
        }
        @Override protected boolean clickLocal(net.minecraft.client.input.MouseButtonEvent event,boolean doubleClick) {
            if(super.clickLocal(event,doubleClick)) return true;
            if(mouseBinding(setting)) { submit(event.button()); return true; }
            return false;
        }
        @Override public void render(GuiGraphics g,int x,int y,float delta) {
            renderFrame(g,x,y,(mx,my)-> {
                var theme=parent.manager().theme(); ClickGuiDrawing.rounded(g,bounds,scale,"window",theme.background(),theme.frameOutline());
                ClickGuiText.label(g,title,bounds.x()+18*scale,bounds.y()+20*scale,11*scale,ClickGuiText.Face.SEMIBOLD,theme.text());
                ClickGuiText.label(g,IridiumUi.tr(mouseBinding(setting)?"darkiridium.feature.capture_mouse_bind":"darkiridium.feature.capture_bind"),bounds.x()+18*scale,bounds.y()+53*scale,9*scale,ClickGuiText.Face.REGULAR,theme.secondary());
                super.render(g,mx,my,delta);
            });
        }
        @Override protected void afterClose() { minecraft.setScreen(FeatureSettingsScreen.this); }
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta) {
        renderFrame(g,mouseX,mouseY,(mx,my)-> {
            var theme=parent.manager().theme();
            ClickGuiDrawing.rounded(g,panel,unit*1.2f,"window",theme.background(),theme.frameOutline());
            ClickGuiText.label(g,title,panel.x()+20*unit,panel.y()+24*unit,13*unit,ClickGuiText.Face.SEMIBOLD,theme.text());
            ClickGuiText.label(g,IridiumUi.tr("darkiridium.feature.options"),panel.x()+20*unit,panel.y()+51*unit,9*unit,ClickGuiText.Face.REGULAR,theme.secondary());
            float offset = list.update();
            list.beginClip(g);
            try {
                for (int row = 0; row < values.size(); row++) {
                    float y = panel.y() + (83 + row * 31) * unit - offset;
                    if (y + 14 * unit < listBounds.y() || y >= listBounds.bottom()) continue;
                    var label = IridiumUi.tr(values.get(row).label());
                    float fontSize = Math.min(9 * unit, 220 * unit * 11 / Math.max(1, ClickGuiText.bounds(label, ClickGuiText.Face.REGULAR).width()));
                    ClickGuiText.label(g, label, panel.x() + 20 * unit, y, fontSize, ClickGuiText.Face.REGULAR, theme.text());
                }
            } finally { g.disableScissor(); }
            list.draw(g, mx, my, delta, 1, theme);
            if(values.isEmpty()) ClickGuiText.label(g,IridiumUi.tr("darkiridium.feature.no_settings"),panel.x()+20*unit,panel.y()+88*unit,9*unit,ClickGuiText.Face.REGULAR,theme.secondary());
            ClickGuiText.label(g,IridiumUi.tr(error==null?"darkiridium.clickgui.autosaved":error),panel.x()+20*unit,panel.bottom()-19*unit,
                    8*unit,ClickGuiText.Face.REGULAR,error==null?theme.secondary():IridiumUi.ERROR);
            super.render(g,mx,my,delta);
        });
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if(com.example.darkiridium.client.clickgui.ClickGuiKeybind.matches(event)) { closeGame=true; onClose(); return true; }
        if (list.canScroll() && (event.key() == GLFW.GLFW_KEY_PAGE_UP || event.key() == GLFW.GLFW_KEY_PAGE_DOWN)) {
            list.move((event.key() == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1) * listBounds.height() * .85);
            return true;
        }
        var before = getFocused();
        boolean handled = super.keyPressed(event);
        if (before != getFocused()) list.reveal(getFocused());
        return handled;
    }
    @Override protected boolean scrollLocal(double x, double y, double horizontal, double vertical) {
        if (list.canScroll() && list.contains(x, y) && vertical != 0) {
            list.move(-vertical * 62 * unit);
            return true;
        }
        return super.scrollLocal(x, y, horizontal, vertical);
    }
    @Override protected void afterClose() { if(closeGame) parent.closeFromChild(); else minecraft.setScreen(parent); }

    private final class ValueScreen extends AnimatedClickGuiScreen {
        private final FeatureSetting setting;
        private EditBox field;
        private ClickGuiLayout.Rect bounds;
        private float scale;
        private String validation;
        ValueScreen(FeatureSetting setting) { super(IridiumUi.tr(setting.label())); this.setting=setting; }
        @Override protected void init() {
            float w=Math.min(300,Math.min(width*.8f,height*.8f*300/150)); scale=w/300;
            bounds=new ClickGuiLayout.Rect((width-w)/2,(height-150*scale)/2,w,150*scale); motionBounds(bounds);
            field=addRenderableWidget(new EditBox(minecraft.font,bounds.ix()+Math.round(16*scale),bounds.iy()+Math.round(53*scale),
                    Math.round(268*scale),Math.round(23*scale),title)); field.setMaxLength(2048);
            field.setValue(setting.kind()==FeatureSetting.Kind.COLOR?String.format("#%08X",setting.color()):setting.text());
            setInitialFocus(field);
            valueButton(16,100,130,IridiumUi.tr("gui.done"),this::submit);
            valueButton(154,100,130,IridiumUi.tr("gui.cancel"),this::onClose);
        }
        private void valueButton(int x,int y,int w,net.minecraft.network.chat.Component label,Runnable action) {
            var r=new ClickGuiLayout.Rect(bounds.x()+x*scale,bounds.y()+y*scale,w*scale,25*scale);
            addRenderableWidget(new ClickGuiButton(r.ix(),r.iy(),r.iw(),r.ih(),label,null,parent.manager()::theme,()->false,false,action)
                    .reference(r,scale*1.6f,ClickGuiButton.Presentation.ROW));
        }
        private void submit() {
            try {
                var text=field.getValue();
                JsonPrimitive value;
                if(setting.kind()==FeatureSetting.Kind.COLOR) {
                    String hex=text.replaceFirst("^#","");
                    if(!hex.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) throw new IllegalArgumentException("Invalid color");
                    value=new JsonPrimitive((int)Long.parseLong((hex.length()==6?"FF":"")+hex,16));
                } else if(setting.kind()==FeatureSetting.Kind.NUMBER) value=new JsonPrimitive(Double.parseDouble(text));
                else value=new JsonPrimitive(text);
                parent.manager().setSetting(feature,setting,value); onClose();
            } catch(IOException|RuntimeException failure) { validation="darkiridium.feature.invalid_value"; }
        }
        @Override public boolean keyPressed(KeyEvent event) {
            if(event.key()==GLFW.GLFW_KEY_ENTER || event.key()==GLFW.GLFW_KEY_KP_ENTER) { submit(); return true; }
            return super.keyPressed(event);
        }
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta) {
            renderFrame(g,mouseX,mouseY,(mx,my)-> {
                var theme=parent.manager().theme(); ClickGuiDrawing.rounded(g,bounds,scale,"window",theme.background(),theme.frameOutline());
                ClickGuiText.label(g,title,bounds.x()+16*scale,bounds.y()+22*scale,11*scale,ClickGuiText.Face.SEMIBOLD,theme.text());
                if(validation!=null) ClickGuiText.label(g,IridiumUi.tr(validation),bounds.x()+16*scale,bounds.y()+82*scale,8*scale,ClickGuiText.Face.REGULAR,IridiumUi.ERROR);
                super.render(g,mx,my,delta);
            });
        }
        @Override protected void afterClose() { minecraft.setScreen(FeatureSettingsScreen.this); }
    }
}
