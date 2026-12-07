package com.example.darkiridium.smoke;

import com.example.darkiridium.client.clickgui.*;
import com.example.darkiridium.client.feature.*;
import com.example.darkiridium.client.hud.*;
import com.example.darkiridium.client.ui.*;
import com.example.darkiridium.client.ai.VisualActions;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import com.mojang.authlib.GameProfile;
import com.google.gson.JsonPrimitive;
import dev.darkvisuals.compat.LegacyRegistry;
import dev.darkvisuals.client.ui.cosmetics.CosmeticsScreen;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.impl.render.TnTEffect;
import dev.darkvisuals.modules.impl.render.WorldParticles;
import dev.darkvisuals.modules.impl.render.KillEffect;
import dev.darkvisuals.modules.impl.utility.Optimization;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.gui.screens.worldselection.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import java.nio.file.*;
import java.util.*;
import org.lwjgl.glfw.GLFW;

/** Exercises the real HUD and migrated renderers in an isolated, flat test world. */
final class HudSmokeTest {
    private static final boolean PERFORMANCE = Boolean.getBoolean("darkiridium.performanceSmoke");
    private static final String WORLD_NAME = PERFORMANCE ? "Iridium Performance Test" : "Iridium HUD Test";
    private int phase=-2,ticks,index;
    private ClientLevel firstOverworld, netherWorld;
    private int baselineRenderDistance;
    private final MenuSmokeTest.WelcomeCheck welcome = new MenuSmokeTest.WelcomeCheck();
    private ChatScreen chat;
    private Button firstRow;
    private int firstRowY;
    private RemotePlayer target;
    private PrimedTnt fuseTest;
    private Module active;
    private com.sun.net.httpserver.HttpServer browserFixture;
    private int killMode;
    private long killCaptureAt, killStarted;
    private int killStage, cosmeticShot;
    private long killDuration;
    private final List<KillEffect.Mode> killModes = List.of(KillEffect.Mode.FPV, KillEffect.Mode.TORNADO,
            KillEffect.Mode.CHAINS, KillEffect.Mode.FROST, KillEffect.Mode.RAGDOLL, KillEffect.Mode.NEW_YEAR);
    private List<Module> visuals;
    private long started=System.nanoTime();
    private final List<String> rendered=new ArrayList<>();
    void initialize() { ClientTickEvents.END_CLIENT_TICK.register(this::tick); }
    private void require(boolean condition,String message) { if(!condition) throw new AssertionError(message); }
    private void tick(Minecraft mc) {
        if(mc.getOverlay()!=null) return;
        try {
            if((System.nanoTime()-started)/1_000_000_000L>900) throw new AssertionError("HUD smoke timed out");
            if(welcome.active(mc)) { welcome.tick(mc); return; }
            if(mc.screen instanceof IridiumIntroScreen intro) { intro.onClose(); return; }
            if(phase==-2) {
                if(!(mc.screen instanceof DarkIridiumMainMenu)) return;
                MenuSmokeTest.capture(mc, "main-menu.png");
                phase=-4;
                return;
            }
            if (phase == -4) {
                if (MenuSmokeTest.awaitingScreenshot()) return;
                press(mc,"darkiridium.font.title");
                phase=-1;
                return;
            }
            if(phase==-1) {
                press(mc,"Poppins");
                var settings=mc.gameDirectory.toPath().resolve("config/darkiridium/ui-font");
                require(Files.readString(settings).strip().equals("sans"),"Selected font is saved");
                press(mc,"Poppins / Lora");
                require(Files.readString(settings).strip().equals("editorial"),"Editorial font can be restored");
                MenuSmokeTest.capture(mc,"interface-font.png");
                phase=-3;
                return;
            }
            if(phase==-3) {
                if(MenuSmokeTest.awaitingScreenshot()) return;
                mc.screen.onClose();
                require(mc.screen instanceof DarkIridiumMainMenu,"Font picker returns to the main menu");
                phase=0;
            }
            if(phase==0) {
                require(!ClickGuiManager.get().loadFailed(),"Configuration loads with every migrated setting");
                require(darkvisuals.getInstance().getModuleManager().getModules().size()==LegacyRegistry.CLASSES.size(),
                        "All legacy modules registered");
                require(ClickGuiManager.get().features().features().size()>=180,"Native and migrated features are registered");
                for(var feature:ClickGuiManager.get().features().features()) feature.settings();
                System.out.println("HUD_SMOKE: registered " + ClickGuiManager.get().features().features().size() + " features");
                var manager=ClickGuiManager.get();
                manager.features().apply(Map.of()); manager.features().applySettings(Map.of());
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                darkvisuals.getInstance().getModuleManager().getModule(WorldParticles.class).setEnabled(true);
                manager.selectTheme(GuiTheme.BUILTINS.getFirst()); manager.selectStyle(GuiStyle.DEFAULT);
                mc.options.renderDistance().set(2); mc.options.simulationDistance().set(5); mc.options.framerateLimit().set(30);
                mc.options.guiScale().set(2); mc.resizeDisplay();
                if(Files.isDirectory(mc.gameDirectory.toPath().resolve("saves").resolve(WORLD_NAME)))
                    mc.createWorldOpenFlows().openWorld(WORLD_NAME,()->{});
                else CreateWorldScreen.openFresh(mc,()->{});
                phase=1; return;
            }
            if(phase==1) {
                if(mc.screen instanceof CreateWorldScreen create) {
                    var state=create.getUiState(); state.setName(WORLD_NAME); state.setAllowCommands(true);
                    state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    state.setGenerateStructures(false); state.setSeed("42");
                    state.getNormalPresetList().stream().filter(p->p.preset().is(WorldPresets.FLAT)).findFirst().ifPresent(state::setWorldType);
                    Button button=create.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("selectWorld.create").getString())).findFirst().orElseThrow();
                    button.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0)); phase=2;
                } else if(mc.level!=null && mc.player!=null) phase=2;
                return;
            }
            if(mc.player==null || mc.level==null) return;
            if(++ticks<15) return; ticks=0;
            switch(phase) {
                case 2 -> {
                    if (PERFORMANCE) {
                        mc.setScreen(null);
                        firstOverworld = mc.level;
                        require(firstOverworld.dimension() == Level.OVERWORLD, "The test starts in the Overworld");
                        var winter = ClickGuiManager.get().features().features().stream()
                                .filter(feature -> feature.id().equals("new-year")).findFirst().orElseThrow();
                        winter.setEnabled(true);
                        var optimization = Optimization.getInstanceSafe();
                        optimization.asusPreset.setValue(false);
                        optimization.adaptiveRenderDistance.setValue(true);
                        optimization.setEnabled(true);
                        baselineRenderDistance = mc.options.renderDistance().get();
                        phase = 70;
                        return;
                    }
                    mc.setScreen(null); setup(mc);
                    darkvisuals.getInstance().getModuleManager().getModule(WorldParticles.class).setEnabled(false);
                    var manager=ClickGuiManager.get(); var zoom=manager.features().features().stream().filter(f->f.id().equals("legacy-zoom")).findFirst().orElseThrow();
                    manager.setBind(zoom,GLFW.GLFW_KEY_K);
                    FeatureBinds.key(GLFW.GLFW_PRESS,new KeyEvent(GLFW.GLFW_KEY_K,0,0));
                    require(zoom.isEnabled() && manager.activeBinds().contains(zoom),"K enables Zoom and appears in Keybinds");
                    var time=darkvisuals.getInstance().getModuleManager().getModule(dev.darkvisuals.modules.impl.render.TimeChanger.class);
                    time.Time.setValue(18f); time.setEnabled(true); mc.level.getLevelData().setDayTime(6000);
                    require(mc.level.getDayTime()==18000,"TimeChanger hook changes client daylight"); time.setEnabled(false);
                    HudRenderer.notify("HUD smoke: функция включена");
                    chat = new ChatScreen("/time set ", false);
                    mc.setScreen(chat);
                    phase = 20;
                }
                case 70 -> {
                    teleport(mc, Level.NETHER, 110);
                    phase = 71;
                }
                case 71 -> {
                    if (mc.level.dimension() != Level.NETHER || mc.screen != null) return;
                    netherWorld = mc.level;
                    require(netherWorld != firstOverworld, "Nether loads a new client level");
                    phase = 72;
                }
                case 72 -> {
                    teleport(mc, Level.OVERWORLD, -58);
                    phase = 73;
                }
                case 73 -> {
                    if (mc.level.dimension() != Level.OVERWORLD || mc.screen != null) return;
                    require(mc.level != netherWorld && mc.level != firstOverworld, "Return rebuilds the client level");
                    require(mc.options.renderDistance().get() == baselineRenderDistance,
                            "The Overworld uses its baseline render distance");
                    Files.writeString(mc.gameDirectory.toPath().resolve("darkiridium-smoke-result.txt"), "PASS");
                    System.out.println("PERFORMANCE_SMOKE_PASSED: Overworld -> Nether -> Overworld");
                    mc.stop();
                }
                case 20 -> {
                    var field = chat.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
                    field.setValue("/time set day");
                    var drag = chat.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b -> b.getMessage().getString().equals("DRAG MODE")).findFirst().orElseThrow();
                    drag.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                    require(mc.screen instanceof HudEditorScreen, "Chat opens the HUD editor");
                    phase = 3;
                }
                case 3 -> {
                    require(HudRenderer.bounds().size()==HudFeature.Element.values().length,"Every HUD element rendered");
                    for(var rect:HudRenderer.bounds().values()) require(rect.x()>=0 && rect.y()>=0 && rect.x()+rect.width()<=mc.getWindow().getGuiScaledWidth()+1 && rect.y()+rect.height()<=mc.getWindow().getGuiScaledHeight()+1,"HUD remains in viewport");
                    MenuSmokeTest.capture(mc,"hud-default.png");
                    var rect = HudRenderer.bounds().get(HudFeature.Element.WATERMARK);
                    var mouse = new MouseButtonInfo(0, 0);
                    require(mc.screen.mouseClicked(new MouseButtonEvent(rect.x() + 2, rect.y() + 2, mouse), false), "Can pick up HUD panel");
                    mc.screen.mouseDragged(new MouseButtonEvent((mc.screen.width - rect.width()) / 2.0 + 3, 82, mouse), 0, 0);
                    mc.screen.mouseReleased(new MouseButtonEvent((mc.screen.width - rect.width()) / 2.0 + 3, 82, mouse));
                    phase = 30;
                }
                case 30 -> {
                    var rect = HudRenderer.bounds().get(HudFeature.Element.WATERMARK);
                    require(Math.abs(rect.x() + rect.width() / 2.0 - mc.screen.width / 2.0) <= 1, "HUD snaps to center");
                    mc.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0));
                    require(mc.screen == chat, "HUD editor returns to chat");
                    var field = chat.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
                    require(field.getValue().equals("/time set day"), "HUD editor preserves the command draft");
                    mc.setScreen(null);
                    mc.pauseGame(false);
                    require(mc.screen instanceof IridiumPauseScreen && mc.screen.isPauseScreen(),
                            "Escape opens the custom pause screen");
                    phase = 31;
                }
                case 31 -> {
                    MenuSmokeTest.capture(mc, "pause-menu.png");
                    phase = 32;
                }
                case 32 -> {
                    var resume = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b -> b.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("menu.returnToGame").getString()))
                            .findFirst().orElseThrow();
                    resume.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                    require(mc.screen == null, "Pause resume returns to game");
                    mc.setScreen(new HudEditorScreen(new ClickGuiScreen()));
                    phase=4;
                }
                case 4 -> {
                    ClickGuiManager.get().selectStyle(GuiStyle.LIQUID_GLASS); phase=40;
                }
                case 40 -> {
                    MenuSmokeTest.capture(mc,"hud-glass.png");
                    phase=41;
                }
                case 41 -> {
                    ClickGuiManager.get().selectStyle(GuiStyle.DEFAULT); mc.setScreen(new ClickGuiScreen()); phase=5;
                }
                case 5 -> {
                    require(mc.screen instanceof ClickGuiScreen,"ClickGUI displays migrated features");
                    MenuSmokeTest.capture(mc,"clickgui-hud-functions.png");
                    firstRow = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().startsWith("BIND")).findFirst().orElseThrow();
                    firstRowY = firstRow.getY();
                    require(mc.screen.mouseScrolled(mc.screen.width * .5, mc.screen.height * .54, 0, -1.25), "Wheel scrolls the list");
                    phase=49;
                }
                case 49 -> {
                    require(firstRow.getY() < firstRowY - 2 && mc.screen.children().contains(firstRow),
                            "Rows move continuously without replacing the page");
                    MenuSmokeTest.capture(mc,"clickgui-scroll.png");
                    phase=50;
                }
                case 50 -> {
                    var gui=(ClickGuiScreen)mc.screen;
                    gui.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                            .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue("hud");
                    int before=ClickGuiManager.get().bind(HudRenderer.FEATURE);
                    gui.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().startsWith("BIND")).findFirst().orElseThrow()
                            .onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    gui.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ESCAPE,0,0));
                    require(mc.screen==gui && ClickGuiManager.get().bind(HudRenderer.FEATURE)==before,"Esc cancels BIND without closing ClickGUI");
                    gui.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().equals("Cosmetics")).findFirst().orElseThrow()
                            .onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    phase=51;
                }
                case 51 -> {
                    var gui=(ClickGuiScreen)mc.screen;
                    gui.children().stream().filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                            .map(net.minecraft.client.gui.components.EditBox.class::cast).findFirst().orElseThrow().setValue("");
                    phase=52;
                }
                case 52 -> {
                    MenuSmokeTest.capture(mc,"cosmetics-glasses.png");
                    phase=53;
                }
                case 53 -> {
                    String title=net.minecraft.network.chat.Component.translatable("darkiridium.cosmetics.collection").getString();
                    mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().equals(title)).findFirst().orElseThrow()
                            .onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    require(mc.screen instanceof CosmeticsScreen,"Dark Visuals collection opens from ClickGUI");
                    phase=54;
                }
                case 54 -> {
                    MenuSmokeTest.capture(mc,"cosmetics-collection.png");
                    require(mc.screen.mouseScrolled(mc.screen.width * .22, mc.screen.height * .5, 0, -3.75),
                            "Wheel scrolls the collection");
                    phase=541;
                }
                case 541 -> {
                    MenuSmokeTest.capture(mc,"cosmetics-scrolled.png");
                    phase=542;
                }
                case 542 -> {
                    mc.screen.onClose();
                    phase=543;
                }
                case 543 -> {
                    press(mc, "darkiridium.wardrobe.title");
                    phase=544;
                }
                case 544 -> {
                    require(Wardrobe.CATALOG.stream().filter(Wardrobe.Item::seasonal).count()==20
                            && Wardrobe.CATALOG.size()==80, "Wardrobe contains sixty regular and twenty seasonal items");
                    require(mc.screen.mouseScrolled(mc.screen.width * .31, mc.screen.height * .54, 0, -4),
                            "Wardrobe supports continuous scrolling");
                    press(mc,"darkiridium.wardrobe.seasonal");
                    press(mc,"darkiridium.wardrobe.equip");
                    require(Wardrobe.head()!=null && Wardrobe.head().id().equals("santa"), "Seasonal accessory can be equipped");
                    MenuSmokeTest.capture(mc,"new-wardrobe.png");
                    phase=5441;
                }
                case 5441 -> {
                    if (MenuSmokeTest.awaitingScreenshot()) return;
                    press(mc,"darkiridium.wardrobe.avatar");
                    MenuSmokeTest.capture(mc,"wardrobe-try-on.png");
                    phase=545;
                }
                case 545 -> {
                    if (MenuSmokeTest.awaitingScreenshot()) return;
                    if (Boolean.getBoolean("darkiridium.cosmeticsSmoke")) {
                        mc.setScreen(null);
                        var cosmetics=darkvisuals.getInstance().getModuleManager().getModule(dev.darkvisuals.modules.impl.render.Cosmetics.class);
                        cosmetics.setEnabled(true);
                        cosmetics.getCrownSetting().setValue(true);
                        cosmetics.getWings2Setting().setValue(true);
                        cosmetics.getPetZombieSetting().setValue(true);
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                        mc.options.hideGui=true;
                        cosmeticShot=0;
                        phase=5451;
                        return;
                    }
                    mc.screen.onClose();
                    phase=546;
                }
                case 5451 -> {
                    if (MenuSmokeTest.awaitingScreenshot()) return;
                    if (cosmeticShot == 3) {
                        mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                        mc.options.hideGui=false;
                        mc.setScreen(new ClickGuiScreen());
                        phase=5452;
                        return;
                    }
                    mc.player.setYRot(cosmeticShot*120);
                    mc.player.setYBodyRot(cosmeticShot*120);
                    mc.player.setYHeadRot(cosmeticShot*120);
                    MenuSmokeTest.capture(mc,"cosmetics-player-"+cosmeticShot+".png");
                    cosmeticShot++;
                }
                case 5452 -> {
                    var tabs=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().equals("Friends")).toList();
                    if (tabs.isEmpty()) return;
                    tabs.getFirst().onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    phase=5453;
                }
                case 5453 -> {
                    var add=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .filter(b->b.getMessage().getString().equals(
                                    net.minecraft.network.chat.Component.translatable("darkiridium.friends.add").getString()))
                            .findFirst();
                    if (add.isEmpty()) return;
                    add.get().onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    phase=5454;
                }
                case 5454 -> {
                    var fields=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
                    if (fields.isEmpty()) return;
                    fields.getFirst().setValue("Iridium_Friend");
                    mc.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    require(dev.darkvisuals.client.managers.FriendsManager.checkFriend("Iridium_Friend"),
                            "Friends tab adds a friend by nickname");
                    phase=5456;
                }
                case 5456 -> {
                    if (!(mc.screen instanceof ClickGuiScreen)) return;
                    MenuSmokeTest.capture(mc,"friends-tab.png");
                    phase=5455;
                }
                case 5455 -> {
                    if (MenuSmokeTest.awaitingScreenshot()) return;
                    require(dev.darkvisuals.client.managers.FriendsManager.getFriends().contains("Iridium_Friend"),
                            "Friend row is listed in the Friends tab");
                    dev.darkvisuals.client.managers.FriendsManager.removeFriend("Iridium_Friend");
                    mc.setScreen(null);
                    phase=552;
                }
                case 546 -> {
                    press(mc,"Iridium AI");
                    require(mc.screen.children().stream().filter(EditBox.class::isInstance).count()==2,
                            "AI drawer has a message field without exposing a model selector");
                    var answer = VisualActions.apply("""
                            {"reply":"Winter enabled","actions":[{"op":"enable","id":"new-year","enabled":true},
                            {"op":"setting","id":"new-year","key":"density","value":54}]}
                            """);
                    require(answer.outcomes().size()==2 && answer.outcomes().stream().allMatch(s->s.startsWith("✓")),
                            "Typed AI actions enable Winter and change its density");
                    MenuSmokeTest.capture(mc,"iridium-ai.png");
                    phase=547;
                }
                case 547 -> {
                    browserFixture = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
                    browserFixture.createContext("/", exchange -> {
                        byte[] bytes = """
                                <!doctype html><title>Iridium Browser Fixture</title>
                                <body style="color:#f3ede6;background:#225450;font:24px Arial;padding:36px">
                                <h1>Iridium Browser</h1><p>Local integration fixture</p><input value="Keyboard ready"></body>
                                """.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type","text/html; charset=utf-8");
                        exchange.sendResponseHeaders(200,bytes.length);
                        try (var body = exchange.getResponseBody()) { body.write(bytes); }
                    });
                    browserFixture.start();
                    mc.setScreen(new IridiumBrowserScreen(mc.screen));
                    phase=548;
                }
                case 548 -> {
                    if (mc.screen.children().size()<8) return;
                    var address=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
                    address.setValue("http://127.0.0.1:"+browserFixture.getAddress().getPort()+"/");
                    mc.screen.setFocused(address); address.setFocused(true);
                    mc.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
                    phase=549;
                }
                case 549 -> {
                    var browser = mc.screen;
                    if (browser.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                            .noneMatch(b->b.getMessage().getString().equals("Iridium Browser Fixture"))) return;
                    MenuSmokeTest.capture(mc,"iridium-browser.png");
                    press(mc,"darkiridium.browser.new");
                    phase=550;
                }
                case 550 -> {
                    if (mc.screen.children().size()<9) return;
                    press(mc,"darkiridium.browser.close_tab");
                    require(mc.screen.children().size()==8,"Closing a tab leaves the other tab available");
                    mc.screen.onClose();
                    require(mc.screen instanceof ClickGuiScreen,"Closing browser restores ClickGUI");
                    browserFixture.stop(0); browserFixture=null;
                    mc.setScreen(null);
                    mc.player.getInventory().setSelectedSlot(0);
                    mc.player.setXRot(20);
                    phase=551;
                }
                case 551 -> {
                    require(HudRenderer.bounds().containsKey(HudFeature.Element.PEARL_CAM),
                            "Pearl Cam appears in game while holding a pearl");
                    MenuSmokeTest.capture(mc,"pearl-snow.png");
                    phase=5511;
                }
                case 5511 -> {
                    mc.options.hideGui=true;
                    mc.player.setXRot(24);
                    MenuSmokeTest.capture(mc,"new-year-snow.png");
                    phase=552;
                }
                case 552 -> {
                    if (MenuSmokeTest.awaitingScreenshot()) return;
                    var legacy=darkvisuals.getInstance().getModuleManager().getModule(KillEffect.class);
                    if (legacy.isToggled()) legacy.setEnabled(false);
                    if (killMode == killModes.size()) {
                        mc.options.hideGui=false;
                        if (Boolean.getBoolean("darkiridium.cosmeticsSmoke")) {
                            Files.writeString(mc.gameDirectory.toPath().resolve("darkiridium-smoke-result.txt"),"PASS");
                            System.out.println("COSMETICS_AND_KILL_EFFECTS_SMOKE_PASSED");
                            mc.stop();
                            return;
                        }
                        VisualActions.apply("{\"actions\":[{\"op\":\"enable\",\"id\":\"new-year\",\"enabled\":false}]}");
                        phase=55;
                        return;
                    }
                    var feature=ClickGuiManager.get().features().features().stream()
                            .filter(f->f.id().equals("legacy-killeffect")).findFirst().orElseThrow();
                    var mode=feature.settings().stream().filter(s->s.choices().contains("FPV")).findFirst().orElseThrow();
                    String selected=killModes.get(killMode++).name();
                    ClickGuiManager.get().setSetting(feature,mode,new JsonPrimitive(selected));
                    require(mode.text().equals(selected),"KillEffect selects "+selected);
                    // Для CHAINS увеличиваем длительность, чтобы эффект не исчез раньше скриншотов
                    if (selected.equals("CHAINS")) {
                        var chainTimeSetting = legacy.getSettings().stream()
                                .filter(s -> s instanceof dev.darkvisuals.modules.settings.impl.NumberSetting)
                                .map(s -> (dev.darkvisuals.modules.settings.impl.NumberSetting) s)
                                .filter(s -> s.getName().contains("длительность") || s.getName().contains("Цепи: длительность"))
                                .findFirst();
                        if (chainTimeSetting.isPresent()) chainTimeSetting.get().setValue(3.5f);
                    }
                    legacy.setEnabled(true);
                    target.setPos(mc.player.getX(),mc.player.getY(),mc.player.getZ()+6);
                    mc.player.setYRot(0);
                    mc.player.setXRot(selected.equals("RAGDOLL")?16:7);
                    target.setHealth(14);
                    target.deathTime=0;
                    darkvisuals.post(new dev.darkvisuals.client.events.impl.EventAttackEntity(mc.player,target));
                    target.setHealth(0);
                    killStage=0;
                    killStarted=System.nanoTime();
                    killDuration=java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(
                            selected.equals("RAGDOLL")?12500:selected.equals("CHAINS")?3500:2900);
                    killCaptureAt=killStarted+killDuration/5;
                    System.out.println("HUD_SMOKE: kill effect " + selected);
                    phase=553;
                }
                case 553 -> {
                    if (MenuSmokeTest.awaitingScreenshot() || System.nanoTime()<killCaptureAt) return;
                    MenuSmokeTest.capture(mc,"kill-effect-"+killMode+"-phase-"+killStage+".png");
                    killStage++;
                    if(killStage>=3) phase=552;
                    else killCaptureAt=killStarted+(long)(killDuration*(killStage==1?.5:.86));
                }
                case 55 -> {
                    mc.setScreen(null);
                    visuals=darkvisuals.getInstance().getModuleManager().getModules().stream()
                            .filter(m->m.getCategory()!=dev.darkvisuals.modules.api.Category.Utility)
                            .filter(m->!Set.of("UI","Cosmetics","Emotes","CustomDeathScreen").contains(m.getClass().getSimpleName())).toList();
                    phase=6;
                }
                case 6 -> {
                    if(fuseTest!=null) { fuseTest.discard(); fuseTest=null; }
                    if(active!=null) { active.setEnabled(false); rendered.add(active.getClass().getSimpleName()); active=null; }
                    if(index<visuals.size()) {
                        active=visuals.get(index++); System.out.println("HUD_SMOKE: render "+active.getClass().getSimpleName());
                        active.setEnabled(true);
                        if(active instanceof TnTEffect) {
                            fuseTest=new PrimedTnt(mc.level,mc.player.getX(),mc.player.getY(),mc.player.getZ()+4,null);
                            fuseTest.setFuse(29);
                            mc.level.addEntity(fuseTest);
                        }
                        darkvisuals.post(new dev.darkvisuals.client.events.impl.EventAttackEntity(mc.player,target));
                        darkvisuals.post(new dev.darkvisuals.client.events.impl.EventExplosion(target.position()));
                        mc.player.jumpFromGround();
                        return;
                    }
                    phase=7;
                }
                case 7 -> {
                    Files.writeString(mc.gameDirectory.toPath().resolve("hud-rendered-modules.txt"),String.join("\n",rendered));
                    Files.writeString(mc.gameDirectory.toPath().resolve("darkiridium-smoke-result.txt"),"PASS");
                    System.out.println("HUD_SMOKE_PASSED: "+rendered.size()+" render modules; all HUD elements and new screens");
                    mc.stop(); phase=8;
                }
                default -> {}
            }
        } catch(Throwable error) {
            if (browserFixture!=null) browserFixture.stop(0);
            error.printStackTrace();
            try { Files.writeString(mc.gameDirectory.toPath().resolve("darkiridium-smoke-result.txt"),"FAIL: phase="+phase+" module="+(active==null?"none":active.getClass().getSimpleName())+" "+error); }
            catch(Exception ignored) {}
            mc.stop(); phase=8;
        }
    }

    private static void teleport(Minecraft mc, ResourceKey<Level> dimension, int y) {
        var server = Objects.requireNonNull(mc.getSingleplayerServer());
        var playerId = mc.player.getUUID();
        server.execute(() -> {
            var destination = Objects.requireNonNull(server.getLevel(dimension));
            var player = Objects.requireNonNull(server.getPlayerList().getPlayer(playerId));
            player.teleportTo(destination, .5, y, .5, Set.of(), 0, 0, true);
        });
    }
    private void press(Minecraft mc,String key) {
        String label=net.minecraft.network.chat.Component.translatable(key).getString();
        mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.getMessage().getString().equals(label)).reduce((first,last)->last).orElseThrow()
                .onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER,0,0));
    }
    private void setup(Minecraft mc) {
        mc.player.setPos(0,2,0); mc.player.setYRot(0); mc.player.setXRot(0);
        mc.player.addEffect(new MobEffectInstance(MobEffects.SPEED,20*185,1));
        mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,20*70,0));
        for(int i=0;i<36;i++) mc.player.getInventory().setItem(i,new ItemStack(i%2==0?Items.ENDER_PEARL:Items.AMETHYST_SHARD,16));
        Item[] armor={Items.DIAMOND_HELMET,Items.DIAMOND_CHESTPLATE,Items.DIAMOND_LEGGINGS,Items.DIAMOND_BOOTS};
        EquipmentSlot[] slots={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
        for(int i=0;i<4;i++) { var item=new ItemStack(armor[i]); item.setDamageValue(item.getMaxDamage()/4); mc.player.setItemSlot(slots[i],item); }
        mc.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));
        mc.player.getCooldowns().addCooldown(new ItemStack(Items.ENDER_PEARL),20*300);
        target=new RemotePlayer(mc.level,new GameProfile(UUID.fromString("6716e926-5f7b-4f6e-aa10-4fc629911064"),"Iridium_Target"));
        target.setId(2000001); target.setPos(0,2,3); target.setHealth(14); target.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
        target.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND_SWORD)); target.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        mc.level.addEntity(target); mc.crosshairPickEntity=target;
        var near=new RemotePlayer(mc.level,new GameProfile(UUID.fromString("2476e926-5f7b-4f6e-aa10-4fc629911064"),"Iridium_Near"));
        near.setId(2000002); near.setPos(10,2,15); mc.level.addEntity(near);
    }
}
