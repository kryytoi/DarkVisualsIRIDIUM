package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.ai.OpenCodeClient;
import com.example.darkiridium.client.ai.VisualActions;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.ui.IridiumUi.Face;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class IridiumAiPanel {
    private record Message(boolean user, String text) {}
    private static final ArrayDeque<Message> messages = new ArrayDeque<>();
    private static final Map<String, OpenCodeClient.Limit> limitedModels = new LinkedHashMap<>();
    private static VisualActions.Snapshot undoSnapshot;
    private static boolean busy;
    private static OpenCodeClient.Limit lastLimit;
    private static int revision;
    private final SmoothScroll scroll = new SmoothScroll();
    private int shownRevision = -1;
    private ClickGuiLayout.Rect panel;
    private EditBox message;
    private ClickGuiButton undoButton;

    void init(ClickGuiScreen screen, ClickGuiLayout.Rect panel) {
        this.panel = panel;
        int x = panel.ix() + 10, w = panel.iw() - 20;

        var undoRect = new ClickGuiLayout.Rect(panel.right() - 28, panel.y() + 7, 18, 18);
        undoButton = new ClickGuiButton(undoRect.ix(), undoRect.iy(), undoRect.iw(), undoRect.ih(),
                IridiumUi.tr("darkiridium.ai.undo"), "back", ClickGuiManager.get()::theme,
                () -> false, false, () -> undo(screen))
                .reference(undoRect, 1.35f, ClickGuiButton.Presentation.ICON);
        undoButton.active = undoSnapshot != null && !busy;
        undoButton.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.ai.undo")));
        screen.attachAiWidget(undoButton);

        String[] presetKeys = {"winter", "pvp", "neon"};
        int chipGap = 4;
        int chipW = Math.max(24, (w - chipGap * 2) / 3);
        int chipY = Math.round(panel.bottom()) - 56;
        for (int i = 0; i < presetKeys.length; i++) {
            String key = presetKeys[i];
            var rect = new ClickGuiLayout.Rect(x + i * (chipW + chipGap), chipY, chipW, 15);
            var chip = new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(),
                    IridiumUi.tr("darkiridium.ai.preset." + key), null, ClickGuiManager.get()::theme,
                    () -> false, false, () -> sendText(IridiumUi.tr("darkiridium.ai.preset." + key + ".prompt").getString()))
                    .reference(rect, 1.05f, ClickGuiButton.Presentation.ROW);
            chip.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.ai.preset." + key + ".prompt")));
            screen.attachAiWidget(chip);
        }

        message = input(screen, x, Math.round(panel.bottom()) - 28, w - 43, "darkiridium.ai.prompt", 1100);
        var send = new ClickGuiLayout.Rect(panel.right() - 49, panel.bottom() - 32, 39, 21);
        var button = new ClickGuiButton(send.ix(),send.iy(),send.iw(),send.ih(),IridiumUi.tr("darkiridium.ai.send"),"right",
                ClickGuiManager.get()::theme,()->false,false,this::send).reference(send,1.55f,ClickGuiButton.Presentation.ICON);
        button.setTooltip(Tooltip.create(button.getMessage()));
        screen.attachAiWidget(button);
    }

    private void undo(ClickGuiScreen screen) {
        if (undoSnapshot == null || busy) return;
        try {
            undoSnapshot.restore();
            undoSnapshot = null;
            if (undoButton != null) undoButton.active = false;
            add(false, IridiumUi.tr("darkiridium.ai.undone").getString());
            screen.refreshVisuals();
        } catch (IOException failure) {
            add(false, IridiumUi.tr("darkiridium.clickgui.write_error").getString());
        }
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
        String input = message.getValue().strip();
        if (!input.isEmpty()) sendText(input);
    }

    private void sendText(String input) {
        var mc = Minecraft.getInstance();
        if (input.isEmpty() || busy) return;
        add(true, input);
        if (message != null) message.setValue("");
        busy = true;
        if (undoButton != null) undoButton.active = false;
        lastLimit = null;
        var context = messages.stream().skip(Math.max(0, messages.size() - 10))
                .map(m -> (m.user() ? "Player: " : "Iridium: ") + m.text()).toList();
        String prompt = VisualActions.prompt(context);
        Set<String> unavailable = activeLimitedModels();
        OpenCodeClient.askAuto(prompt, unavailable, (model, value) -> mc.execute(() -> {
            if (!model.isBlank()) limitedModels.put(model, value);
            lastLimit = value;
        })).whenComplete((result, failure) -> mc.execute(() -> {
            busy = false;
            if (failure != null) {
                add(false, IridiumUi.tr("darkiridium.ai.error").getString());
                updateUndoButton();
                return;
            }
            if (result.error() != null) {
                if (result.limit() != null) lastLimit = result.limit();
                add(false, result.error());
                updateUndoButton();
                return;
            }
            if (result.limit() != null) {
                lastLimit = result.limit();
                add(false, result.limit().message() == null || result.limit().message().isBlank()
                        ? IridiumUi.tr("darkiridium.ai.rate_unknown").getString()
                        : result.limit().message());
                updateUndoButton();
                return;
            }
            lastLimit = null;
            VisualActions.Snapshot before = VisualActions.Snapshot.capture();
            var answer = VisualActions.apply(result.text());
            if (!answer.outcomes().isEmpty() && answer.outcomes().stream().anyMatch(s -> s.startsWith("✓"))) {
                undoSnapshot = before;
            }
            String response = answer.text();
            if (!answer.outcomes().isEmpty()) response += "\n" + String.join("\n", answer.outcomes());
            add(false, response.strip());
            updateUndoButton();
            if (mc.screen instanceof ClickGuiScreen current) current.refreshVisuals();
        }));
    }

    private void updateUndoButton() {
        if (undoButton != null) undoButton.active = undoSnapshot != null && !busy;
    }

    private static Set<String> activeLimitedModels() {
        Instant now = Instant.now();
        limitedModels.entrySet().removeIf(e -> e.getValue().reset() != null && !now.isBefore(e.getValue().reset()));
        return new LinkedHashSet<>(limitedModels.keySet());
    }

    private void add(boolean user,String text) {
        if (text.length()>3000) text=text.substring(0,3000)+"…";
        messages.add(new Message(user,text));
        while (messages.size()>24) messages.removeFirst();
        revision++;
    }

    private static OpenCodeClient.Limit currentLimit() {
        if (lastLimit == null) return null;
        if (lastLimit.reset() != null && !Instant.now().isBefore(lastLimit.reset())) { lastLimit = null; return null; }
        return lastLimit;
    }

    void draw(GuiGraphics g) {
        var theme = ClickGuiManager.get().theme();
        ClickGuiDrawing.rounded(g,panel,1,"window",theme.background(),theme.frameOutline());
        int left=panel.ix()+10, right=Math.round(panel.right())-10;
        int top=panel.iy()+36, bottom=Math.round(panel.bottom())-72;
        IridiumUi.label(g, IridiumUi.text("Iridium AI"),left,panel.iy()+10,1.07f,theme.text(),Face.BOLD);
        g.fill(left,panel.iy()+28,right,panel.iy()+29,theme.outline());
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
        ClickGuiScreen.fit(g,state,left,bottom+3,.76f,right-left,cooldown!=null?IridiumUi.ERROR:theme.secondary());
    }

    boolean scroll(double x,double y,double steps) {
        if (panel==null || x<panel.x() || x>panel.right() || y<panel.y() || y>panel.bottom()) return false;
        scroll.move(-steps*34);
        return true;
    }
}
