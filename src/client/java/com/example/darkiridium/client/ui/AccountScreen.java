package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.account.AccountManager;
import com.example.darkiridium.client.account.OfflineAccount;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

public final class AccountScreen extends Screen {
    private final Screen parent;
    private final AccountManager accounts = AccountManager.get();
    private EditBox nickname;
    private IridiumButton add;
    private int page;
    private int rows;
    private int left;
    private int top;
    private int panelWidth;
    private int formY;
    private int listY;
    private int rowHeight;
    private int rowPitch;
    private int fieldHeight;
    private int fieldWidth;

    public AccountScreen(Screen parent) {
        super(IridiumUi.tr("darkiridium.accounts.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        accounts.initialize();
        String input = nickname == null ? "" : nickname.getValue();
        panelWidth = Math.min(360, width - 32);
        boolean compact = height < 300;
        int headerHeight = compact ? 60 : 76;
        rowHeight = compact ? 28 : 32;
        rowPitch = rowHeight + 8;
        fieldHeight = compact ? 28 : 32;
        int backHeight = compact ? 24 : 28;
        int bottomHeight = fieldHeight + 28 + backHeight;
        rows = Math.max(1, Math.min(4, (height - headerHeight - bottomHeight - 20 - 24 - 20) / rowPitch));
        int total = accounts.accounts().size() + 1;
        int pages = (total + rows - 1) / rows;
        int visibleRows = Math.min(rows, total);
        int panelHeight = headerHeight + visibleRows * rowPitch + (pages > 1 ? 24 : 0) + 20 + bottomHeight;
        top = Math.max(8, ((height - panelHeight) / 8) * 4);
        left = (width - panelWidth) / 2;
        listY = top + headerHeight;
        page = Math.max(0, Math.min(page, (total - 1) / rows));
        for (int row = 0; row < rows; row++) {
            int index = page * rows + row;
            int y = listY + row * rowPitch;
            if (index >= total) break;
            if (index == 0) {
                IridiumButton launcher = addRenderableWidget(new IridiumButton(left, y, panelWidth, rowHeight,
                        IridiumUi.text(accounts.launcherName()), accounts.isOffline() ? "account" : "check",
                        accounts.isOffline() ? IridiumButton.Tone.SURFACE : IridiumButton.Tone.PRIMARY,
                        () -> { accounts.restoreLauncher(); rebuildWidgets(); }));
                launcher.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.accounts.launcher")));
            } else {
                OfflineAccount account = accounts.accounts().get(index - 1);
                boolean selected = account.name().equals(accounts.selected());
                IridiumButton profile = addRenderableWidget(new IridiumButton(left, y, panelWidth - rowHeight - 8, rowHeight,
                        IridiumUi.text(account.name()), selected ? "check" : "account",
                        selected ? IridiumButton.Tone.PRIMARY : IridiumButton.Tone.SURFACE,
                        () -> { accounts.select(account); rebuildWidgets(); }));
                profile.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.accounts.offline")));
                IridiumButton remove = addRenderableWidget(new IridiumButton(left + panelWidth - rowHeight, y, rowHeight, rowHeight,
                        IridiumUi.text(""), "delete", IridiumButton.Tone.DANGER,
                        () -> { accounts.remove(account); rebuildWidgets(); }));
                remove.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.accounts.remove", account.name())));
                remove.iconOnly(IridiumUi.tr("darkiridium.accounts.remove", account.name()));
            }
        }
        int pagerY = listY + visibleRows * rowPitch;
        IridiumButton previous = addRenderableWidget(new IridiumButton(left, pagerY, 28, 24,
                IridiumUi.text(""), "left", IridiumButton.Tone.QUIET,
                () -> { page--; rebuildWidgets(); }));
        previous.active = page > 0;
        previous.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.accounts.previous")));
        previous.iconOnly(IridiumUi.tr("darkiridium.accounts.previous"));
        IridiumButton next = addRenderableWidget(new IridiumButton(left + panelWidth - 28, pagerY, 28, 24,
                IridiumUi.text(""), "right", IridiumButton.Tone.QUIET,
                () -> { page++; rebuildWidgets(); }));
        next.active = page + 1 < pages;
        next.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.accounts.next")));
        next.iconOnly(IridiumUi.tr("darkiridium.accounts.next"));
        previous.visible = next.visible = pages > 1;
        formY = pagerY + (pages > 1 ? 24 : 0) + 20;
        int addWidth = Math.clamp(font.width(IridiumUi.tr("darkiridium.accounts.add")) + 44, 88, 112);
        fieldWidth = panelWidth - addWidth - 8;
        var inputInk = IridiumUi.bounds(IridiumUi.text("Ag"));
        nickname = addRenderableWidget(new EditBox(IridiumUi.inputFont(), left + 12 - Math.round(inputInk.left()),
                Math.round(formY + (fieldHeight - inputInk.height()) / 2 - inputInk.top()), fieldWidth - 24, 14,
                IridiumUi.tr("darkiridium.accounts.nickname")));
        nickname.setMaxLength(16);
        nickname.setBordered(false);
        nickname.setTextColor(IridiumUi.TEXT);
        nickname.setTextColorUneditable(IridiumUi.MUTED);
        nickname.setTextShadow(false);
        nickname.setHint(IridiumUi.tr("darkiridium.accounts.nickname"));
        nickname.setValue(input);
        add = addRenderableWidget(new IridiumButton(left + panelWidth - addWidth, formY, addWidth, fieldHeight,
                IridiumUi.tr("darkiridium.accounts.add"), "add", IridiumButton.Tone.PRIMARY, this::addAccount));
        nickname.setResponder(value -> add.active = OfflineAccount.isValidName(value));
        add.active = OfflineAccount.isValidName(input);
        addRenderableWidget(new IridiumButton(left, formY + fieldHeight + 28, panelWidth, backHeight,
                IridiumUi.tr("gui.back"), "back", IridiumButton.Tone.QUIET, this::onClose));
    }

    @Override
    protected void setInitialFocus() { setInitialFocus(nickname); }

    private void addAccount() {
        if (accounts.add(nickname.getValue())) {
            nickname.setValue("");
            page = accounts.accounts().size() / rows;
        }
        rebuildWidgets();
        setFocused(nickname);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (nickname.isFocused() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            if (add.active) addAccount();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.x() >= left && event.x() < left + fieldWidth
                && event.y() >= formY && event.y() < formY + fieldHeight) {
            setFocused(nickname);
            nickname.onClick(event, doubleClick);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        IridiumUi.background(graphics, width, height);
        IridiumUi.logo(graphics, left, top, 22);
        IridiumUi.label(graphics, IridiumUi.text("Dark Iridium"), left + 32, top + 4, 0.9f, IridiumUi.MUTED);
        IridiumUi.label(graphics, title, left, top + 32, height < 300 ? 1.3f : 1.7f, IridiumUi.TEXT);
        IridiumUi.label(graphics, IridiumUi.tr("darkiridium.accounts.current", minecraft.getUser().getName()),
                left, top + (height < 300 ? 48 : 60), 0.85f, IridiumUi.MUTED);
        int pages = (accounts.accounts().size() + rows) / rows;
        if (pages > 1) IridiumUi.centered(graphics, IridiumUi.text((page + 1) + " / " + pages),
                width / 2f, listY + Math.min(rows, accounts.accounts().size() + 1) * rowPitch + 6, 0.8f, IridiumUi.MUTED);
        IridiumUi.label(graphics, IridiumUi.tr("darkiridium.accounts.new"), left, formY - 16, 0.8f, IridiumUi.MUTED);
        IridiumUi.surface(graphics, left, formY, fieldWidth, fieldHeight, IridiumUi.SURFACE);
        IridiumUi.outline(graphics, left, formY, fieldWidth, fieldHeight,
                nickname.isFocused() ? IridiumUi.ACCENT : IridiumUi.OUTLINE);
        super.render(graphics, mouseX, mouseY, delta);
        String error = accounts.error();
        var help = IridiumUi.tr(error == null ? "darkiridium.accounts.help" : error);
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, formY + fieldHeight + 8);
        graphics.pose().scale(0.75f, 0.75f);
        graphics.drawWordWrap(font, help, 0, 0, Math.round(panelWidth / 0.75f),
                error == null ? IridiumUi.MUTED : IridiumUi.ERROR, false);
        graphics.pose().popMatrix();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // This screen draws the same opaque graphite background as the main menu.
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
