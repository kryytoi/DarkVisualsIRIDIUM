package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.browser.BrowserBookmarks;
import com.example.darkiridium.client.browser.Chromium;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

public final class IridiumBrowserScreen extends Screen {
    private record BookmarkHit(int x, int y, int w, int h, BrowserBookmarks.Bookmark bookmark) {
        boolean contains(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    private static final int MAX_TABS = 8;
    private static final ArrayList<Chromium.Tab> tabs = new ArrayList<>();
    private static int selected;
    private static final net.minecraft.resources.Identifier TEXTURE = Darkiridium.id("iridium_browser");
    private static final net.minecraft.resources.Identifier PIP_TEXTURE = Darkiridium.id("iridium_browser_pip");

    private static Chromium.Tab pipTab;
    private static boolean pipTextured, pipCapturing;
    private static int pipTexW, pipTexH;
    private static long lastPipFrame;
    private static int pipBoxX, pipBoxY, pipBoxW, pipBoxH;
    private static int pipCloseX, pipCloseY, pipCloseSize;

    private final Screen parent;
    private final ArrayList<ClickGuiButton> tabButtons = new ArrayList<>();
    private final ArrayList<BookmarkHit> bookmarkHits = new ArrayList<>();
    private EditBox address;
    private boolean opening, capturing, pageFocus, textured;
    private int pageX,pageY,pageW,pageH,textureW,textureH,button=-1;
    private int starX, starY, starW, starH, pipBtnX, pipBtnY, pipBtnW, pipBtnH;
    private long lastFrame,lastMove,lastAddress;
    private String status;

    public IridiumBrowserScreen(Screen parent) { super(IridiumUi.text("Iridium Browser")); this.parent=parent; }

    public static void registerPip() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Darkiridium.id("browser_pip"),
                (graphics, delta) -> renderPip(graphics));
    }

    private static void renderPip(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (pipTab == null || mc.level == null || mc.options.hideGui) return;
        if (mc.screen != null && !(mc.screen instanceof ChatScreen)) return;
        if (!tabs.contains(pipTab)) { clearPip(mc); return; }

        long now = System.nanoTime();
        if (!pipCapturing && now - lastPipFrame >= 200_000_000L) {
            lastPipFrame = now;
            pipCapturing = true;
            Chromium.Tab target = pipTab;
            target.frame(320, 180).whenComplete((frame, error) -> {
                NativeImage decoded = null;
                if (frame != null) try { decoded = NativeImage.read(new ByteArrayInputStream(frame.png())); } catch (Exception ignored) {}
                NativeImage image = decoded;
                mc.execute(() -> {
                    pipCapturing = false;
                    if (pipTab != target) { if (image != null) image.close(); return; }
                    if (image == null) return;
                    if (pipTextured) mc.getTextureManager().release(PIP_TEXTURE);
                    pipTexW = image.getWidth();
                    pipTexH = image.getHeight();
                    mc.getTextureManager().register(PIP_TEXTURE, new DynamicTexture(() -> "Iridium PiP", image));
                    pipTextured = true;
                });
            });
        }

        int sw = g.guiWidth(), sh = g.guiHeight();
        pipBoxW = Math.min(184, Math.max(112, sw / 4));
        int contentH = Math.round(pipBoxW * 9f / 16f);
        pipBoxH = contentH + 16;
        pipBoxX = sw - pipBoxW - 8;
        pipBoxY = mc.screen instanceof ChatScreen ? 32 : 8;

        var mesh = new GuiMesh(g, pipBoxX - 2, pipBoxY - 2, pipBoxW + 4, pipBoxH + 4);
        mesh.roundedRect(pipBoxX, pipBoxY, pipBoxW, pipBoxH, 6f, 0xEC1C1826);
        mesh.roundedOutline(pipBoxX, pipBoxY, pipBoxW, pipBoxH, 6f, 1f, 0xFFB397F5);
        mesh.submit(g);

        String label = pipTab.title().equals("about:blank") ? "Iridium PiP" : pipTab.title();
        ClickGuiScreen.fit(g, IridiumUi.text(label), pipBoxX + 7, pipBoxY + 4, .72f, pipBoxW - 24, MainMenuStyle.TEXT);
        pipCloseSize = 10;
        pipCloseX = pipBoxX + pipBoxW - pipCloseSize - 4;
        pipCloseY = pipBoxY + 3;
        IridiumUi.icon(g, "quit", pipCloseX, pipCloseY, pipCloseSize, MainMenuStyle.SECONDARY);

        if (pipTextured) {
            g.blit(RenderPipelines.GUI_TEXTURED, PIP_TEXTURE, pipBoxX + 3, pipBoxY + 15, 0, 0,
                    pipBoxW - 6, contentH - 2, pipTexW, pipTexH, pipTexW, pipTexH);
        } else {
            g.fill(pipBoxX + 3, pipBoxY + 15, pipBoxX + pipBoxW - 3, pipBoxY + pipBoxH - 3, 0xFF121019);
        }
    }

