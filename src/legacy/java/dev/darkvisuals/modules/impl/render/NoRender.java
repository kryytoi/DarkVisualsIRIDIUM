package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;

public class NoRender extends Module {

    public @NotNull BooleanSetting hurtCam = new BooleanSetting(I18n.get("NoHurtCam"), true);
    public @NotNull BooleanSetting fire = new BooleanSetting(I18n.get("Fire"), true);
    public @NotNull BooleanSetting totem = new BooleanSetting(I18n.get("Totem"), true);
    public @NotNull BooleanSetting potions = new BooleanSetting(I18n.get("Potions"), true);
    public @NotNull BooleanSetting blocks = new BooleanSetting(I18n.get("Blocks"), true);
    public @NotNull BooleanSetting scoreboard = new BooleanSetting(I18n.get("ScoreBoard"), false);
    public @NotNull BooleanSetting bossBar = new BooleanSetting(I18n.get("BossBar"), false);
    public @NotNull BooleanSetting particles = new BooleanSetting(I18n.get("Particles"), true);
    public @NotNull BooleanSetting armor = new BooleanSetting(I18n.get("Armor"), false);
    public @NotNull BooleanSetting limbs = new BooleanSetting(I18n.get("Limbs"), false);

    public NoRender() {
        super("NoRender", Category.Render, I18n.get("module.norender.description"));
        getSettings().add(hurtCam);
        getSettings().add(fire);
        getSettings().add(totem);
        getSettings().add(potions);
        getSettings().add(blocks);
        getSettings().add(scoreboard);
        getSettings().add(bossBar);
        getSettings().add(particles);
        getSettings().add(armor);
        getSettings().add(limbs);
    }
}
