package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;

final class UiFontScreen extends Screen {
    private final Screen parent;
    private int left, top, span, row, gap, first;
    private boolean failed;

    UiFontScreen(Screen parent) {
        super(IridiumUi.tr("darkiridium.font.title"));
        this.parent = parent;
    }

    @Override protected void init() {
        span = Math.max(1, Math.min(308, width - 28));
        row = height >= 230 ? 37 : height >= 174 ? 27 : 21;
        gap = height >= 210 ? 7 : 3;
        int panel = 44 + 3 * (row + gap) + 27;
        left = (width - span) / 2;
        top = Math.max(3, (height - panel) / 2);
        first = top + (height >= 174 ? 38 : 27);
        for (var choice : UiTypography.values()) {
            int y = first + choice.ordinal() * (row + gap);
            addRenderableWidget(new FontOption(left, y, span, row, choice, () -> choose(choice)));
        }
        addRenderableWidget(new IridiumButton(left, first + 3 * (row + gap) + gap,
                Math.min(92, span), Math.min(22,row), IridiumUi.tr("gui.back"), "back",
                IridiumButton.Tone.QUIET, this::onClose));
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float delta) {
        IridiumUi.background(g,width,height);
    }

    @Override public void render(GuiGraphics g, int x, int y, float delta) {
        IridiumUi.label(g,title,left,top,1.64f,IridiumUi.TEXT,IridiumUi.Face.BOLD);
        if (height >= 174)
            IridiumUi.label(g,IridiumUi.tr("darkiridium.font.applies"),left,top+19,.82f,IridiumUi.SECONDARY);
        super.render(g,x,y,delta);
        if (failed) IridiumUi.label(g,IridiumUi.tr("darkiridium.clickgui.write_error"),
                left,first+3*(row+gap)+gap+Math.min(22,row)+4,.78f,IridiumUi.ERROR);
    }

    private void choose(UiTypography choice) {
        try {
            UiTypography.select(choice);
            failed = false;
        } catch (IOException failure) {
            failed = true;
            Darkiridium.LOGGER.warn("Could not save the interface font",failure);
        }
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    private static final class FontOption extends net.minecraft.client.gui.components.Button {
        private static final String[] NAMES = {"Poppins / Lora", "Poppins", "Classic"};
        private final UiTypography choice;

        FontOption(int x, int y, int w, int h, UiTypography choice, Runnable action) {
            super(x,y,w,h,name(choice),button->action.run(),DEFAULT_NARRATION);
            this.choice=choice;
        }

        private static Component name(UiTypography choice) {
            return choice==UiTypography.CLASSIC ? IridiumUi.tr("darkiridium.font.classic") : Component.literal(NAMES[choice.ordinal()]);
        }

        @Override protected void renderContents(GuiGraphics g,int mouseX,int mouseY,float delta) {
            boolean selected=UiTypography.active()==choice;
            int edge=isFocused()?IridiumUi.FOCUS : selected?IridiumUi.ACCENT:IridiumUi.OUTLINE;
            int ink=IridiumUi.TEXT;
            IridiumUi.surface(g,getX(),getY(),width,height,isHoveredOrFocused()?IridiumUi.SURFACE_HIGH:IridiumUi.SURFACE);
            IridiumUi.outline(g,getX(),getY(),width,height,edge);
            if(selected) IridiumUi.icon(g,"check",getRight()-21,getY()+(height-13)/2,13,IridiumUi.ACCENT);
            var font=net.minecraft.client.Minecraft.getInstance().font;
            var sample=name(choice).copy().withStyle(style->style.withFont(choice.fontFor(IridiumUi.Face.BOLD)));
            g.drawString(font,sample,getX()+12,getY()+(height>=27?4:(height-9)/2),ink,false);
            if(height>=27) {
                var detail=IridiumUi.tr("darkiridium.font."+(choice==UiTypography.CLASSIC?"classic_detail":choice.id)).copy()
                        .withStyle(style->style.withFont(choice.fontFor(IridiumUi.Face.REGULAR)));
                g.drawString(font,detail,getX()+12,getY()+height-13,IridiumUi.SECONDARY,false);
            }
        }
    }
}