    public static boolean pipClick(double x, double y, int mouseButton) {
        Minecraft mc = Minecraft.getInstance();
        if (mouseButton != 0 || pipTab == null || pipBoxW <= 0) return false;
        if (x >= pipCloseX - 2 && x < pipCloseX + pipCloseSize + 2 && y >= pipCloseY - 2 && y < pipCloseY + pipCloseSize + 2) {
            clearPip(mc);
            return true;
        }
        if (x >= pipBoxX && x < pipBoxX + pipBoxW && y >= pipBoxY && y < pipBoxY + pipBoxH) {
            int idx = tabs.indexOf(pipTab);
            if (idx >= 0) selected = idx;
            mc.setScreen(new IridiumBrowserScreen(null));
            return true;
        }
        return false;
    }

    private static void clearPip(Minecraft mc) {
        pipTab = null;
        if (pipTextured) {
            mc.getTextureManager().release(PIP_TEXTURE);
            pipTextured = false;
        }
    }

    public static boolean shortcut(long window, int action, KeyEvent event) {
        Minecraft client=Minecraft.getInstance();
        if (action!=GLFW.GLFW_PRESS || event.key()!=GLFW.GLFW_KEY_TAB || client.level==null || client.getOverlay()!=null
                || GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_SHIFT)!=GLFW.GLFW_PRESS) return false;
        if (client.screen instanceof IridiumBrowserScreen old) old.onClose();
        else client.setScreen(new IridiumBrowserScreen(client.screen));
        return true;
    }

    @Override protected void init() {
        pageX=12;pageY=82;pageW=width-24;pageH=height-94;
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

        starW = 20; starH = 20; starX = width - 122; starY = 37;
        pipBtnW = 20; pipBtnH = 20; pipBtnX = width - 98; pipBtnY = 37;

        address=addRenderableWidget(new EditBox(IridiumUi.inputFont(),99,40,Math.max(1,width-226),16,IridiumUi.tr("darkiridium.browser.address")));
        address.setMaxLength(1800); address.setBordered(false); address.setHint(IridiumUi.tr("darkiridium.browser.address"));
        if(tab()!=null && !tab().url().equals("about:blank")) address.setValue(tab().url());
        if (tabs.isEmpty() && !opening && status==null) open("about:blank");
    }

    private void control(int x,int y,int w,int h,Component label,String icon,Runnable action,IridiumButton.Tone tone) {
        var button = new IridiumButton(x,y,w,h,label,icon,tone,action).iconOnly(label);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        addRenderableWidget(button);
    }

    private static Component tabLabel(Chromium.Tab tab) {
        return tab.title().equals("about:blank") ? IridiumUi.tr("darkiridium.browser.new") : IridiumUi.text(tab.title());
    }

    private Chromium.Tab tab(){return tabs.isEmpty()?null:tabs.get(Math.clamp(selected,0,tabs.size()-1));}
    private void select(int i){selected=i; clearTexture(); pageFocus=false; rebuildWidgets();}
    private void closeTab(){
        if (tab()==null) return;
        Chromium.Tab removed = tabs.remove(selected);
        if (removed == pipTab) clearPip(minecraft);
        removed.close();
        selected=Math.max(0,Math.min(selected,tabs.size()-1));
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
        navigateTo(address.getValue());
    }

    private void navigateTo(String url) {
        try {
            if(tab()==null) open(url);
            else tab().navigate(url);
            if (address != null && !url.equals("about:blank")) address.setValue(url);
            clearFocus(); pageFocus=true; status=null;
        } catch(RuntimeException failure){status=failure.getMessage();}
    }

    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt) {
        g.fill(0,0,width,height,0xDD101015);
    }
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        IridiumUi.surface(g,pageX,pageY,pageW,pageH,0xFF1D1C23);
        IridiumUi.surface(g,97,37,Math.max(1,width-223),20,0xFF272730);

        Chromium.Tab activeTab = tab();
        boolean bookmarked = activeTab != null && BrowserBookmarks.get().containsUrl(activeTab.url());
        boolean pipActive = activeTab != null && activeTab == pipTab;

        var actionMesh = new GuiMesh(g, starX - 2, starY - 2, pipBtnX + pipBtnW - starX + 4, starH + 4);
        actionMesh.roundedRect(starX, starY, starW, starH, 4f, bookmarked ? 0xFF282136 : 0xFF1C1826);
        actionMesh.roundedOutline(starX, starY, starW, starH, 4f, 1f, bookmarked ? MainMenuStyle.VIOLET : MainMenuStyle.DIVIDER);
        actionMesh.roundedRect(pipBtnX, pipBtnY, pipBtnW, pipBtnH, 4f, pipActive ? 0xFF282136 : 0xFF1C1826);
        actionMesh.roundedOutline(pipBtnX, pipBtnY, pipBtnW, pipBtnH, 4f, 1f, pipActive ? MainMenuStyle.VIOLET : MainMenuStyle.DIVIDER);
        actionMesh.star(starX + starW / 2f, starY + starH / 2f + 0.5f, 5.2f,
                bookmarked ? MainMenuStyle.VIOLET : MainMenuStyle.SECONDARY, bookmarked);
        actionMesh.submit(g);

        IridiumUi.icon(g, "add", pipBtnX + 5, pipBtnY + 5, 10, pipActive ? MainMenuStyle.VIOLET : MainMenuStyle.SECONDARY);
        if (x >= starX && x < starX + starW && y >= starY && y < starY + starH) {
            g.setTooltipForNextFrame(IridiumUi.tr("darkiridium.browser.bookmark"), x, y);
        } else if (x >= pipBtnX && x < pipBtnX + pipBtnW && y >= pipBtnY && y < pipBtnY + pipBtnH) {
            g.setTooltipForNextFrame(IridiumUi.tr("darkiridium.browser.pip"), x, y);
        }

        renderBookmarks(g, x, y, activeTab);

        if(textured) g.blit(RenderPipelines.GUI_TEXTURED,TEXTURE,pageX,pageY,0,0,pageW,pageH,
                textureW,textureH,textureW,textureH);
        if (status!=null || !textured) {
            IridiumUi.label(g,title,pageX+12,pageY+16,1.5f,IridiumUi.TEXT,IridiumUi.Face.BOLD);
            var text=status!=null?IridiumUi.text(status):IridiumUi.tr(opening?"darkiridium.browser.loading":"darkiridium.browser.empty");
            ClickGuiScreen.fit(g,text,pageX+12,pageY+38,.95f,pageW-24,IridiumUi.SECONDARY);
        }
        super.render(g,x,y,dt);
    }

    private void renderBookmarks(GuiGraphics g, int mouseX, int mouseY, Chromium.Tab activeTab) {
        bookmarkHits.clear();
        List<BrowserBookmarks.Bookmark> list = BrowserBookmarks.get().all();
        int bx = 12, by = 61, bh = 16;
        int maxRight = width - 12;
        String currentUrl = activeTab == null ? "" : activeTab.url();
        var mesh = new GuiMesh(g, 10, by - 2, width - 20, bh + 4);
        for (BrowserBookmarks.Bookmark b : list) {
            var label = IridiumUi.text(b.title());
            int bw = Math.min(110, Math.round(IridiumUi.bounds(label).width() * .74f) + 14);
            if (bx + bw > maxRight) break;
            boolean active = !currentUrl.isBlank() && currentUrl.startsWith(b.url());
            boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
            mesh.roundedRect(bx, by, bw, bh, 4f, active || hovered ? MainMenuStyle.RAISED : MainMenuStyle.SURFACE);
            mesh.roundedOutline(bx, by, bw, bh, 4f, 1f, active ? MainMenuStyle.VIOLET : MainMenuStyle.DIVIDER);
            bookmarkHits.add(new BookmarkHit(bx, by, bw, bh, b));
            bx += bw + 4;
        }
        mesh.submit(g);
        for (BookmarkHit hit : bookmarkHits) {
            var label = IridiumUi.text(hit.bookmark().title());
            ClickGuiScreen.fit(g, label, hit.x() + 7, hit.y() + 4, .74f, hit.w() - 14, MainMenuStyle.TEXT);
        }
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
        if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (e.x() >= starX && e.x() < starX + starW && e.y() >= starY && e.y() < starY + starH) {
                var t = tab();
                if (t != null) BrowserBookmarks.get().toggle(t.title(), t.url());
                return true;
            }
            if (e.x() >= pipBtnX && e.x() < pipBtnX + pipBtnW && e.y() >= pipBtnY && e.y() < pipBtnY + pipBtnH) {
                var t = tab();
                if (t != null) {
                    if (pipTab == t) clearPip(minecraft);
                    else {
                        pipTab = t;
                        if (minecraft.level != null) onClose();
                    }
                }
                return true;
            }
            for (BookmarkHit hit : bookmarkHits) {
                if (hit.contains(e.x(), e.y())) {
                    navigateTo(hit.bookmark().url());
                    return true;
                }
            }
        }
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
