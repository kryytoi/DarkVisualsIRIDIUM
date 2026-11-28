package dev.darkvisuals.modules.impl.render;

import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import com.example.darkiridium.client.render.SceneMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.managers.CosmeticsSyncManager;
import dev.darkvisuals.client.ui.cosmetics.CosmeticsScreen;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ButtonSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Cosmetics extends Module {
    private final ButtonSetting openMenu =
            new ButtonSetting("Открыть меню", () -> mc.setScreen(new CosmeticsScreen(this, mc.screen)));

    private final BooleanSetting nimbus = new BooleanSetting("Нимб", true);
    private final BooleanSetting wings = new BooleanSetting("Крылья", true);
    private final BooleanSetting wings2 = new BooleanSetting("Крылья 2", false);
    private final BooleanSetting blackWings = new BooleanSetting("Чёрный крылья", false);

    private final BooleanSetting butterflyWingAnimation = new BooleanSetting("Анимация крыльев", true, () -> wings.getValue());
    private final NumberSetting butterflyWingSize = new NumberSetting("Размер", 1.0f, 0.65f, 1.8f, 0.05f);
    private final BooleanSetting classicWingAnimation = new BooleanSetting("Анимация крыльев 2", true, () -> wings2.getValue());
    private final NumberSetting classicWingSize = new NumberSetting("Размер 2", 1.0f, 0.65f, 1.8f, 0.05f);
    private final BooleanSetting blackWingAnimation = new BooleanSetting("Анимация чёрных крыльев", true, () -> blackWings.getValue());
    private final NumberSetting blackWingSize = new NumberSetting("Размер чёрных", 1.0f, 0.65f, 1.8f, 0.05f);

    private final BooleanSetting cap = new BooleanSetting("Кепка", false, () -> false);
    private final BooleanSetting chinaHat = new BooleanSetting("Шляпа", false, () -> false);
    private final BooleanSetting kagune = new BooleanSetting("Кагуне", false, () -> false);
    private final BooleanSetting mortyPatch = new BooleanSetting("Повязка Морти", false, () -> false);
    private final BooleanSetting nikeCap = new BooleanSetting("Кепка Nike", false, () -> false);
    private final BooleanSetting robotTentacles = new BooleanSetting("Робо-щупальца", false, () -> false);
    private final BooleanSetting horns = new BooleanSetting("Рожки Дьявола", false, () -> false);
    private final BooleanSetting katana = new BooleanSetting("Катана", false, () -> false);
    private final BooleanSetting catEars = new BooleanSetting("Кошачьи ушки", false, () -> false);
    private final BooleanSetting bandana = new BooleanSetting("Бандана", false, () -> false);
    private final BooleanSetting crown = new BooleanSetting("Корона", false, () -> false);

    // --- хэллоуинская платная косметика ---
    private final BooleanSetting halloweenSpider = new BooleanSetting("Паук на спине", false, () -> false);
    private final BooleanSetting halloweenPumpkin = new BooleanSetting("Тыква с конфетами", false, () -> false);
    private final BooleanSetting petDeath = new BooleanSetting("Питомец Смерть", false, () -> false);
    private final BooleanSetting petZombie = new BooleanSetting("Питомец Зомби", false, () -> false);
    private final BooleanSetting boneWings = new BooleanSetting("Костяные крылья", false, () -> false);

    private final NumberSetting robotTentacleSize = new NumberSetting("Размер робо-щупалец", 1.0f, 0.5f, 2.0f, 0.05f);
    private final NumberSetting robotTentacleSpeed = new NumberSetting("Скорость робо-щупалец", 1.0f, 0.1f, 3.0f, 0.05f);
    private final BooleanSetting robotTentacleAnimation = new BooleanSetting("Анимация робо-щупалец", true, () -> robotTentacles.getValue());

    private final NumberSetting kaguneSize = new NumberSetting("Размер кагуне", 1.0f, 0.5f, 2.0f, 0.05f);
    private final NumberSetting kaguneSpeed = new NumberSetting("Скорость кагуне", 1.0f, 0.1f, 3.0f, 0.05f);
    private final BooleanSetting kaguneAnimation = new BooleanSetting("Анимация кагуне", true, () -> kagune.getValue());

    private final NumberSetting chinaBrimRadius = new NumberSetting("Радиус шляпы", 0.7f, 0.3f, 1.4f, 0.05f);
    private final NumberSetting chinaOpacity = new NumberSetting("Прозрачность шляпы", 0.65f, 0.0f, 1.0f, 0.01f);


    private final Map<String, BooleanSetting> catalog = Map.ofEntries(
            Map.entry("nimbus", nimbus), Map.entry("w1", wings), Map.entry("w2", wings2),
            Map.entry("black", blackWings), Map.entry("cap", cap), Map.entry("china", chinaHat),
            Map.entry("kagune", kagune), Map.entry("morty", mortyPatch), Map.entry("nike", nikeCap),
            Map.entry("robot_tentacles", robotTentacles), Map.entry("horns", horns), Map.entry("katana", katana),
            Map.entry("cat_ears", catEars), Map.entry("bandana", bandana), Map.entry("crown", crown),
            Map.entry("hw_spider", halloweenSpider), Map.entry("hw_pumpkin", halloweenPumpkin),
            Map.entry("pet_death", petDeath), Map.entry("pet_zombie", petZombie), Map.entry("hw_bone_wings", boneWings));
    private final Map<String, CosmeticMeshes.Model> meshes = new HashMap<>();
    private final List<SceneMesh.Face> propeller = CosmeticMeshes.propeller();
    private double kaguneTime, robotTime, rotorSpeed, rotorAngle;

    public Cosmetics() {
        super("Cosmetics", Category.Render, "Визуальные украшения");
        getSettings().add(openMenu);

        // Hidden from ClickGUI, but still part of the configuration/autosave.
        getSettings().addAll(List.of(nimbus, wings, wings2, blackWings, cap, chinaHat, kagune,
                mortyPatch, nikeCap, robotTentacles, horns, katana, catEars, bandana, crown,
                halloweenSpider, halloweenPumpkin, petDeath, petZombie, boneWings));
        getSettings().addAll(List.of(butterflyWingAnimation, butterflyWingSize, classicWingAnimation,
                classicWingSize, blackWingAnimation, blackWingSize));

        getSettings().add(kaguneSize);
        getSettings().add(kaguneSpeed);
        getSettings().add(kaguneAnimation);
        getSettings().add(robotTentacleSize);
        getSettings().add(robotTentacleSpeed);
        getSettings().add(robotTentacleAnimation);
        getSettings().add(chinaBrimRadius);
        getSettings().add(chinaOpacity);

        nimbus.setVisible(() -> false);
        wings.setVisible(() -> false);
        wings2.setVisible(() -> false);
        blackWings.setVisible(() -> false);
        cap.setVisible(() -> false);
        chinaHat.setVisible(() -> false);
        mortyPatch.setVisible(() -> false);
        nikeCap.setVisible(() -> false);
        robotTentacles.setVisible(() -> false);
        kagune.setVisible(() -> false);
        horns.setVisible(() -> false);
        katana.setVisible(() -> false);
        catEars.setVisible(() -> false);
        bandana.setVisible(() -> false);
        crown.setVisible(() -> false);
        halloweenSpider.setVisible(() -> false);
        halloweenPumpkin.setVisible(() -> false);
        petDeath.setVisible(() -> false);
        petZombie.setVisible(() -> false);
        boneWings.setVisible(() -> false);
        robotTentacleSize.setVisible(() -> robotTentacles.getValue());
        robotTentacleSpeed.setVisible(() -> robotTentacles.getValue());
        butterflyWingSize.setVisible(() -> wings.getValue());
        classicWingSize.setVisible(() -> wings2.getValue());
        blackWingSize.setVisible(() -> blackWings.getValue());
        kaguneSize.setVisible(() -> kagune.getValue());
        kaguneSpeed.setVisible(() -> kagune.getValue());
        chinaBrimRadius.setVisible(() -> chinaHat.getValue());
        chinaOpacity.setVisible(() -> chinaHat.getValue());
    }

    public BooleanSetting getNimbusSetting()     { return nimbus; }
    public BooleanSetting getWingsSetting()      { return wings; }
    public BooleanSetting getWings2Setting()     { return wings2; }
    public BooleanSetting getBlackWingsSetting() { return blackWings; }
    public BooleanSetting getCapSetting()      { return cap; }
    public BooleanSetting getMortyPatchSetting() { return mortyPatch; }
    public BooleanSetting getNikeCapSetting() { return nikeCap; }
    public BooleanSetting getChinaHatSetting() { return chinaHat; }
    public BooleanSetting getKaguneSetting()   { return kagune; }
    public BooleanSetting getRobotTentaclesSetting() { return robotTentacles; }
    public BooleanSetting getHornsSetting() { return horns; }
    public BooleanSetting getKatanaSetting() { return katana; }
    public BooleanSetting getCatEarsSetting() { return catEars; }
    public BooleanSetting getBandanaSetting() { return bandana; }
    public BooleanSetting getCrownSetting() { return crown; }
    public BooleanSetting getHalloweenSpiderSetting() { return halloweenSpider; }
    public BooleanSetting getHalloweenPumpkinSetting() { return halloweenPumpkin; }
    public BooleanSetting getPetDeathSetting() { return petDeath; }
    public BooleanSetting getPetZombieSetting() { return petZombie; }
    public BooleanSetting getBoneWingsSetting() { return boneWings; }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null) return;
        kaguneTime += .18 * kaguneSpeed.getValue();
        robotTime += .18 * robotTentacleSpeed.getValue();
        boolean falling = !mc.player.onGround() && mc.player.getDeltaMovement().y < -.08;
        rotorSpeed = falling ? Math.min(rotorSpeed + .07, 1.05) : Math.max(rotorSpeed - .035, 0);
        rotorAngle += rotorSpeed;
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;
        var opaque = new SceneMesh.Builder();
        var sheer = new SceneMesh.Builder();
        float tick = event.getTickDelta();
        Vec3 eye = mc.gameRenderer.getMainCamera().position();
        for (Player player : mc.level.players()) {
            if (!player.isAlive() || player.isInvisible() || player.isSpectator()
                    || player.distanceToSqr(eye) > 72 * 72) continue;
            boolean local = player == mc.player;
            if (local && mc.options.getCameraType().isFirstPerson()) continue;
            var remote = local ? Set.<String>of() : CosmeticsSyncManager.getRemoteCosmetics(player.getUUID());
            if (!local && remote.isEmpty()) continue;
            Vec3 feet = new Vec3(Mth.lerp(tick, player.xo, player.getX()), Mth.lerp(tick, player.yo, player.getY()),
                    Mth.lerp(tick, player.zo, player.getZ()));
            boolean horizontal = player.isFallFlying() || player.isVisuallySwimming();
            double pivotHeight = horizontal ? .63 : player.isCrouching() ? 1.29 : 1.45;
            Vec3 pivot = feet.add(0, pivotHeight, 0);
            float bodyYaw = Mth.rotLerp(tick, player.yBodyRotO, player.yBodyRot);
            float headYaw = Mth.rotLerp(tick, player.yHeadRotO, player.yHeadRot);
            double time = (player.tickCount + tick) * .08;
            for (var option : catalog.entrySet()) {
                String id = option.getKey();
                if (local ? !option.getValue().getValue() : !remote.contains(id.equals("black") ? "bw" : id)) continue;
                if (horizontal && (id.equals("w1") || id.equals("w2") || id.equals("black"))) continue;
                addCosmetic(id, opaque, sheer, pivot, isHead(id) ? headYaw : bodyYaw, player.getViewXRot(tick), time,
                        rotorAngle + rotorSpeed * tick);
            }
        }
        opaque.draw(event.getMatrices(), eye, true);
        sheer.draw(event.getMatrices(), eye, false);
    }

    public void renderCosmeticForGui(String id, Player player, PoseStack matrices, float bodyYaw) {
        if (id == null || player == null || !catalog.containsKey(id)) return;
        var opaque = new SceneMesh.Builder();
        var sheer = new SceneMesh.Builder();
        var time = (System.nanoTime() % 600_000_000_000L) / 1e9;
        addCosmetic(id, opaque, sheer, player.position().add(0, 1.45, 0), bodyYaw, 0, time * 1.6, time * 3.1);
        opaque.draw(matrices, Vec3.ZERO, true);
        sheer.draw(matrices, Vec3.ZERO, false);
    }

    private void addCosmetic(String id, SceneMesh.Builder opaque, SceneMesh.Builder sheer, Vec3 pivot, float yaw,
                             float pitch, double time, double rotor) {
        double size = switch (id) {
            case "w1" -> butterflyWingSize.getValue();
            case "w2" -> classicWingSize.getValue();
            case "black" -> blackWingSize.getValue();
            case "kagune" -> kaguneSize.getValue();
            case "robot_tentacles" -> robotTentacleSize.getValue();
            case "china" -> chinaBrimRadius.getValue() / .7;
            default -> 1;
        };
        double motion = switch (id) {
            case "w1" -> butterflyWingAnimation.getValue() ? Math.sin(time * 1.9) * .10 : 0;
            case "w2" -> classicWingAnimation.getValue() ? Math.sin(time * 1.35) * .075 : 0;
            case "black" -> blackWingAnimation.getValue() ? Math.sin(time * 1.25) * .065 : 0;
            case "kagune" -> kaguneAnimation.getValue() ? Math.sin(kaguneTime + time) * .14 : 0;
            case "robot_tentacles" -> robotTentacleAnimation.getValue() ? Math.cos(robotTime + time) * .09 : 0;
            default -> 0;
        };
        double opacity = id.equals("china") ? chinaOpacity.getValue() : 1;
        double turn = -Math.toRadians(yaw) + (id.equals("nimbus") ? time * .32 : 0);
        double tilt = isHead(id) && !id.equals("nimbus") ? -Math.toRadians(pitch) : 0;
        Vec3 scale = new Vec3(size / 16 * (1 + motion), -1d / 16, -size / 16 * (1 - motion));
        if (id.startsWith("pet_")) pivot = pivot.add(0, Math.sin(time * 2) * .065, 0);
        var target = opacity >= .98 ? opaque : sheer;
        target.add(meshes.computeIfAbsent(id, CosmeticMeshes::legacy).solid(), pivot, scale, turn, tilt, opacity);
        if (id.equals("cap")) opaque.add(propeller, pivot, scale, turn + rotor, tilt, 1);
    }

    private static boolean isHead(String id) {
        return switch (id) {
            case "nimbus", "cap", "china", "nike", "morty", "horns", "cat_ears", "bandana", "crown" -> true;
            default -> false;
        };
    }
}
