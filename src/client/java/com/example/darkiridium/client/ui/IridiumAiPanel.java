package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.ai.OpenCodeClient;
import com.example.darkiridium.client.ai.VisualActions;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.ui.IridiumUi.Face;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

final class IridiumAiPanel {
    private record Message(boolean user, String text) {}
    private static final ArrayDeque<Message> messages = new ArrayDeque<>();
    private static String modelId = System.getenv().getOrDefault("IRIDIUM_OPENCODE_MODEL", "google/gemini-flash-lite-latest");
    private static boolean busy;
    private static OpenCodeClient.Limit limit;
    private static String limitedModel;
    private static int revision;
    private final SmoothScroll scroll = new SmoothScroll();
    private int shownRevision = -1;
    private ClickGuiLayout.Rect panel;
    private EditBox message;
    private EditBox model;

    void init(ClickGuiScreen screen, ClickGuiLayout.Rect panel) {
        this.panel = panel;
        int x = panel.ix() + 10, w = panel.iw() - 20;
        message = input(screen, x, Math.round(panel.bottom()) - 28, w - 43, "darkiridium.ai.prompt", 1100);
        model = input(screen, x, panel.iy() + 28, w, "darkiridium.ai.model", 128);
        model.setValue(modelId);
        model.setResponder(id -> modelId = id);
        var send = new ClickGuiLayout.Rect(panel.right() - 49, panel.bottom() - 32, 39, 21);
        var button = new ClickGuiButton(send.ix(),send.iy(),send.iw(),send.ih(),IridiumUi.tr("darkiridium.ai.send"),"right",
                ClickGuiManager.get()::theme,()->false,false,this::send).reference(send,1.55f,ClickGuiButton.Presentation.ICON);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(button.getMessage()));
        screen.attachAiWidget(button);
    }

    private EditBox input(ClickGuiScreen screen,int x,int y,int w,String key,int maxLength) {
        var box = new EditBox(IridiumUi.inputFont(), x, y, Math.max(1,w), 13, IridiumUi.tr(key));
        box.setMaxLength(maxLength);
        box.setHint(IridiumUi.tr(key));
        box.setBordered(false);
        box.setTextColor(0xFFEAE7ED);
        return screen.attachAiWidget(box);
    }

    boolean typing(ClickGuiScreen screen) { return screen.getFocused() == message; }

    void send() {
        var mc = Minecraft.getInstance();
        String input = message.getValue().strip();
        var cooldown = currentLimit();
        if (input.isEmpty() || busy || cooldown != null && cooldown.reset() != null) return;
        if (cooldown != null) limit = null;
        add(true,input);
        message.setValue("");
        busy=true;
        var context = messages.stream().skip(Math.max(0,messages.size()-10)).map(m->(m.user() ? "Player: " : "Iridium: ") + m.text()).toList();
        String prompt = VisualActions.prompt(context);
        String requestModel = modelId.strip();
        OpenCodeClient.ask(prompt,requestModel,value->mc.execute(()-> {
            limitedModel=requestModel;
            limit=value;
        })).whenComplete((result,failure)->mc.execute(()-> {
            busy=false;
            if (failure!=null) { add(false,IridiumUi.tr("darkiridium.ai.error").getString()); return; }
            if (result.limit()!=null) { limitedModel=requestModel; limit=result.limit(); return; }
            if (requestModel.equals(limitedModel)) limit=null;
            if (result.error()!=null) { add(false,result.error()); return; }
            var answer=VisualActions.apply(result.text());
            String response=answer.text();
            if (!answer.outcomes().isEmpty()) response += "\n" + String.join("\n", answer.outcomes());
            add(false,response.strip());
            if (mc.screen instanceof ClickGuiScreen current) current.refreshVisuals();
        }));
    }

    private void add(boolean user,String text) {
        if (text.length()>3000) text=text.substring(0,3000)+"…";
        messages.add(new Message(user,text));
        while (messages.size()>24) messages.removeFirst();
        revision++;
    }

    private static OpenCodeClient.Limit currentLimit() {
        if (limit == null || !modelId.strip().equals(limitedModel)) return null;
        if (limit.reset() != null && !Instant.now().isBefore(limit.reset())) { limit = null; return null; }
        return limit;
    }

    void draw(GuiGraphics g) {
        var theme = ClickGuiManager.get().theme();
        ClickGuiDrawing.rounded(g,panel,1,"window",theme.background(),theme.frameOutline());
        int left=panel.ix()+10, right=Math.round(panel.right())-10;
        int top=panel.iy()+54, bottom=Math.round(panel.bottom())-49;
        IridiumUi.label(g, IridiumUi.text("Iridium AI"),left,panel.iy()+10,1.07f,theme.text(),Face.BOLD);
        g.fill(left,panel.iy()+44,right,panel.iy()+45,theme.outline());
        g.fill(left,Math.round(panel.bottom())-39,right,Math.round(panel.bottom())-38,theme.outline());
        var rows = new ArrayList<FormattedCharSequence>();
        if (messages.isEmpty()) {
            rows.addAll(Minecraft.getInstance().font.split(IridiumUi.tr("darkiridium.ai.empty"), Math.max(1,right-left)));
        } else for (var entry: messages) {
            Component name = IridiumUi.styled(Component.literal(entry.user() ? "› " : "Iridium · ")
                    .append(entry.text()), entry.user() ? Face.BOLD : Face.REGULAR);
            for (String line: name.getString().split("\n")) {
                rows.addAll(Minecraft.getInstance().font.split(IridiumUi.styled(Component.literal(line),entry.user()?Face.BOLD:Face.REGULAR),Math.max(1,right-left)));
            }
            rows.add(FormattedCharSequence.EMPTY);
        }
        float viewport=Math.max(1,bottom-top);
        scroll.resize(rows.size()*12,viewport);
        if (shownRevision!=revision) { scroll.move(rows.size()*12); shownRevision=revision; }
        int offset=Math.round(scroll.update());
        g.enableScissor(left,top,right,bottom);
        try {
            var font=Minecraft.getInstance().font;
            for (int i=Math.max(0,offset/12);i<rows.size();i++){
                int y=top+i*12-offset;
                if (y>=bottom) break;
                g.drawString(font,rows.get(i),left,y,theme.text(),false);
            }
        } finally { g.disableScissor(); }
        var cooldown = currentLimit();
        Component state = cooldown!=null ? cooldown.reset()==null ? IridiumUi.tr("darkiridium.ai.rate_unknown")
                : IridiumUi.tr("darkiridium.ai.rate_until",DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")
                    .withZone(ZoneId.systemDefault()).format(cooldown.reset()))
                : IridiumUi.tr(busy?"darkiridium.ai.busy":"darkiridium.ai.backend");
        ClickGuiScreen.fit(g,state,left,bottom+2,.76f,right-left,cooldown!=null?IridiumUi.ERROR:theme.secondary());
    }

    boolean scroll(double x,double y,double steps) {
        if (panel==null || x<panel.x() || x>panel.right() || y<panel.y() || y>panel.bottom()) return false;
        scroll.move(-steps*34);
        return true;
    }
}
