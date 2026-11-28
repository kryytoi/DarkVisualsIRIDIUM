package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.browser.Chromium;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.glfw.GLFW;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;

public final class IridiumBrowserScreen extends Screen {
    private static final int MAX_TABS = 8;
    private static final ArrayList<Chromium.Tab> tabs = new ArrayList<>();
    private static int selected;
    private static final net.minecraft.resources.Identifier TEXTURE = Darkiridium.id("iridium_browser");
    private final Screen parent;
    private final ArrayList<ClickGuiButton> tabButtons = new ArrayList<>();
    private EditBox address;
    private boolean opening, capturing, pageFocus, textured;
    private int pageX,pageY,pageW,pageH,textureW,textureH,button=-1;
    private long lastFrame,lastMove,lastAddress;
    private String status;

    public IridiumBrowserScreen(Screen parent) { super(IridiumUi.text("Iridium Browser")); this.parent=parent; }

    public static boolean shortcut(long window, int action, KeyEvent event) {
        Minecraft client=Minecraft.getInstance();
        if (action!=GLFW.GLFW_PRESS || event.key()!=GLFW.GLFW_KEY_TAB || client.level==null || client.getOverlay()!=null
                || GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_SHIFT)!=GLFW.GLFW_PRESS) return false;
        if (client.screen instanceof IridiumBrowserScreen old) old.onClose();
        else client.setScreen(new IridiumBrowserScreen(client.screen));
        return true;
    }

    @Override protected void init() {
        pageX=12;pageY=64;pageW=width-24;pageH=height-76;
        int x=12;
        tabButtons.clear();
        int capacity=Math.max(1,(width-93)/Math.max(1,tabs.size()));
        int w=Math.min(100,capacity);
        for(int i=0;i<tabs.size();i++){
            final int at=i;
            var tab=tabs.get(i);
            var rect = new ClickGuiLayout.Rect(x,10,w,20);
            tabButtons.add(addRenderableWidget(new ClickGuiButton(x,10,w,20,tabLabel(tab),null,
                    com.example.darkiridium.client.clickgui.ClickGuiManager.get()::theme,
                    ()->at==selected,false,()->select(at)).reference(rect,1.58f,ClickGuiButton.Presentation.ROW)));
            x+=w+2;
        }
        control(Math.min(x,width-42),10,29,20,IridiumUi.tr("darkiridium.browser.new"),"add",()->open("about:blank"),IridiumButton.Tone.SURFACE);
        control(12,37,25,20,IridiumUi.tr("gui.back"),"left",()->{var t=tab();if(t!=null)t.back(-1);},IridiumButton.Tone.SURFACE);
        control(40,37,25,20,IridiumUi.tr("darkiridium.browser.forward"),"right",()->{var t=tab();if(t!=null)t.back(1);},IridiumButton.Tone.SURFACE);
        control(68,37,25,20,IridiumUi.tr("darkiridium.browser.reload"),"world",()->{var t=tab();if(t!=null)t.reload();},IridiumButton.Tone.SURFACE);
        control(width-74,37,29,20,IridiumUi.tr("darkiridium.browser.close_tab"),"delete",this::closeTab,IridiumButton.Tone.SURFACE);
        control(width-42,37,29,20,IridiumUi.tr("gui.close"),"quit",this::onClose,IridiumButton.Tone.SURFACE);
        address=addRenderableWidget(new EditBox(IridiumUi.inputFont(),99,40,Math.max(1,width-180),16,IridiumUi.tr("darkiridium.browser.address")));
        address.setMaxLength(1800); address.setBordered(false); address.setHint(IridiumUi.tr("darkiridium.browser.address"));
        if(tab()!=null && !tab().url().equals("about:blank")) address.setValue(tab().url());
        if (tabs.isEmpty() && !opening && status==null) open("about:blank");
    }

    private void control(int x,int y,int w,int h,net.minecraft.network.chat.Component label,String icon,Runnable action,IridiumButton.Tone tone) {
        var button = new IridiumButton(x,y,w,h,label,icon,tone,action).iconOnly(label);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        addRenderableWidget(button);
    }

    private static net.minecraft.network.chat.Component tabLabel(Chromium.Tab tab) {
        return tab.title().equals("about:blank") ? IridiumUi.tr("darkiridium.browser.new") : IridiumUi.text(tab.title());
    }

    private Chromium.Tab tab(){return tabs.isEmpty()?null:tabs.get(Math.clamp(selected,0,tabs.size()-1));}
    private void select(int i){selected=i; clearTexture(); pageFocus=false; rebuildWidgets();}
    private void closeTab(){
        if (tab()==null) return;
        tabs.remove(selected).close(); selected=Math.max(0,Math.min(selected,tabs.size()-1));
        clearTexture(); pageFocus=false; rebuildWidgets();
    }
    private void open(String value){
        if(opening || tabs.size()>=MAX_TABS) return;
        opening=true;status=null;
        var client=Minecraft.getInstance();
        Chromium.get().open(value).whenComplete((tab,error)->client.execute(()->{
            opening=false;
            if(error!=null){status=error.getCause()==null?error.getMessage():error.getCause().getMessage();return;}
            if(client.screen!=this || tabs.size()>=MAX_TABS){tab.close();return;}
            tabs.add(tab);
            select(tabs.size()-1);
        }));
    }

    private void loadAddress() {
        try {
            if(tab()==null) open(address.getValue());
            else tab().navigate(address.getValue());
            clearFocus(); pageFocus=true; status=null;
        } catch(RuntimeException failure){status=failure.getMessage();}
    }

    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt) {
        g.fill(0,0,width,height,0xDD101015);
    }
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        IridiumUi.surface(g,pageX,pageY,pageW,pageH,0xFF1D1C23);
        IridiumUi.surface(g,97,37,Math.max(1,width-177),20,0xFF272730);
        if(textured) g.blit(RenderPipelines.GUI_TEXTURED,TEXTURE,pageX,pageY,0,0,pageW,pageH,
                textureW,textureH,textureW,textureH);
        if (status!=null || !textured) {
            IridiumUi.label(g,title,pageX+12,pageY+16,1.5f,IridiumUi.TEXT,IridiumUi.Face.BOLD);
            var text=status!=null?IridiumUi.text(status):IridiumUi.tr(opening?"darkiridium.browser.loading":"darkiridium.browser.empty");
            ClickGuiScreen.fit(g,text,pageX+12,pageY+38,.95f,pageW-24,IridiumUi.SECONDARY);
        }
        super.render(g,x,y,dt);
    }
    @Override public void tick(){
        Chromium.Tab current=tab();
        long now=System.nanoTime();
        if(current==null || capturing || now-lastFrame<166_000_000L) return;
        lastFrame=now; capturing=true;
        if(now-lastAddress>1_500_000_000L){
            lastAddress=now; current.currentAddress();
            tabButtons.get(selected).setMessage(tabLabel(current));
            if(!address.isFocused() && !current.url().equals("about:blank") && !address.getValue().equals(current.url())) address.setValue(current.url());
        }
        current.frame((int)(pageW*1.5),(int)(pageH*1.5)).whenComplete((frame,error)->{
            NativeImage decoded=null;
            if(frame!=null) try {decoded=NativeImage.read(new ByteArrayInputStream(frame.png()));} catch(Exception ignored){}
            NativeImage image=decoded;
            Minecraft.getInstance().execute(()->{
                capturing=false;
                if(minecraft.screen!=this || current!=tab()) { if(image!=null)image.close(); return; }
                if(image==null){ if(!textured)status=IridiumUi.tr("darkiridium.browser.frame_error").getString();return; }
                if(textured)minecraft.getTextureManager().release(TEXTURE);
                textureW=image.getWidth();textureH=image.getHeight();
                minecraft.getTextureManager().register(TEXTURE,new DynamicTexture(()->"Iridium Browser",image));
                textured=true;
                if (IridiumUi.tr("darkiridium.browser.frame_error").getString().equals(status)) status=null;
            });
        });
    }
    private boolean onPage(double x,double y){return tab()!=null && x>=pageX && x<pageX+pageW && y>=pageY && y<pageY+pageH;}
    private void pointer(String type,double x,double y,int key,int buttons,int clicks,double dx,double dy){
        var t=tab(); if(t==null)return;
        t.mouse(type,(x-pageX)*Math.max(160,textureW)/Math.max(1,pageW),(y-pageY)*Math.max(120,textureH)/Math.max(1,pageH),
                key,buttons,clicks,dx,dy);
    }
    private int pressedButton(){return switch(button){case 0->1;case 1->2;case 2->4;default->0;};}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(onPage(e.x(),e.y())){clearFocus();pageFocus=true;button=e.button();
            pointer("mousePressed",e.x(),e.y(),button,pressedButton(),doubleClick?2:1,0,0);return true;}
        pageFocus=false;
        return super.mouseClicked(e,doubleClick);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(button>=0){ pointer("mouseReleased",e.x(),e.y(),button,0,1,0,0);button=-1;return true; }
        return super.mouseReleased(e);
    }
    @Override public void mouseMoved(double x,double y){
        long now=System.nanoTime();
        if(onPage(x,y)&&now-lastMove>33_000_000L){lastMove=now;pointer("mouseMoved",x,y,-1,pressedButton(),0,0,0);}
        super.mouseMoved(x,y);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if(button>=0){pointer("mouseMoved",event.x(),event.y(),-1,pressedButton(),0,0,0);return true;}
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(!onPage(x,y))return super.mouseScrolled(x,y,horizontal,vertical);
        pointer("mouseWheel",x,y,-1,0,0,-horizontal*85,-vertical*85);return true;
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(address.isFocused() && (e.key()==GLFW.GLFW_KEY_ENTER || e.key()==GLFW.GLFW_KEY_KP_ENTER)){loadAddress();return true;}
        if(e.key()==GLFW.GLFW_KEY_ESCAPE)return super.keyPressed(e);
        return sendKey(e,"keyDown") || super.keyPressed(e);
    }
    @Override public boolean keyReleased(KeyEvent e){ return sendKey(e,"keyUp") || super.keyReleased(e); }
    private boolean sendKey(KeyEvent e,String event){
        if (!pageFocus || tab()==null) return false;
        String key=switch(e.key()){
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->"Enter";case GLFW.GLFW_KEY_BACKSPACE->"Backspace";
            case GLFW.GLFW_KEY_DELETE->"Delete";case GLFW.GLFW_KEY_TAB->"Tab";case GLFW.GLFW_KEY_LEFT->"ArrowLeft";
            case GLFW.GLFW_KEY_RIGHT->"ArrowRight";case GLFW.GLFW_KEY_UP->"ArrowUp";case GLFW.GLFW_KEY_DOWN->"ArrowDown";
            case GLFW.GLFW_KEY_HOME->"Home";case GLFW.GLFW_KEY_END->"End";
            default->e.key()>=32&&e.key()<=126?Character.toString(e.key()):"Unidentified";
        };
        int virtualKey=switch(key){case "Enter"->13;case "Backspace"->8;case "Tab"->9;case "Delete"->46;
            case "ArrowLeft"->37;case "ArrowRight"->39;case "ArrowUp"->38;case "ArrowDown"->40;case "Home"->36;case "End"->35;
            default->key.length()==1?key.charAt(0):0;};
        int mod=((e.modifiers()&GLFW.GLFW_MOD_ALT)!=0?1:0)|((e.modifiers()&GLFW.GLFW_MOD_CONTROL)!=0?2:0)
                |((e.modifiers()&GLFW.GLFW_MOD_SUPER)!=0?4:0)|((e.modifiers()&GLFW.GLFW_MOD_SHIFT)!=0?8:0);
        tab().key(event,key,key.length()==1 && Character.isLetter(key.charAt(0))?"Key"+key:key,virtualKey,mod);
        return true;
    }
    @Override public boolean charTyped(CharacterEvent event) {
        if(pageFocus && tab()!=null){if(!Character.isISOControl(event.codepoint()))tab().text(Character.toString(event.codepoint()));return true;}
        return super.charTyped(event);
    }
    private void clearTexture(){if(textured){minecraft.getTextureManager().release(TEXTURE);textured=false;}}
    @Override public void removed(){clearTexture();super.removed();}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
