package dev.darkvisuals.client.ui.cosmetics;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.ui.SmoothScroll;
import com.example.darkiridium.client.ui.IridiumUi;
import com.example.darkiridium.client.ui.GuiMesh;
import com.example.darkiridium.client.render.SceneMesh;
import static com.example.darkiridium.client.render.SceneMesh.*;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.ui.halloween.HalloweenCoins;
import dev.darkvisuals.client.ui.halloween.HalloweenShop;
import dev.darkvisuals.client.util.animations.SmoothAnimation;
import dev.darkvisuals.client.util.renderer.GuiSceneRenderer;
import dev.darkvisuals.emotes.EmoteRenderState;
import dev.darkvisuals.modules.impl.render.Cosmetics;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.prefs.Preferences;

/** Dressing room. Preview entities and camera state are isolated from the actual player/world. */
public final class CosmeticsScreen extends dev.darkvisuals.compat.LegacyScreen {
    private static final float ROW_H = 36, ROW_GAP = 4;

    private final Cosmetics module;
    private final Screen parent;
    private final SmoothAnimation open = new SmoothAnimation(0, 14);
    private final List<Item> items = new ArrayList<>();
    private final Preferences prefs = Preferences.userRoot().node("darkvisuals/cosmetics");
    private RemotePlayer previewPlayer;
    private String selectedId;
    private boolean closing, dragging, autoRotate;
    private float yaw = 205, pitch = 8, zoom = 1;
    private final SmoothScroll listScroll = new SmoothScroll();
    private float scroll;
    private long lastFrameNs;
    private float pX, pY, pW, pH;
    private float listX, listY, listW, listBottom;
    private float rightX, rightW, previewX, previewY, previewW, previewH;
    private float applyX, applyY, applyW, applyH;
    private float removeX, removeY, removeW, removeH;
    private String status;
    private long statusUntil;

    public CosmeticsScreen(Cosmetics module) { this(module, null); }

    public CosmeticsScreen(Cosmetics module, Screen parent) {
        super(Component.literal("Dark Visuals — Косметика"));
        this.module = module;
        this.parent = parent;
        buildItems();
    }

    private void buildItems() {
        items.add(new Item("nimbus", "Нимб", "Орбиты света над головой", module.getNimbusSetting()));
        items.add(new Item("black", "Крылья ночи", "Тёмные крылья с серебряными когтями", module.getBlackWingsSetting()));
        items.add(new Item("w1", "Крылья бабочки", "Лёгкие анимированные крылья в цвет темы", module.getWingsSetting()));
        items.add(new Item("w2", "Энергетические крылья", "Светящиеся рёбра и плавное раскрытие", module.getWings2Setting()));
        items.add(new Item("cap", "Кепка с пропеллером", "Цветная кепка с вращающимся винтом", module.getCapSetting()));
        items.add(new Item("china", "Коническая шляпа", "Широкие поля в цвет темы", module.getChinaHatSetting()));
        items.add(new Item("kagune", "Кагуне", "Живые щупальца за спиной", module.getKaguneSetting()));
        items.add(new Item("morty", "Повязка Морти", "Повязка Злого Морти", module.getMortyPatchSetting()));
        items.add(new Item("nike", "Кепка Nike", "Чёрная бейсболка с белым свушем", module.getNikeCapSetting()));
        items.add(new Item("robot_tentacles", "Робо-щупальца", "Сервоприводы и механические клешни", module.getRobotTentaclesSetting()));
        items.add(new Item("horns", "Рожки дьявола", "Демонические рога с огненными кончиками", module.getHornsSetting()));
        items.add(new Item("katana", "Катана самурая", "Ножны с катаной за спиной", module.getKatanaSetting()));
        items.add(new Item("cat_ears", "Кошачьи ушки", "Неко-ушки с мягкой розовой серединкой", module.getCatEarsSetting()));
        items.add(new Item("bandana", "Бандана ниндзя", "Тёмная маска на нижнюю часть лица", module.getBandanaSetting()));
        items.add(new Item("crown", "Корона монарха", "Золото и драгоценные камни", module.getCrownSetting()));
        items.add(new Item("hw_spider", "Паук «Багровая ночь»", "Объёмный паук с янтарными украшениями", module.getHalloweenSpiderSetting()));
        items.add(new Item("hw_pumpkin", "Рюкзак «Сладкая тыква»", "Резная тыква, конфеты и маленькие крылья", module.getHalloweenPumpkinSetting()));
        items.add(new Item("pet_death", "Питомец «Жнец»", "Мантия, коса и светящийся фонарь", module.getPetDeathSetting()));
        items.add(new Item("pet_zombie", "Питомец «Зомби»", "Мини-зомби с настоящей вращающейся скакалкой", module.getPetZombieSetting()));
        items.add(new Item("hw_bone_wings", "Крылья «Кость»", "Объёмные кости и янтарные кончики", module.getBoneWingsSetting()));
        loadFavorites();
        sortItems();
        selectedId = items.getFirst().id;
        for (Item item : items) if (item.setting.getValue()) { selectedId = item.id; break; }
        resetCamera();
    }

