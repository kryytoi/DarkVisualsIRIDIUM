package dev.darkvisuals.emotes;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;

public final class EmoteRegistry {

    private static final Map<String, Emote> EMOTES = new LinkedHashMap<>();

    public static final Emote WAVE = register(new Emote(
            "wave",
            "emote.darkvisuals.wave",
            3200L,
            (model, blend, seconds) -> {

                float wave = Mth.sin(seconds * 7.5f) * 0.45f;

                float targetPitch = -(float) Math.PI * 0.92f;
                float targetYaw = 0.0f;
                float targetRoll = -0.30f + wave;

                model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, targetPitch);
                model.rightArm.yRot = Mth.lerp(blend, model.rightArm.yRot, targetYaw);
                model.rightArm.zRot = Mth.lerp(blend, model.rightArm.zRot, targetRoll);

                model.head.zRot = Mth.lerp(blend, model.head.zRot, wave * 0.12f);
            }
    ));

    public static final Emote BICEPS = register(new Emote(
            "biceps",
            "emote.darkvisuals.biceps",
            3600L,
            (model, blend, seconds) -> {

                float squeeze = Mth.sin(seconds * 7.0f) * 0.5f + 0.5f;

                float targetPitch = -1.15f - squeeze * 0.22f;
                float targetYaw = -0.35f;
                float targetRoll = -0.25f;

                model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, targetPitch);
                model.rightArm.yRot = Mth.lerp(blend, model.rightArm.yRot, targetYaw);
                model.rightArm.zRot = Mth.lerp(blend, model.rightArm.zRot, targetRoll);

                model.leftArm.yRot = Mth.lerp(blend, model.leftArm.yRot, 0.15f);
                model.head.xRot = Mth.lerp(blend, model.head.xRot, -0.15f);
                model.head.zRot = Mth.lerp(blend, model.head.zRot, 0.22f);
            }
    ));

    public static final Emote SIT = register(new Emote(
            "sit",
            "emote.darkvisuals.sit",
            600000L,
            (model, blend, seconds) -> {

                model.rightLeg.xRot = Mth.lerp(blend, model.rightLeg.xRot, -1.5f);
                model.leftLeg.xRot = Mth.lerp(blend, model.leftLeg.xRot, -1.5f);

                model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, -0.6f);
                model.leftArm.xRot = Mth.lerp(blend, model.leftArm.xRot, -0.6f);

                model.body.xRot = Mth.lerp(blend, model.body.xRot, 0.12f);
            }
    ));

    public static final Emote LIE = register(new Emote(
            "lie",
            "emote.darkvisuals.lie",
            600000L,
            (model, blend, seconds) -> {

                model.body.xRot = Mth.lerp(blend, model.body.xRot, -1.45f);

                model.head.xRot = Mth.lerp(blend, model.head.xRot, 0.55f);

                model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, -0.05f);
                model.rightArm.zRot = Mth.lerp(blend, model.rightArm.zRot, 0.28f);
                model.leftArm.xRot = Mth.lerp(blend, model.leftArm.xRot, -0.05f);
                model.leftArm.zRot = Mth.lerp(blend, model.leftArm.zRot, -0.28f);

                model.rightLeg.xRot = Mth.lerp(blend, model.rightLeg.xRot, 0.06f);
                model.rightLeg.yRot = Mth.lerp(blend, model.rightLeg.yRot, -0.12f);
                model.leftLeg.xRot = Mth.lerp(blend, model.leftLeg.xRot, 0.06f);
                model.leftLeg.yRot = Mth.lerp(blend, model.leftLeg.yRot, 0.12f);
            }
    ));

    public static final Emote TWERK = register(new Emote(
            "twerk",
            "emote.darkvisuals.twerk",
            4500L,
            (model, blend, seconds) -> {

                float shake = Mth.sin(seconds * 9.5f);

                model.body.xRot = Mth.lerp(blend, model.body.xRot, 0.55f + shake * 0.28f);
                model.body.zRot = Mth.lerp(blend, model.body.zRot, shake * 0.07f);

                model.head.xRot = Mth.lerp(blend, model.head.xRot, 0.35f);
                model.rightArm.xRot = Mth.lerp(blend, model.rightArm.xRot, -0.5f);
                model.leftArm.xRot = Mth.lerp(blend, model.leftArm.xRot, -0.5f);
                model.rightLeg.xRot = Mth.lerp(blend, model.rightLeg.xRot, 0.22f);
                model.leftLeg.xRot = Mth.lerp(blend, model.leftLeg.xRot, 0.22f);
                model.rightLeg.yRot = Mth.lerp(blend, model.rightLeg.yRot, -0.08f);
                model.leftLeg.yRot = Mth.lerp(blend, model.leftLeg.yRot, 0.08f);
            }
    ));

    private static Emote register(Emote emote) {
        EMOTES.put(emote.id(), emote);
        return emote;
    }

    public static Emote byId(String id) {
        return EMOTES.get(id);
    }

    public static List<Emote> all() {
        return List.copyOf(EMOTES.values());
    }

    public static Map<String, Emote> map() {
        return Collections.unmodifiableMap(EMOTES);
    }

    private EmoteRegistry() {}
}
