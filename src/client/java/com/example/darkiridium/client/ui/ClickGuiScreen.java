package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.MarkerWorld;
import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.clickgui.WorldMarker;
import com.example.darkiridium.client.feature.ClientFeature;
import dev.darkvisuals.client.ui.cosmetics.CosmeticsScreen;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.Cosmetics;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public final class ClickGuiScreen extends AnimatedClickGuiScreen {
    public enum Tab {
        VISUALS("Visuals", "eye"), UTILITY("Utility", "sliders"), FRIENDS("Friends", "account"),
        CONFIGS("Configs", "layers"), MARKERS("Markers", "pin"), THEMES("Themes", "droplet"),
        COSMETICS("Cosmetics","glasses");
        final String label, icon;
        Tab(String label, String icon) { this.label = label; this.icon = icon; }
    }
    @FunctionalInterface interface Action { void run() throws IOException; }
    private final ClickGuiManager manager = ClickGuiManager.get();
    private final List<AbstractWidget> entries = new ArrayList<>();
    private final ClickGuiList list = new ClickGuiList();
    private final IridiumAiPanel aiPanel = new IridiumAiPanel();
    private boolean aiOpen;
    private Tab tab = Tab.VISUALS;
    private ClickGuiLayout layout;
    private EditBox search;
    private String query = "", status;
    private int total;
    private Tab pending,transitionFrom;
    private long transitionStart;
    private boolean transitioned;
    private float sectionOpacity=1,tabProgress=1;
    private ClientFeature bindingFeature;
    private final java.util.Map<ClientFeature,ClickGuiButton> bindButtons=new java.util.LinkedHashMap<>();

    public ClickGuiScreen() { super(IridiumUi.tr("darkiridium.clickgui.title")); }
    ClickGuiManager manager() { return manager; }

    @Override protected void init() {
        manager.initialize();
        int reserved = aiOpen ? Math.min(288, Math.max(118, (int)(width * .34))) : 0;
        layout = ClickGuiLayout.calculate(width - reserved, height);
        motionBounds(layout.panel());
        entries.clear(); search = null;
        if (aiOpen) {
            var content = layout.panel();
            int w = Math.min(reserved - 10, width - Math.round(content.right()) - 14);
            int h = Math.max(132, Math.min(height - 14, Math.round(content.height())));
            aiPanel.init(this,new ClickGuiLayout.Rect(content.right() + 7, (height-h)/2f, w, h));
        }
        for (Tab candidate : Tab.values()) {
            var rect = layout.tab(candidate.ordinal());
            addRenderableWidget(referenceButton(rect, IridiumUi.text(candidate.label), candidate.icon,
                    () -> tab == candidate, false, ClickGuiButton.Presentation.TAB, () -> {
                        switchTab(candidate);
                    }));
        }
        addRenderableWidget(referenceButton(layout.close(), IridiumUi.tr("darkiridium.clickgui.close"), "logout",
                () -> false, false, ClickGuiButton.Presentation.ICON, this::onClose));
        var settings=addRenderableWidget(referenceButton(layout.settings(),IridiumUi.tr("darkiridium.clickgui.settings"),"settings",
                ()->false,false,ClickGuiButton.Presentation.ICON,()->minecraft.setScreen(new ClickGuiSettingsScreen(this))));
        settings.setTooltip(Tooltip.create(settings.getMessage()));
        if (tab == Tab.CONFIGS || tab == Tab.MARKERS || tab == Tab.THEMES) {
            ClickGuiButton create = addRenderableWidget(referenceButton(layout.create(),
                    IridiumUi.tr("darkiridium.clickgui.create." + tab.name().toLowerCase(Locale.ROOT)), "add", () -> false,
                    false, ClickGuiButton.Presentation.ICON, () -> minecraft.setScreen(new ClickGuiEditScreen(this, tab))));
            create.active = !manager.loadFailed() && (tab != Tab.MARKERS || MarkerWorld.current(minecraft) != null);
            create.setTooltip(Tooltip.create(create.getMessage()));
        } else if (tab == Tab.COSMETICS) {
            var module = darkvisuals.getInstance().getModuleManager().getModule(Cosmetics.class);
            if (module != null) {
                var collection = addRenderableWidget(referenceButton(layout.create(),
                        IridiumUi.tr("darkiridium.cosmetics.collection"), "layers", () -> false, false,
                        ClickGuiButton.Presentation.ICON, () -> minecraft.setScreen(new CosmeticsScreen(module, this))));
                collection.setTooltip(Tooltip.create(collection.getMessage()));
            }
        } else if (tab == Tab.FRIENDS) {
            var add = addRenderableWidget(referenceButton(layout.create(), IridiumUi.tr("darkiridium.friends.add"),
                    "add", () -> false, false, ClickGuiButton.Presentation.ICON,
                    () -> minecraft.setScreen(new FriendAddScreen(this))));
            add.setTooltip(Tooltip.create(add.getMessage()));
        }
        if (tab == Tab.COSMETICS) {
            var rect = new ClickGuiLayout.Rect(layout.rx(1875),layout.ry(30),layout.p(165),layout.p(88));
            var wardrobe=addRenderableWidget(referenceButton(rect,IridiumUi.tr("darkiridium.wardrobe.title"),"glasses",
                    ()->false,false,ClickGuiButton.Presentation.ICON,()->minecraft.setScreen(new WardrobeScreen(this))));
            wardrobe.setTooltip(Tooltip.create(wardrobe.getMessage()));
        }
        search = addRenderableWidget(new ClickGuiSearchBox(layout, IridiumUi.tr("darkiridium.clickgui.search"), () -> manager.theme().hint()));
        search.setTextColor(manager.theme().text()); search.setValue(query);
        search.setResponder(value -> { query = value; list.reset(); rebuildEntries(); });
        var ai = new ClickGuiLayout.Rect(layout.rx(1434),layout.footerY()+layout.p(24),layout.p(240),layout.p(57));
        addRenderableWidget(referenceButton(ai,IridiumUi.text("Iridium AI"),null,()->aiOpen,false,
                ClickGuiButton.Presentation.ROW,()->{aiOpen=!aiOpen; rebuildWidgets();}));
        rebuildEntries();
    }

    <T extends net.minecraft.client.gui.components.AbstractWidget> T attachAiWidget(T widget) { return addRenderableWidget(widget); }
    void refreshVisuals() { rebuildEntries(); }

    private ClickGuiButton button(float x, float y, float w, float h, Component label, String icon,
                                  BooleanSupplier selected, boolean danger, Runnable action) {
        return referenceButton(new ClickGuiLayout.Rect(x,y,w,h), label, icon, selected, danger,
                w <= layout.rowHeight() ? ClickGuiButton.Presentation.ICON : ClickGuiButton.Presentation.ROW, action);
    }
    private ClickGuiButton referenceButton(ClickGuiLayout.Rect rect, Component label, String icon, BooleanSupplier selected,
                                           boolean danger, ClickGuiButton.Presentation presentation, Runnable action) {
        return new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(), label, icon, manager::theme, selected, danger, action)
                .reference(rect, layout.scale(), presentation);
    }
    private void entry(ClickGuiButton button) {
        button.active &= !manager.loadFailed();
        if (button.getWidth() <= 32) button.setTooltip(Tooltip.create(button.getMessage()));
        entries.add(addWidget(button));
        list.add(button);
    }
    private boolean matches(ClientFeature feature) {
        return matchesQuery(IridiumUi.tr(feature.nameKey()).getString()) || matchesQuery(feature.id());
    }
    private boolean matchesQuery(String value) { return value.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT)); }
    private void rebuildEntries() {
        boolean restoreFocus = entries.contains(getFocused());
        if (restoreFocus) clearFocus();
        entries.forEach(this::removeWidget); entries.clear();
        bindButtons.clear();
        list.clear();
        try {
            List<?> items;
            if (tab == Tab.FRIENDS) {
                List<Object> friends = new java.util.ArrayList<>();
                manager.features().features().stream().filter(feature -> feature.id().equals("friends"))
                        .filter(this::matches).forEach(friends::add);
                dev.darkvisuals.client.managers.FriendsManager.getFriends().stream()
                        .filter(this::matchesQuery).forEach(friends::add);
                items = friends;
            } else items = switch (tab) {
                case VISUALS, UTILITY -> manager.features().features().stream()
                        .filter(feature -> feature.category() == (tab == Tab.VISUALS ? ClientFeature.Category.VISUALS : ClientFeature.Category.UTILITY))
                        .filter(feature -> tab != Tab.VISUALS || !feature.id().equals("friends"))
                        .filter(this::matches).toList();
                case CONFIGS -> manager.configs().stream().filter(this::matchesQuery).toList();
                case MARKERS -> manager.markers().stream().filter(marker -> marker.belongsTo(
                        MarkerWorld.current(minecraft), minecraft.level == null ? "" : MarkerWorld.dimension(minecraft)))
                        .filter(marker -> matchesQuery(marker.name())).toList();
                case THEMES -> manager.themes().stream().filter(theme -> matchesQuery(theme.name())).toList();
                case COSMETICS -> matchesQuery(IridiumUi.tr("darkiridium.cosmetics.glasses").getString()) ? List.of("glasses") : List.of();
                case FRIENDS -> List.of();
            };
            total = items.size();
            float contentHeight = tab == Tab.COSMETICS || total == 0 ? 0 : (total - 1) * layout.rowPitch() + layout.rowHeight();
            boolean scrollbar = contentHeight > layout.contentHeight();
            list.configure(new ClickGuiLayout.Rect(layout.contentX(), layout.contentY(), layout.contentWidth(), layout.contentHeight()), contentHeight);
            for (int index = 0; index < total; index++) {
                float y = layout.contentY() + index * layout.rowPitch(), x = layout.contentX();
                float w = layout.contentWidth() - (scrollbar ? layout.p(20) + 2 : 0);
                float rowHeight = layout.rowHeight(), deleteWidth = rowHeight, gap = layout.p(12);
                switch (tab) {
                    case VISUALS, UTILITY, FRIENDS -> {
                        Object item = items.get(index);
                        if (item instanceof ClientFeature feature) {
                            featureRow(x, y, w, rowHeight, gap, feature);
                        } else {
                            String name = (String) item;
                            entry(button(x, y, w - deleteWidth - gap, rowHeight, IridiumUi.text(name),
                                    "account", () -> false, false, () -> {}));
                            entry(button(x + w - deleteWidth, y, deleteWidth, rowHeight,
                                    IridiumUi.tr("darkiridium.clickgui.delete.item", name), "delete", () -> false, true,
                                    () -> confirm(name, () -> dev.darkvisuals.client.managers.FriendsManager.removeFriend(name))));
                        }
                    }
                    case CONFIGS -> {
                        String name = (String) items.get(index);
                        entry(button(x, y, w - deleteWidth - gap, rowHeight, IridiumUi.text(name), "right", () -> false, false,
                                () -> perform(() -> manager.loadConfig(name), "darkiridium.clickgui.loaded")));
                        entry(button(x + w - deleteWidth, y, deleteWidth, rowHeight, IridiumUi.tr("darkiridium.clickgui.delete.item", name), "delete", () -> false, true,
                                () -> confirm(name, () -> manager.deleteConfig(name))));
                    }
                    case MARKERS -> {
                        var marker = (WorldMarker) items.get(index);
                        var label = IridiumUi.tr("darkiridium.clickgui.feature", IridiumUi.text(marker.name()),
                                IridiumUi.tr(marker.visible() ? "options.on" : "options.off"));
                        ClickGuiButton markerButton = button(x, y, w - deleteWidth - gap, rowHeight, label, "pin", marker::visible, false,
                                () -> perform(() -> manager.toggleMarker(marker), "darkiridium.clickgui.saved"));
                        markerButton.setTooltip(Tooltip.create(IridiumUi.text(marker.x() + " / " + marker.y() + " / " + marker.z())));
                        entry(markerButton);
                        entry(button(x + w - deleteWidth, y, deleteWidth, rowHeight, IridiumUi.tr("darkiridium.clickgui.delete.item", marker.name()), "delete", () -> false, true,
                                () -> confirm(marker.name(), () -> manager.deleteMarker(marker))));
                    }
                    case THEMES -> {
                        var theme = (GuiTheme) items.get(index);
                        String icon = manager.theme().id().equals(theme.id()) ? "check" : "settings";
                        entry(button(x, y, w - (theme.builtin() ? 0 : deleteWidth + gap), rowHeight, IridiumUi.text(theme.name()), icon,
                                () -> manager.theme().id().equals(theme.id()), false,
                                () -> perform(() -> manager.selectTheme(theme), "darkiridium.clickgui.saved")));
                        if (!theme.builtin()) entry(button(x + w - deleteWidth, y, deleteWidth, rowHeight, IridiumUi.tr("darkiridium.clickgui.delete.item", theme.name()),
                                "delete", () -> false, true, () -> confirm(theme.name(), () -> manager.deleteTheme(theme))));
                    }
                    case COSMETICS -> {
                        var details=layout.cosmeticDetails();
                        var label=IridiumUi.tr(manager.glassesEnabled()?"darkiridium.cosmetics.unequip":"darkiridium.cosmetics.equip");
                        var action = new ClickGuiLayout.Rect(details.x()+layout.p(44),details.bottom()-layout.p(132),
                                details.width()-layout.p(88),layout.p(88));
                        entry(new ClickGuiButton(action.ix(), action.iy(), action.iw(), action.ih(), label,
                                null, manager::theme, () -> !manager.glassesEnabled(), false,
                                () -> perform(manager::toggleGlasses,"darkiridium.clickgui.saved"))
                                .reference(action, layout.scale() * 2.8f, ClickGuiButton.Presentation.CATALOG_ACTION));
                    }
                }
            }
        } catch (IOException failure) {
            total = 0; status = "darkiridium.clickgui.read_error";
            list.configure(new ClickGuiLayout.Rect(layout.contentX(), layout.contentY(), layout.contentWidth(), layout.contentHeight()), 0);
            Darkiridium.LOGGER.warn("Could not list ClickGUI configurations", failure);
        }
        if (restoreFocus && !entries.isEmpty()) setFocused(entries.getFirst());
    }
    private void featureRow(float x, float y, float w, float rowHeight, float gap, ClientFeature feature) {
        float bindWidth = layout.p(176), gearWidth = rowHeight;
        ClickGuiButton featureButton = button(x, y, w - bindWidth - gearWidth - gap * 2, rowHeight, featureLabel(feature),
                feature.isEnabled() ? "check" : "eye",
                feature::isEnabled, false, () -> perform(() -> manager.toggle(feature), "darkiridium.clickgui.saved"));
        featureButton.active = !manager.loadFailed();
        featureButton.setTooltip(Tooltip.create(IridiumUi.tr(feature.descriptionKey())));
        entry(featureButton);
        var gear = button(x + w - bindWidth - gearWidth - gap, y, gearWidth, rowHeight,
                IridiumUi.tr("darkiridium.feature.settings", IridiumUi.tr(feature.nameKey())), "settings", () -> false, false,
                () -> minecraft.setScreen(new FeatureSettingsScreen(this, feature)));
        gear.setTooltip(Tooltip.create(gear.getMessage()));
        entry(gear);
        var bindRect = new ClickGuiLayout.Rect(x + w - bindWidth, y, bindWidth, rowHeight);
        var bind = button(bindRect.x(), bindRect.y(), bindRect.width(), bindRect.height(),
                bindingFeature == feature ? IridiumUi.text("…") : IridiumUi.text(manager.bind(feature) < 0 ? "BIND" :
                        "BIND · " + com.example.darkiridium.client.feature.FeatureBinds.keyName(manager.bind(feature)).getString()),
                null, () -> bindingFeature == feature, false, () -> {
                    bindingFeature = feature; clearFocus(); status = "darkiridium.bind.capture"; rebuildEntries();
                });
        bind.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.bind.tooltip")));
        bindButtons.put(feature, bind);
        entry(bind);
    }

    private void switchTab(Tab candidate) {
        if(pending!=null || candidate==tab) return;
        pending=candidate; transitionFrom=tab; transitionStart=System.nanoTime(); transitioned=false;
    }
    private void updateTransition() {
        if(pending==null) { sectionOpacity=1; tabProgress=1; return; }
        tabProgress=Math.clamp((System.nanoTime()-transitionStart)/260_000_000f,0,1);
        sectionOpacity=ClickGuiMotion.contentOpacity(tabProgress);
        if(!transitioned && tabProgress>=.5f) {
            tab=pending; transitioned=true; list.reset(); query=""; status=null; rebuildWidgets();
        }
        if(tabProgress>=1) { pending=null; sectionOpacity=1; }
    }
    private ClickGuiLayout.Rect selectionRect() {
        if(pending==null) return layout.tab(tab.ordinal());
        var from=layout.tab(transitionFrom.ordinal()); var to=layout.tab(pending.ordinal());
        float t=ClickGuiMotion.ease(tabProgress);
        return new ClickGuiLayout.Rect(from.x()+(to.x()-from.x())*t,from.y(),from.width()+(to.width()-from.width())*t,from.height());
    }
    private Component featureLabel(ClientFeature feature) {
        return IridiumUi.tr("darkiridium.clickgui.feature", IridiumUi.tr(feature.nameKey()),
                IridiumUi.tr(feature.isEnabled() ? "options.on" : "options.off"));
    }
    boolean perform(Action action, String success) {
        try { action.run(); status = success; rebuildEntries(); return true; }
        catch (IOException | RuntimeException failure) {
            status = success.equals("darkiridium.clickgui.loaded") ? "darkiridium.clickgui.read_error" : "darkiridium.clickgui.write_error";
            Darkiridium.LOGGER.warn("ClickGUI action failed", failure);
            return false;
        }
    }
    private void confirm(String name, Action action) {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) perform(action, "darkiridium.clickgui.deleted");
            minecraft.setScreen(this);
        }, IridiumUi.tr("darkiridium.clickgui.delete.title"), IridiumUi.tr("darkiridium.clickgui.delete.confirm", name)) {
            @Override public boolean isPauseScreen() { return false; }
            @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
                graphics.fill(0, 0, width, height, 0xAA060609);
            }
            @Override public boolean keyPressed(KeyEvent event) {
                if (ClickGuiKeybind.matches(event)) { ClickGuiScreen.this.closeFromChild(); return true; }
                return super.keyPressed(event);
            }
        });
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        updateTransition();
        renderFrame(graphics,mouseX,mouseY,(mx,my)->drawWindow(graphics,mx,my,delta));
    }
    private void drawWindow(GuiGraphics graphics,int mouseX,int mouseY,float delta) {
        var theme = manager.theme();
        ClickGuiDrawing.rounded(graphics, layout.panel(), layout.scale(), "window", theme.background(), theme.frameOutline());
        var logo = layout.logo();
        graphics.pose().pushMatrix(); graphics.pose().translate(logo.x(), logo.y()); graphics.pose().scale(logo.width()/320, logo.height()/320);
        IridiumUi.logo(graphics, 0, 0, 320,ClickGuiDrawing.color(-1)); graphics.pose().popMatrix();
        ClickGuiText.label(graphics, IridiumUi.text("Dark Iridium"), layout.rx(185), layout.ry(62), layout.p(36),
                ClickGuiText.Face.SEMIBOLD, theme.text());
        ClickGuiDrawing.rounded(graphics, layout.navigation(), layout.scale(), "group", theme.surface(), theme.outline());
        ClickGuiDrawing.rounded(graphics,selectionRect(),layout.scale(),"tab",theme.selection(),0);
        if (theme.id().equals("iridium")) ClickGuiDrawing.separator(graphics, layout);
        else graphics.fill(Math.round(layout.x()), Math.round(layout.headerLineY()), Math.round(layout.panel().right()),
                Math.round(layout.headerLineY()+layout.p(2)), ClickGuiDrawing.color(theme.outline()));
        if (search != null) {
            search.setTextColor(ClickGuiDrawing.color(theme.text()));
            ClickGuiDrawing.rounded(graphics, layout.search(), layout.scale(), "control", theme.surface(),
                    search.isFocused() ? theme.accent() : theme.outline());
            ClickGuiDrawing.icon(graphics, "search", layout.rx(86), layout.ry(216), layout.p(32), theme.hint());
        }
        float opacity=ClickGuiDrawing.opacity(); ClickGuiDrawing.opacity(opacity*sectionOpacity);
        if(tab==Tab.COSMETICS && total>0) renderCosmetics(graphics,mouseX,mouseY);
        if (total == 0) {
            String key = !query.isBlank() ? "darkiridium.clickgui.no_results" : "darkiridium.clickgui.empty." + tab.name().toLowerCase(Locale.ROOT);
            var message = IridiumUi.tr(key);
            float fontSize = Math.min(layout.p(36), layout.contentWidth() * 11 / Math.max(1, ClickGuiText.bounds(message, ClickGuiText.Face.MEDIUM).width()));
            float center = layout.panel().x() + layout.panel().width() / 2f;
            ClickGuiText.centered(graphics, message, center, layout.emptyTitleY(), fontSize, ClickGuiText.Face.MEDIUM, theme.text());
            if (tab == Tab.VISUALS || tab == Tab.UTILITY) {
                var help = IridiumUi.tr("darkiridium.clickgui.future");
                fontSize = Math.min(layout.p(28), layout.contentWidth() * 11 / Math.max(1, ClickGuiText.bounds(help, ClickGuiText.Face.REGULAR).width()));
                ClickGuiText.centered(graphics, help, center, layout.emptyTitleY()+layout.p(64), fontSize,
                        ClickGuiText.Face.REGULAR, theme.secondary());
            }
        }
        ClickGuiDrawing.opacity(opacity);
        list.update();
        list.draw(graphics, mouseX, mouseY, delta, sectionOpacity, theme);
        if (aiOpen) aiPanel.draw(graphics);
        super.render(graphics, mouseX, mouseY, delta);
        String displayStatus = manager.loadFailed() ? "darkiridium.clickgui.read_error" : status;
        graphics.fill(Math.round(layout.x()), Math.round(layout.footerY()), Math.round(layout.panel().right()),
                Math.round(layout.footerY()+layout.p(2)), ClickGuiDrawing.color(theme.outline()));
        if (displayStatus == null) {
            var prefix = IridiumUi.tr("darkiridium.clickgui.count.prefix");
            ClickGuiText.label(graphics, prefix, layout.rx(50), layout.footerY()+layout.p(44), layout.p(26), ClickGuiText.Face.REGULAR, theme.secondary());
            ClickGuiText.label(graphics, IridiumUi.text(Integer.toString(total)), layout.rx(58)+ClickGuiText.advance(prefix,layout.p(26),ClickGuiText.Face.REGULAR),
                    layout.footerY()+layout.p(44), layout.p(26), ClickGuiText.Face.MEDIUM, theme.text());
        } else ClickGuiText.label(graphics, IridiumUi.tr(displayStatus), layout.rx(50), layout.footerY()+layout.p(44), layout.p(26),
                ClickGuiText.Face.REGULAR, theme.secondary());
        renderKeyHints(graphics, theme);
        var panel = layout.panel();
        com.example.darkiridium.client.visual.NewYear.drawClickGui(graphics, panel.ix(), panel.iy(), panel.iw(), panel.ih());
        com.example.darkiridium.client.visual.MerryChristmas.drawClickGui(graphics, panel.ix(), panel.iy(), panel.iw(), panel.ih());
    }
    private void renderKeyHints(GuiGraphics graphics, GuiTheme theme) {
        float y = layout.footerY()+layout.p(28), fontSize = layout.p(25), gap = layout.p(16);
        var escape = new ClickGuiLayout.Rect(layout.rx(2270), y, layout.p(80), layout.p(52));
        var join = IridiumUi.tr("darkiridium.clickgui.or");
        float joinWidth = ClickGuiText.advance(join, layout.p(26), ClickGuiText.Face.REGULAR);
        float joinX = escape.x()-gap-joinWidth;
        var keyName = ClickGuiKeybind.keyName();
        float keyWidth = ClickGuiText.advance(keyName, fontSize, ClickGuiText.Face.MONO)+layout.p(36);
        var key = new ClickGuiLayout.Rect(joinX-gap-keyWidth,y,keyWidth,layout.p(52));
        ClickGuiDrawing.rounded(graphics, key, layout.scale(), "key", theme.keySurface(), theme.frameOutline());
        ClickGuiDrawing.rounded(graphics, escape, layout.scale(), "key", theme.keySurface(), theme.frameOutline());
        float keyTextHeight = ClickGuiText.bounds(keyName,ClickGuiText.Face.MONO).height()*fontSize/11;
        ClickGuiText.centered(graphics,keyName,key.x()+key.width()/2,y+(key.height()-keyTextHeight)/2,fontSize,ClickGuiText.Face.MONO,theme.keyText());
        var escText = IridiumUi.text("Esc");
        float escTextHeight = ClickGuiText.bounds(escText,ClickGuiText.Face.MONO).height()*fontSize/11;
        ClickGuiText.centered(graphics,escText,escape.x()+escape.width()/2,y+(escape.height()-escTextHeight)/2,fontSize,ClickGuiText.Face.MONO,theme.keyText());
        ClickGuiText.label(graphics,join,joinX,y+layout.p(15),layout.p(26),ClickGuiText.Face.REGULAR,theme.secondary());
    }
    private void renderCosmetics(GuiGraphics graphics,int mouseX,int mouseY) {
        var theme=manager.theme(); var details=layout.cosmeticDetails(); var preview=layout.cosmeticPreview();
        ClickGuiDrawing.rounded(graphics,details,layout.scale(),"control",theme.surface(),theme.outline());
        IridiumUi.surface(graphics, preview.ix(), preview.iy(), preview.iw(), preview.ih(), ClickGuiDrawing.color(IridiumUi.TEXT));
        boolean equipped = manager.glassesEnabled();
        float left = details.x()+layout.p(44);
        ClickGuiText.label(graphics,IridiumUi.tr("darkiridium.cosmetics.glasses"),left,details.y()+layout.p(52),
                layout.p(56),ClickGuiText.Face.SEMIBOLD,theme.text());
        int lineX = Math.round(left), lineY = Math.round(details.y()+layout.p(144));
        graphics.fill(lineX,lineY,Math.round(details.right()-layout.p(44)),lineY+1,ClickGuiDrawing.color(theme.outline()));
        String[] lines={"frame","lenses","local"};
        for(int i=0;i<lines.length;i++) ClickGuiText.label(graphics,IridiumUi.tr("darkiridium.cosmetics."+lines[i]),
                left,details.y()+layout.p(200+i*56),layout.p(34),ClickGuiText.Face.REGULAR,theme.secondary());
        ClickGuiText.label(graphics,IridiumUi.tr("darkiridium.cosmetics.preview"),preview.x()+layout.p(44),preview.y()+layout.p(52),
                layout.p(38),ClickGuiText.Face.SEMIBOLD,IridiumUi.ON_PRIMARY);
        ClickGuiText.label(graphics,IridiumUi.tr(equipped ? "darkiridium.cosmetics.equipped" : "darkiridium.cosmetics.try_on"),
                preview.x()+layout.p(44),preview.bottom()-layout.p(72),layout.p(32),ClickGuiText.Face.REGULAR,
                equipped ? IridiumUi.blend(IridiumUi.ON_PRIMARY,0xFF788C5D,.68f)
                         : IridiumUi.blend(IridiumUi.ON_PRIMARY,IridiumUi.MUTED,.55f));
        if(minecraft.player!=null && ClickGuiDrawing.opacity()>.015f) {
            var a=graphics.pose().transformPosition(new org.joml.Vector2f(preview.x()+layout.p(24),preview.y()+layout.p(108)));
            var b=graphics.pose().transformPosition(new org.joml.Vector2f(preview.right()-layout.p(24),preview.bottom()-layout.p(90)));
            var pointer=graphics.pose().transformPosition(new org.joml.Vector2f(mouseX,mouseY));
            float zoom=(b.y-a.y)*.42f;
            com.example.darkiridium.client.cosmetic.GlassesPreview.extract(ClickGuiDrawing.opacity(),()->
                    net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                            Math.round(a.x),Math.round(a.y),Math.round(b.x),Math.round(b.y),Math.round(zoom),0,
                            pointer.x,pointer.y,minecraft.player));
        }
    }
    static void fit(GuiGraphics graphics, Component value, float x, float y, float scale, float width, int color) {
        IridiumUi.label(graphics, value, x, y, Math.min(scale, width / Math.max(1, IridiumUi.bounds(value).width())), color);
    }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) { }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    void closeFromChild() { minecraft.setScreen(this); onClose(); }
    @Override protected boolean clickLocal(MouseButtonEvent event, boolean doubleClick) {
        if(event.button()==1) for(var entry:bindButtons.entrySet()) {
            if(entry.getValue().isMouseOver(event.x(), event.y())) {
                bindingFeature=null; perform(()->manager.setBind(entry.getKey(),-1),"darkiridium.bind.cleared"); return true;
            }
        }
        if(pending!=null && event.y()>=layout.contentY() && event.y()<=layout.footerY()
                && event.x()>=layout.contentX() && event.x()<=layout.contentX()+layout.contentWidth()) return true;
        if (search != null && event.button() == 0 && event.x() >= layout.search().x()
                && event.x() <= layout.search().right()
                && event.y() >= layout.search().y() && event.y() <= layout.search().bottom()) {
            setFocused(search); setDragging(true); search.onClick(event, doubleClick); return true;
        }
        return super.clickLocal(event, doubleClick);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (aiOpen && event.key()==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { aiOpen=false; rebuildWidgets(); return true; }
        if (aiOpen && aiPanel.typing(this) && (event.key()==org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || event.key()==org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            aiPanel.send(); return true;
        }
        if(bindingFeature!=null) {
            var feature=bindingFeature; bindingFeature=null;
            if(event.key()==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { status="darkiridium.bind.cancelled"; rebuildEntries(); }
            else perform(()->manager.setBind(feature,event.key()),"darkiridium.bind.saved");
            return true;
        }
        int key = event.key();
        if (list.canScroll() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP)) {
            list.move((key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1) * layout.contentHeight() * .85);
            return true;
        }
        var before = getFocused();
        boolean handled = super.keyPressed(event);
        if (getFocused() != before) list.reveal(getFocused());
        return handled;
    }
    @Override protected boolean scrollLocal(double x, double y, double horizontal, double vertical) {
        if (aiOpen && aiPanel.scroll(x,y,vertical)) return true;
        if(pending!=null) return true;
        if (list.canScroll() && list.contains(x, y) && vertical != 0) {
            list.move(-vertical * layout.rowPitch() * 2);
            return true;
        }
        return super.scrollLocal(x, y, horizontal, vertical);
    }
}
