package com.example.darkiridium.smoke;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.account.AccountManager;
import com.example.darkiridium.client.mixin.MinecraftAccessor;
import com.example.darkiridium.client.ui.AccountScreen;
import com.example.darkiridium.client.ui.DarkIridiumMainMenu;
import com.example.darkiridium.client.ui.CrystalPalette;
import com.example.darkiridium.client.ui.CrystalScene;
import com.example.darkiridium.client.ui.CrystalSettingsScreen;
import com.example.darkiridium.client.ui.IridiumIntroScreen;
import com.example.darkiridium.client.ui.IridiumWelcomeScreen;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import com.example.darkiridium.client.ui.IridiumUi;
import com.example.darkiridium.client.ui.IridiumButton;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.authlib.minecraft.UserApiService;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.system.MemoryUtil;

import java.nio.file.Files;
import java.io.IOException;
import java.util.List;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Optional integration test mod. Never packaged in the Dark Iridium jar. */
public final class MenuSmokeTest implements ClientModInitializer {
    private static final KeyEvent ENTER = new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0);
    private static String pendingCapture;
    private int tick;
    private int stage;
    private boolean sawIntro;
    private boolean capturedIntro;
    private boolean sawWelcome;
    private final WelcomeCheck welcome = new WelcomeCheck();
    private User launcher;
    private UserApiService launcherService;
    private Object launcherKeys;
    private Object launcherTelemetry;
    private Object launcherReporting;
    private CrystalPalette originalPalette;
    private List<?> paletteAccounts;

    @Override
    public void onInitializeClient() {
        if(Boolean.getBoolean("darkiridium.hudSmoke")) { new HudSmokeTest().initialize(); return; }
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            // This is an automated test window; manual input must not race the scenario.
            long window = client.getWindow().handle();
            GLFW.glfwSetKeyCallback(window, null);
            GLFW.glfwSetCharCallback(window, null);
            GLFW.glfwSetMouseButtonCallback(window, null);
            GLFW.glfwSetCursorPosCallback(window, null);
            GLFW.glfwSetScrollCallback(window, null);
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::test);
    }

    private void test(Minecraft client) {
        if (client.getOverlay() != null) return;
        if (welcome.active(client)) {
            sawWelcome = true;
            welcome.tick(client);
            return;
        }
        if (client.screen instanceof IridiumIntroScreen intro) {
            sawIntro = true;
            if (!capturedIntro && intro.elapsedSeconds() >= 2.8f) {
                capture(client, "startup-intro.png");
                capturedIntro = true;
            }
            return;
        }
        if (stage == 24 && !(client.screen instanceof SelectWorldScreen)
                && !(client.screen instanceof CreateWorldScreen)) return;
        if (client.screen != null && client.screen.getClass().getSimpleName().contains("Accessibility")) {
            client.setScreen(new TitleScreen());
            return;
        }
        if (++tick < 30) return;
        tick = 0;
        try {
            MinecraftAccessor accessor = (MinecraftAccessor) client;
            switch (stage++) {
                case 0 -> {
                    require(sawWelcome ? IridiumWelcomeScreen.completed() : sawIntro && capturedIntro, "Startup screen appeared before the menu");
                    for (var account : List.copyOf(AccountManager.get().accounts())) {
                        if (account.name().equals("Iridium_Test") || account.name().matches("Profile_[1-5]"))
                            require(AccountManager.get().remove(account), "Clean up an interrupted smoke check");
                    }
                    require(AccountManager.get().restoreLauncher(), "Start from the launcher session");
                    require(client.screen instanceof DarkIridiumMainMenu, "Vanilla title screen was replaced");
                    checkResources(client);
                    checkLayout(client);
                    checkMainMenu(client);
                    launcher = client.getUser();
                    launcherService = accessor.darkiridium$getUserApiService();
                    launcherKeys = client.getProfileKeyPairManager();
                    launcherTelemetry = client.getTelemetryManager();
                    launcherReporting = client.getReportingContext();
                    capture(client, "main-menu.png");
                }
                case 1 -> press(client, IridiumUi.tr("darkiridium.accounts.switch").getString());
                case 2 -> {
                    require(client.screen instanceof AccountScreen, "Switch account opens account screen");
                    EditBox field = client.screen.children().stream().filter(EditBox.class::isInstance)
                            .map(EditBox.class::cast).findFirst().orElseThrow();
                    field.setValue("Iridium_Test");
                    client.screen.setFocused(field);
                    require(client.screen.keyPressed(ENTER), "Enter submits nickname");
                    require(AccountManager.get().accounts().size() == 1, "Offline profile saved");
                }
                case 3 -> press(client, "Iridium_Test");
                case 4 -> {
                    require(client.getUser().getName().equals("Iridium_Test"), "Minecraft user changed");
                    require(client.getGameProfile().id().equals(AccountManager.get().accounts().getFirst().uuid()), "Game profile UUID changed");
                    require(accessor.darkiridium$getUserApiService() == UserApiService.OFFLINE, "Offline API replaces launcher API");
                    require(client.getProfileKeyPairManager() == ProfileKeyPairManager.EMPTY_KEY_MANAGER, "Launcher signing keys are not reused");
                    require(client.getReportingContext() != launcherReporting, "Reporting context refreshed");
                    capture(client, "accounts.png");
                }
                case 5 -> client.screen.onClose();
                case 6 -> {
                    require(client.screen instanceof DarkIridiumMainMenu, "Back returns to custom menu");
                    capture(client, "offline-menu.png");
                }
                case 7 -> press(client, IridiumUi.tr("darkiridium.accounts.switch").getString());
                case 8 -> press(client, launcher.getName());
                case 9 -> {
                    require(client.getUser() == launcher, "Original launcher user restored");
                    require(accessor.darkiridium$getUserApiService() == launcherService, "Original API restored");
                    require(client.getProfileKeyPairManager() == launcherKeys, "Original signing keys restored");
                    require(client.getTelemetryManager() == launcherTelemetry, "Original telemetry restored");
                    require(client.getReportingContext() == launcherReporting, "Original reporting context restored");
                    press(client, "Iridium_Test");
                }
                case 10 -> pressIcon(client, "delete");
                case 11 -> {
                    require(AccountManager.get().accounts().isEmpty(), "Profile deleted");
                    require(client.getUser() == launcher, "Deleting active profile restores launcher");
                    client.screen.onClose();
                }
                case 12 -> {
                    client.setScreen(null);
                    require(client.screen instanceof DarkIridiumMainMenu, "Fallback title screen was replaced");
                }
                case 13 -> press(client, IridiumUi.tr("menu.options").getString());
                case 14 -> {
                    require(client.screen instanceof CrystalSettingsScreen, "Settings opens crystal preferences");
                    checkLayout(client);
                    originalPalette = CrystalPalette.selected();
                    paletteAccounts = List.copyOf(AccountManager.get().accounts());
                    pressIcon(client, "settings");
                    checkPaletteCycle(originalPalette);
                    require(AccountManager.get().accounts().equals(paletteAccounts) && client.getUser() == launcher,
                            "Palette preferences do not modify accounts or the session");
                    capture(client, "crystal-settings.png");
                }
                case 15 -> press(client, IridiumUi.tr("darkiridium.crystal.minecraft").getString());
                case 16 -> {
                    require(client.screen instanceof OptionsScreen, "Minecraft options remain accessible");
                    checkLayout(client);
                    press(client, IridiumUi.tr("darkiridium.crystal.palette.open").getString());
                }
                case 17 -> {
                    require(client.screen instanceof CrystalSettingsScreen, "Vanilla options open palette preferences");
                    require(client.screen.children().stream().filter(Button.class::isInstance).count() == 2,
                            "Preferences from options show palette and Back without recursive navigation");
                    checkLayout(client);
                    var previous = CrystalPalette.selected();
                    pressIcon(client, "settings");
                    checkPaletteCycle(previous);
                    capture(client, "crystal-settings-from-options.png");
                }
                case 18 -> client.screen.onClose();
                case 19 -> {
                    require(client.screen instanceof OptionsScreen, "Back returns to vanilla options");
                    client.screen.onClose();
                }
                case 20 -> {
                    require(client.screen instanceof CrystalSettingsScreen, "Options return to menu preferences");
                    require(CrystalPalette.select(originalPalette), "Restore the palette after integration checks");
                    require(CrystalPalette.reload() && CrystalPalette.selected() == originalPalette,
                            "Original palette is persisted");
                    client.screen.onClose();
                }
                case 21 -> {
                    client.options.skipMultiplayerWarning = true;
                    press(client, IridiumUi.tr("menu.multiplayer").getString());
                }
                case 22 -> {
                    require(client.screen instanceof JoinMultiplayerScreen, "Multiplayer button opens servers");
                    client.screen.onClose();
                }
                case 23 -> clickSingleplayer(client);
                case 24 -> {
                    require(client.screen instanceof SelectWorldScreen || client.screen instanceof CreateWorldScreen,
                            "Singleplayer button opens world selection or creation");
                    client.setScreen(new DarkIridiumMainMenu());
                    client.getWindow().setWindowed(1280, 720);
                    client.options.guiScale().set(3);
                    client.resizeDisplay();
                }
                case 25 -> {
                    require(client.screen.height < 290, "Compact menu layout is tested");
                    checkLayout(client);
                    checkMainMenu(client);
                    client.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_TAB, 0, 0));
                    require(client.screen.getFocused() instanceof Button, "Keyboard focuses a button");
                    capture(client, "main-menu-compact.png");
                }
                case 26 -> press(client, IridiumUi.tr("darkiridium.accounts.switch").getString());
                case 27 -> {
                    checkLayout(client);
                    capture(client, "accounts-compact.png");
                }
                case 28 -> {
                    for (int i = 1; i <= 5; i++) require(AccountManager.get().add("Profile_" + i), "Additional profile saved");
                    client.setScreen(new AccountScreen(new DarkIridiumMainMenu()));
                    pressIcon(client, "right");
                }
                case 29 -> {
                    checkLayout(client);
                    capture(client, "accounts-paged.png");
                }
                case 30 -> {
                    for (var account : List.copyOf(AccountManager.get().accounts()))
                        require(AccountManager.get().remove(account), "Temporary profile removed");
                    require(client.getUser() == launcher, "Launcher restored after pagination checks");
                    client.options.guiScale().set(2);
                    client.resizeDisplay();
                    client.setScreen(new DarkIridiumMainMenu());
                }
                case 31 -> {
                    finish(client, "PASS");
                    System.out.println("DARK_IRIDIUM_SMOKE_TEST_PASSED");
                    press(client, IridiumUi.tr("menu.quit").getString());
                }
                default -> throw new AssertionError("Unexpected smoke test stage");
            }
        } catch (Throwable error) {
            if (originalPalette != null) CrystalPalette.select(originalPalette);
            System.err.println("DARK_IRIDIUM_SMOKE_TEST_FAILED at stage " + (stage - 1));
            error.printStackTrace();
            finish(client, "FAIL: stage " + (stage - 1) + ": " + error);
            client.stop();
        }
    }

    private static void press(Minecraft client, String label) {
        Button button = client.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(widget -> widget.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing button: " + label + "; available: "
                        + client.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .map(widget -> widget.getMessage().getString()).toList()));
        require(button.active && button.visible, "Button is available: " + label);
        button.onPress(ENTER);
    }

    private static void pressIcon(Minecraft client, String icon) {
        IridiumButton button = client.screen.children().stream().filter(IridiumButton.class::isInstance)
                .map(IridiumButton.class::cast).filter(widget -> widget.icon().equals(icon)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing action icon: " + icon));
        require(button.active && button.visible, "Icon action is available: " + icon);
        button.onPress(ENTER);
    }


    static final class WelcomeCheck {
        private int step;
        private boolean captured;
        private boolean capturedAnimation;
        boolean active(Minecraft client) {
            return client.screen instanceof IridiumWelcomeScreen || step == 1 && client.screen instanceof LanguageSelectScreen
                    || step == 3 && client.screen != null && client.screen.getClass().getSimpleName().equals("UiFontScreen");
        }
        void tick(Minecraft client) {
            if (awaitingScreenshot()) return;
            if (client.screen instanceof IridiumWelcomeScreen welcome && !capturedAnimation && welcome.elapsedSeconds() >= .53f) {
                capture(client, "welcome-reveal.png");
                capturedAnimation = true;
                return;
            }
            if (client.screen instanceof LanguageSelectScreen languages) {
                languages.onClose();
                step = 2;
                return;
            }
            if (step == 3) {
                var editorial = button(client, "Poppins / Lora"::equals);
                if (editorial == null) throw new AssertionError("Font choices were not available from first-run setup");
                editorial.onPress(ENTER);
                client.screen.onClose();
                step = 4;
                return;
            }
            var skip = button(client, c -> c.equals(IridiumUi.tr("darkiridium.welcome.skip").getString()));
            if (skip == null || !skip.active || !skip.visible) return;
            if (step == 0) {
                if (!captured) {
                    capture(client, "welcome-setup.png");
                    captured = true;
                    return;
                }
                var key = button(client, c -> c.equals(IridiumUi.tr("darkiridium.welcome.bind", ClickGuiKeybind.keyName()).getString()));
                if (key == null) throw new AssertionError("Welcome bind control missing");
                key.onPress(ENTER);
                var k = new KeyEvent(GLFW.GLFW_KEY_J, 0, 0);
                client.screen.keyPressed(k);
                if (!ClickGuiKeybind.matches(k)) throw new AssertionError("Menu key was not applied");
                key.onPress(ENTER);
                client.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_RIGHT_SHIFT, 0, 0));
                var languages = button(client, c -> c.startsWith(IridiumUi.tr("darkiridium.welcome.language", "").getString().strip()));
                if (languages == null) throw new AssertionError("Welcome language control missing");
                languages.onPress(ENTER);
                if (!(client.screen instanceof LanguageSelectScreen)) throw new AssertionError("Language list did not open");
                step = 1;
            } else if (step == 2) {
                var fonts = button(client, c -> c.equals(IridiumUi.tr("darkiridium.font.title").getString()));
                if (fonts == null) throw new AssertionError("Welcome font control missing");
                fonts.onPress(ENTER);
                step = 3;
            } else if (step == 4) {
                skip.onPress(ENTER);
                if (!(client.screen instanceof DarkIridiumMainMenu) || !IridiumWelcomeScreen.completed()) {
                    throw new AssertionError("Welcome completion did not persist");
                }
                step = 5;
            }
        }
        private Button button(Minecraft client, java.util.function.Predicate<String> label) {
            return client.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> label.test(button.getMessage().getString())).findFirst().orElse(null);
        }
    }

    public static void capture(Minecraft client, String name) {
        pendingCapture = name;
    }

    static boolean awaitingScreenshot() { return pendingCapture != null; }

    public static void capturePending() {
        if (pendingCapture == null) return;
        Minecraft client = Minecraft.getInstance();
        String name = pendingCapture;
        pendingCapture = null;
        // Read the game's color texture directly; no other desktop windows enter the image.
        // This avoids asynchronous pixel buffer readbacks on older OpenGL drivers.
        var target = client.getMainRenderTarget();
        GlTexture texture = (GlTexture) target.getColorTexture();
        int width = target.width;
        int height = target.height;
        var pixels = MemoryUtil.memAlloc(width * height * 4);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int previousBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.glId());
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            int[] colors = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int offset = (y * width + x) * 4;
                    colors[(height - y - 1) * width + x] = 0xFF000000
                            | (pixels.get(offset) & 255) << 16
                            | (pixels.get(offset + 1) & 255) << 8
                            | (pixels.get(offset + 2) & 255);
                }
            }
            var screenshot = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            screenshot.setRGB(0, 0, width, height, colors, 0, width);
            if (name.equals("main-menu.png") || name.equals("main-menu-compact.png"))
                checkCrystalPixels(colors, width, height);
            var output = client.gameDirectory.toPath().resolve("screenshots").resolve(name);
            Files.createDirectories(output.getParent());
            ImageIO.write(screenshot, "png", output.toFile());
        } catch (IOException error) {
            throw new IllegalStateException("Could not save the rendered test screen", error);
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previousBuffer);
            MemoryUtil.memFree(pixels);
        }
    }

    private static void checkCrystalPixels(int[] colors, int width, int height) {
        int illuminated = 0;
        for (int y = height / 10; y < height * 4 / 5; y++) {
            for (int x = width * 3 / 5; x < width * 19 / 20; x++) {
                int color = colors[y * width + x];
                if (((color >> 16) & 255) + ((color >> 8) & 255) + (color & 255) > 215) illuminated++;
            }
        }
        require(illuminated > width * height / 80, "The scene contains filled crystal faces");
    }

    private static void checkResources(Minecraft client) throws IOException {
        for (String path : new String[]{"textures/gui/logo.png", "textures/gui/logo_outline.png", "textures/gui/sprites/surface.png",
                "textures/gui/sprites/outline.png", "font/ui.json", "font/noto_sans.ttf", "lang/ru_ru.json", "lang/en_us.json",
                "textures/entity/cosmetics/material.png","textures/gui/clickgui/glasses.png",
                "font/lora_regular.json","font/poppins_regular.json","font/poppins_semibold.json",
                "shaders/core/glass.vsh","shaders/core/glass.fsh","shaders/core/glass_blur.vsh","shaders/core/glass_blur.fsh"}) {
            require(client.getResourceManager().getResource(Darkiridium.id(path)).isPresent(), "Menu resource loaded: " + path);
        }
        for (String icon : new String[]{"world", "servers", "account", "settings", "type", "quit", "add", "back", "delete", "check", "left", "right"}) {
            require(client.getResourceManager().getResource(Darkiridium.id("textures/gui/icons/" + icon + ".png")).isPresent(),
                    "Button icon loaded: " + icon);
        }
        require(!IridiumUi.tr("darkiridium.accounts.switch").getString().equals("darkiridium.accounts.switch"),
                "Menu translations are available");
        JsonObject russian = readLocale(client, "ru_ru"), english = readLocale(client, "en_us");
        require(russian.keySet().equals(english.keySet()), "Russian and English contain the same resource keys");
        for (String key : russian.keySet()) {
            require(!russian.get(key).getAsString().isBlank() && !english.get(key).getAsString().isBlank(),
                    "Both translations have content: " + key);
        }
        for (String suffix : new String[]{"settings", "description", "palette.open", "palette.tooltip",
                "palette.current", "minecraft", "save_error", "load_error"}) {
            require(russian.has("darkiridium.crystal." + suffix), "Crystal setting is localized: " + suffix);
        }
        for (CrystalPalette palette : CrystalPalette.values()) {
            require(russian.has("darkiridium.crystal.palette." + palette.id()), "Palette is localized: " + palette.id());
        }
        for (String mode : new String[]{"launcher", "offline"}) {
            require(russian.has("darkiridium.menu.profile." + mode), "Profile status is localized: " + mode);
        }
    }

    private static JsonObject readLocale(Minecraft client, String locale) throws IOException {
        var resource = client.getResourceManager().getResource(Darkiridium.id("lang/" + locale + ".json")).orElseThrow();
        try (var reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void checkPaletteCycle(CrystalPalette previous) {
        CrystalPalette expected = CrystalPalette.values()[(previous.ordinal() + 1) % CrystalPalette.values().length];
        require(CrystalPalette.selected() == expected, "Button cycles to the next palette");
        require(CrystalPalette.reload() && CrystalPalette.selected() == expected, "Palette survives configuration reload");
    }

    private static void clickSingleplayer(Minecraft client) {
        var menu = client.screen;
        var action = menu.children().stream().filter(IridiumButton.class::isInstance)
                .map(IridiumButton.class::cast).filter(button -> button.icon().equals("world"))
                .findFirst().orElseThrow();
        var mouse = new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0);
        var inside = new MouseButtonEvent(action.getX() + action.getWidth() / 2.0,
                action.getY() + action.getHeight() / 2.0, mouse);
        require(menu.mouseClicked(inside, false) && client.screen == menu, "Pointer down holds the menu action");
        require(menu.mouseReleased(new MouseButtonEvent(0, 0, mouse)) && client.screen == menu,
                "Release outside cancels the menu action");
        require(menu.mouseClicked(inside, false) && menu.mouseReleased(inside), "Release inside activates the menu action");
    }

    private static void checkMainMenu(Minecraft client) {
        require(client.screen instanceof DarkIridiumMainMenu, "Main menu is active");
        var buttons = client.screen.children().stream().filter(IridiumButton.class::isInstance)
                .map(IridiumButton.class::cast).toList();
        require(buttons.stream().map(IridiumButton::icon).toList().equals(List.of("world", "servers", "account", "glasses", "settings", "type", "quit")),
                "Main menu actions include wardrobe and font selector");
        int right = 0;
        for (var button : buttons) {
            require(button.getX() + button.getWidth() <= client.screen.width / 2,
                    "Actions leave the right half for the crystal");
            right = Math.max(right, button.getX() + button.getWidth());
        }
        var scene = CrystalScene.bounds(client.screen.width, client.screen.height, right + 24);
        require(scene.x() >= right + 24 && scene.x() + scene.width() == client.screen.width,
                "Scene starts after actions and ends at the screen edge");
        require(scene.height() == client.screen.height && scene.size() > 0,
                "Scene has valid dimensions at the current GUI scale");
    }

    private static void checkLayout(Minecraft client) {
        for (var child : client.screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                require(widget.getX() >= 0 && widget.getY() >= 0
                                && widget.getX() + widget.getWidth() <= client.screen.width
                                && widget.getY() + widget.getHeight() <= client.screen.height,
                        "Widget fits the screen: " + widget.getMessage().getString());
            }
        }
    }

    private static void finish(Minecraft client, String result) {
        try {
            Files.writeString(client.gameDirectory.toPath().resolve("darkiridium-smoke-result.txt"), result);
        } catch (IOException error) {
            throw new IllegalStateException("Could not save integration check result", error);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