    @Override
    protected void init() {
        super.init();
        closing = false;
        open.setTarget(1);
        lastFrameNs = 0;
        updatePreviewPlayer();
    }

    private void updatePreviewPlayer() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            previewPlayer = null;
            return;
        }
        if (previewPlayer != null && previewPlayer.level() == minecraft.level
                && previewPlayer.getUUID().equals(minecraft.player.getUUID())) return;
        previewPlayer = new RemotePlayer(minecraft.level, minecraft.player.getGameProfile()) {
            @Override
            public PlayerSkin getSkin() {
                return CosmeticsScreen.this.minecraft.player != null
                        ? CosmeticsScreen.this.minecraft.player.getSkin() : super.getSkin();
            }
        };
        previewPlayer.setPosRaw(0, 0, 0);
        previewPlayer.xo = previewPlayer.yo = previewPlayer.zo = 0;
        previewPlayer.setYRot(0);
        previewPlayer.yRotO = 0;
        previewPlayer.yBodyRot = previewPlayer.yBodyRotO = 0;
        previewPlayer.yHeadRot = previewPlayer.yHeadRotO = 0;
        previewPlayer.setXRot(0);
        previewPlayer.xRotO = 0;
        previewPlayer.setCustomNameVisible(false);
    }

    @Override
    public void tick() {
        super.tick();
        updatePreviewPlayer();
        if (previewPlayer != null) previewPlayer.tickCount++;
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        float opacity = open.update();
        if (closing && opacity < .025f) {
            minecraft.setScreen(parent);
            return;
        }
        long now = System.nanoTime();
        float step = lastFrameNs == 0 ? 0 : Math.min(.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;
        if (autoRotate && !dragging) yaw = Mth.wrapDegrees(yaw + step * 16);
        layout();
        context.fill(0,0,width,height,alpha(INK,opacity*.62));
        card(context,pX,pY,pW,pH,alpha(INK,opacity),alpha(GRAY,opacity*.24));
        text(context,IridiumUi.tr("darkiridium.cosmetics.collection").getString(),pX+16,pY+16,pW*.52f,1.35f,CREAM,opacity,true);
        String coins = translated("darkiridium.cosmetics.coins", HalloweenCoins.getCoins());
        text(context,coins,pX+pW-43-IridiumUi.bounds(IridiumUi.text(coins)).width()*.78f,pY+20,100,.78f,GRAY,opacity,false);
        boolean closeHovered = inside(mouseX, mouseY, pX + pW - 36, pY + 9, 26, 26);
        text(context,"×",pX+pW-27,pY+17,13,1.15f,closeHovered?CREAM:GRAY,opacity,false);
        int headerLine = (int)listY - 10;
        context.fill((int)pX+16,headerLine,(int)(pX+pW-16),headerLine+1,alpha(GRAY,opacity*.22));
        renderList(context,mouseX,mouseY,opacity);
        renderPreview(context,opacity);
        renderActions(context,mouseX,mouseY,opacity);
    }

    private void layout() {
        pW = Math.max(180, Math.min(660, width - 20));
        pH = Math.max(160, Math.min(404, height - 20));
        pX = (width - pW) / 2f; pY = (height - pH) / 2f;
        rightW = (pW - 48) * .58f;
        rightX = pX + pW - rightW - 16;
        listX = pX + 16; listY = pY + (pH < 230 ? 44 : 52);
        listW = rightX - listX - 16; listBottom = pY + pH - 16;
        float actionInset = pH < 230 ? 36 : 44;
        previewX = rightX; previewY = listY; previewW = rightW; previewH = pY + pH - actionInset - 8 - previewY;
        applyX = rightX; applyY = pY + pH - actionInset; applyW = (rightW - 8) * .63f; applyH = 28;
        removeX = rightX + applyW + 8; removeY = applyY; removeW = rightW - applyW - 8; removeH = applyH;
    }

    private void renderList(GuiGraphics context, int mouseX, int mouseY, float opacity) {
        float visible=Math.max(1,listBottom-listY);
        float total=items.size()*(ROW_H+ROW_GAP)-ROW_GAP;
        float maxScroll=Math.max(0,total-visible);
        listScroll.resize(total,visible);
        scroll=listScroll.update();
        context.enableScissor((int)listX,(int)listY,(int)(listX+listW),(int)listBottom);
        try {
            for(int i=0;i<items.size();i++) {
                Item item=items.get(i);
                float y=listY-scroll+i*(ROW_H+ROW_GAP);
                if(y+ROW_H<=listY || y>=listBottom) continue;
                boolean chosen=selectedId.equals(item.id);
                boolean hover=mouseY>=listY && mouseY<listBottom && inside(mouseX,mouseY,listX,y,listW-5,ROW_H);
                boolean equipped=item.setting.getValue() && module.isToggled();
                int background=chosen?mix(INK,CREAM,.12):hover?mix(INK,CREAM,.06):INK;
                card(context,listX,y,listW-5,ROW_H,alpha(background,opacity),0);
                if (chosen) {
                    int accentX = (int)listX + 2;
                    context.fill(accentX, (int)y + 7, accentX + 2, (int)y + 29, alpha(ORANGE, opacity));
                }
                boolean locked = locked(item);
                float tx=listX+10,textWidth=Math.max(1,listW-42);
                text(context,item.title,tx,y+(locked||equipped?7:13),textWidth,.91f,CREAM,opacity,chosen);
                if(locked||equipped) {
                    String status=locked?translated("darkiridium.cosmetics.price", HalloweenShop.price(item.id))
                            :translated("darkiridium.cosmetics.equipped");
                    text(context,status,tx,y+22,textWidth,.70f,equipped?mix(SAGE,CREAM,.32):GRAY,opacity,false);
                }
                float starX=listX+listW-18,starY=y+18;
                var favorite=new GuiMesh(context,(int)listX,Math.max((int)listY,(int)y),(int)listW,
                        Math.max(1,(int)(Math.min(listBottom,y+ROW_H)-Math.max(listY,y))));
                favorite.star(starX,starY,5.1f,alpha(item.favorite?ORANGE:GRAY,opacity),item.favorite);
                favorite.submit(context);
            }
        } finally { context.disableScissor(); }
        if(maxScroll>0) {
            float handle=Math.max(14,visible*visible/total);
            int x=(int)(listX+listW-2), top=(int)(listY+(visible-handle)*scroll/maxScroll);
            context.fill(x,(int)listY,x+1,(int)listBottom,alpha(GRAY,opacity*.28));
            context.fill(x,top,x+1,top+(int)handle,alpha(GRAY,opacity*.74));
        }
    }

    private void renderPreview(GuiGraphics context,float opacity) {
        Item item=selected();
        card(context,previewX,previewY,previewW,previewH,alpha(CREAM,opacity),alpha(PAPER,opacity));
        boolean compact = previewH < 126;
        text(context,item.title,previewX+12,previewY+12,previewW-24,1.16f,INK,opacity,true);
        if (!compact)
            text(context,item.description,previewX+12,previewY+28,previewW-24,.82f,mix(INK,GRAY,.56),opacity,false);
        if(previewPlayer==null) {
            text(context,translated("darkiridium.cosmetics.preview_world"),previewX+12,previewY+previewH*.48f,
                    previewW-24,.8f,INK,opacity,false);
        } else {
            int top = compact ? 25 : 44;
            int x=(int)previewX+5,y=(int)previewY+top,w=(int)previewW-10,h=Math.max(1,(int)previewH-top-24);
            renderModel(context,item.id,x,y,w,h,bounds(item.id),yaw,pitch,zoom);
        }
        String caption = System.currentTimeMillis() < statusUntil ? status
                : translated("darkiridium.cosmetics.camera_hint");
        text(context,caption,previewX+12,previewY+previewH-17,previewW-63,.74f,mix(INK,GRAY,.52),opacity,false);
        card(context,previewX+previewW-42,previewY+previewH-23,34,16,
                alpha(autoRotate?ORANGE:PAPER,opacity),alpha(INK,opacity*.22));
        centered(context,translated("darkiridium.cosmetics.auto"),previewX+previewW-42,previewY+previewH-23,
                34,16,.72f,INK,opacity);
    }

    private void renderModel(GuiGraphics context, String id, int x, int y, int w, int h,
                             Bounds bounds, float yaw, float pitch, float zoom) {
        float aspect = w / (float) Math.max(1, h);
        float fov = (float) Math.toRadians(37);
        float distance = (Math.max(bounds.height, bounds.width / aspect) / (2 * (float) Math.tan(fov / 2)) + 0.65f) / zoom;
        float yawRadians = (float) Math.toRadians(yaw), pitchRadians = (float) Math.toRadians(pitch);
        float horizontal = distance * (float) Math.cos(pitchRadians);
        Matrix4f view = new Matrix4f().lookAt(bounds.centerX + (float) Math.sin(yawRadians) * horizontal,
                bounds.centerY + (float) Math.sin(pitchRadians) * distance, (float) Math.cos(yawRadians) * horizontal,
                bounds.centerX, bounds.centerY, 0, 0, 1, 0);
        Matrix4f projection = new Matrix4f().perspective(fov, aspect, 0.05f, 80);
        GuiSceneRenderer.render(context, x, y, w, h, projection, view, matrices -> {
            var pedestal = new SceneMesh.Builder();
            pedestal.oval(point(0,-.071,0),.61,.077,.61,26,alpha(GRAY,1));
            pedestal.draw(matrices,Vec3.ZERO,true);
            renderPreviewEntity(minecraft.getEntityRenderDispatcher().getRenderer(previewPlayer), previewPlayer, matrices);
            module.renderCosmeticForGui(id, previewPlayer, matrices, 0);
        });
    }

    private <E extends Entity, S extends EntityRenderState> void renderPreviewEntity(
            EntityRenderer<? super E, S> renderer, E entity, PoseStack matrices) {
        S state = renderer.createRenderState(entity, 1);
        state.nameTag = null;
        state.leashStates = null;
        if (state instanceof EmoteRenderState emote) emote.darkvisuals$setEmoteOwner(null);
        if (state instanceof AvatarRenderState playerState && minecraft.player != null) {
            // A fresh dummy has no skin-layer flags. Match the owner's complete skin, not just its base layer.
            playerState.showHat = minecraft.player.isModelPartShown(PlayerModelPart.HAT);
            playerState.showJacket = minecraft.player.isModelPartShown(PlayerModelPart.JACKET);
            playerState.showLeftSleeve = minecraft.player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            playerState.showRightSleeve = minecraft.player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
            playerState.showLeftPants = minecraft.player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
            playerState.showRightPants = minecraft.player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
            playerState.showCape = minecraft.player.isModelPartShown(PlayerModelPart.CAPE);
        }
        dev.darkvisuals.compat.LegacyEntities.preview(renderer, state, matrices);
    }

    private static Bounds bounds(String id) {
        return switch (id) {
            case "w1", "w2", "robot_tentacles", "kagune" -> new Bounds(4.0f, 3.0f, 0, 1.12f);
            case "black", "hw_spider" -> new Bounds(2.9f, 2.6f, 0, 1.08f);
            case "hw_bone_wings" -> new Bounds(3.6f, 2.8f, 0, 1.15f);
            case "pet_death" -> new Bounds(2.6f, 3.3f, -0.30f, 1.45f);
            case "pet_zombie" -> new Bounds(2.7f, 2.5f, -0.30f, 1.05f);
            default -> new Bounds(1.9f, 2.6f, 0, 1.12f);
        };
    }

    private static boolean backItem(String id) {
        return switch (id) {
            case "black", "w1", "w2", "kagune", "robot_tentacles", "katana",
                    "hw_spider", "hw_pumpkin", "hw_bone_wings" -> true;
            default -> false;
        };
    }

    private void resetCamera() { yaw = backItem(selectedId) ? 205 : 25; pitch = 8; zoom = 1; autoRotate = false; }

    private void renderActions(GuiGraphics g,int mouseX,int mouseY,float opacity) {
        Item item=selected();
        boolean equipped=item.setting.getValue()&&module.isToggled();
        boolean hover=inside(mouseX,mouseY,applyX,applyY,applyW,applyH);
        int apply = equipped ? mix(INK, CREAM, .08) : hover ? mix(ORANGE, CREAM, .19) : ORANGE;
        card(g,applyX,applyY,applyW,applyH,alpha(apply,opacity),0);
        String label=locked(item)?translated("darkiridium.cosmetics.buy", HalloweenShop.price(item.id))
                :equipped?translated("darkiridium.cosmetics.equipped"):translated("darkiridium.wardrobe.equip");
        centered(g,label,applyX,applyY,applyW,applyH,.87f,equipped?mix(SAGE,CREAM,.35):INK,opacity);
        boolean removeHover=inside(mouseX,mouseY,removeX,removeY,removeW,removeH);
        card(g,removeX,removeY,removeW,removeH,alpha(mix(INK,CREAM,equipped&&removeHover?.12:.05),opacity),alpha(GRAY,opacity*.22));
        centered(g,translated("darkiridium.wardrobe.remove"),removeX,removeY,removeW,removeH,.82f,equipped?CREAM:GRAY,opacity);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (closing || open.getValue() < 0.85f) return true;
        if (button == 0 && inside(mx, my, pX + pW - 36, pY + 9, 26, 26)) { onClose(); return true; }
        if (inside(mx, my, previewX, previewY, previewW, previewH)) {
            if (button == 1) { resetCamera(); return true; }
            if (button == 0 && inside(mx, my, previewX + previewW - 42, previewY + previewH - 23, 34, 16)) {
                autoRotate = !autoRotate; return true;
            }
            if (button == 0) { dragging = true; autoRotate = false; return true; }
        }
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (inside(mx, my, applyX, applyY, applyW, applyH)) {
            if (!selected().setting.getValue() || !module.isToggled()) applySelected();
            return true;
        }
        if (inside(mx, my, removeX, removeY, removeW, removeH)) {
            if (selected().setting.getValue()) updateEquipment(selected(), false);
            return true;
        }
        if (inside(mx, my, listX, listY, listW, listBottom - listY)) {
            for (int i = 0; i < items.size(); i++) {
                float y = listY - scroll + i * (ROW_H + ROW_GAP);
                if (!inside(mx, my, listX, y, listW-5, ROW_H)) continue;
                Item item = items.get(i);
                if (inside(mx, my, listX + listW - 30, y + 6, 24, 24)) {
                    item.favorite = !item.favorite; saveFavorites(); sortItems();
                } else {
                    selectedId = item.id; resetCamera(); statusUntil = 0;
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void applySelected() {
        Item item = selected();
        try {
            if (locked(item) && !HalloweenShop.purchase(item.id)) {
                message("Нужно " + HalloweenShop.price(item.id) + " коинов"); return;
            }
        } catch (RuntimeException e) {
            dev.darkvisuals.darkvisuals.LOGGER.warn("[Cosmetics] Purchase could not be saved", e);
            message("Ошибка сохранения — монеты не списаны");
            return;
        }
        updateEquipment(item, true);
    }

    private void updateEquipment(Item item, boolean equipped) {
        boolean wasEquipped = item.setting.getValue();
        boolean wasEnabled = module.isToggled();
        try {
            item.setting.setValue(equipped);
            if (equipped) module.setEnabled(true);
            ClickGuiManager.get().saveSettings();
            message(equipped ? "Надето: " + item.title : "Косметика снята");
        } catch (IOException | RuntimeException failure) {
            try {
                item.setting.setValue(wasEquipped);
                module.setEnabled(wasEnabled);
            } catch (RuntimeException rollback) {
                failure.addSuppressed(rollback);
            }
            dev.darkvisuals.darkvisuals.LOGGER.warn("[Cosmetics] Equipment could not be saved", failure);
            message("Не удалось сохранить экипировку");
        }
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && dragging) {
            yaw = Mth.wrapDegrees(yaw - (float) dx * 0.75f);
            pitch = Mth.clamp(pitch + (float) dy * 0.45f, -28, 35);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && dragging) { dragging = false; return true; }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (closing) return true;
        if (inside(mx, my, previewX, previewY, previewW, previewH)) {
            zoom = Mth.clamp(zoom + (float) vertical * 0.10f, 0.65f, 1.7f); return true;
        }
        if (inside(mx, my, listX, listY, listW, listBottom - listY)) {
            listScroll.move(-vertical * 34); return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (keyCode == GLFW.GLFW_KEY_R) { resetCamera(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() { closing = true; dragging = false; open.setTarget(0); }

    @Override
    public void removed() { previewPlayer = null; dragging = false; super.removed(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private void message(String text) { status = text; statusUntil = System.currentTimeMillis() + 3200; }
    private static String translated(String key, Object... args) { return IridiumUi.tr(key, args).getString(); }
    private Item selected() { return items.stream().filter(i -> i.id.equals(selectedId)).findFirst().orElse(items.getFirst()); }
    private static boolean locked(Item item) { return HalloweenShop.isHalloween(item.id) && !HalloweenShop.isUnlocked(item.id); }
    private void sortItems() { items.sort((a, b) -> Boolean.compare(b.favorite, a.favorite)); }

    private void loadFavorites() {
        try {
            Set<String> favorites = new HashSet<>(Arrays.asList(prefs.get("favorites", "").split(",")));
            for (Item item : items) item.favorite = favorites.contains(item.id);
        } catch (RuntimeException ignored) { }
    }

    private void saveFavorites() {
        try { prefs.put("favorites", String.join(",", items.stream().filter(i -> i.favorite).map(i -> i.id).toList())); }
        catch (RuntimeException e) { message("Не удалось сохранить избранное"); }
    }

    private static void card(GuiGraphics g,float x,float y,float w,float h,int background,int edge) {
        if(w<=0||h<=0) return;
        IridiumUi.surface(g,(int)x,(int)y,(int)w,(int)h,background);
        if((edge>>>24)>0) IridiumUi.outline(g,(int)x,(int)y,(int)w,(int)h,edge);
    }

    private static void text(GuiGraphics g,String value,float x,float y,float width,float scale,int color,float opacity,boolean heading) {
        if(value.isEmpty()||width<1) return;
        var label=IridiumUi.text(value);
        var face=heading?IridiumUi.Face.BOLD:IridiumUi.Face.REGULAR;
        float fit=Math.min(scale,width/Math.max(1,IridiumUi.bounds(label,face).width()));
        IridiumUi.label(g,label,x,y,fit,alpha(color,opacity),face);
    }

    private static void centered(GuiGraphics g,String value,float x,float y,float w,float h,float scale,int color,float opacity) {
        var label=IridiumUi.text(value);
        var face=IridiumUi.Face.BOLD;
        var ink=IridiumUi.bounds(label,face);
        float fit=Math.min(scale,(w-10)/Math.max(1,ink.width()));
        IridiumUi.label(g,label,x+(w-ink.width()*fit)/2,y+(h-ink.height()*fit)/2,fit,alpha(color,opacity),face);
    }

    private static boolean inside(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
    private record Bounds(float width, float height, float centerX, float centerY) {}

    private static final class Item {
        final String id, title, description;
        final BooleanSetting setting;
        boolean favorite;
        Item(String id, String title, String description, BooleanSetting setting) {
            this.id = id; this.title = title; this.description = description; this.setting = setting;
        }
    }
}
