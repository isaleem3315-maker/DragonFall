package dev.dragonfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/** Parry and dash body poses for your own player (seen in third person). */
public final class PlayerPose {
    static int parryAt = -100, dashAt = -100, side = 1;
    static boolean freeze;
    static float tailX, tailZ = 1;

    public static void apply(HumanoidModel<?> model, AvatarRenderState state) {
        var player = Minecraft.getInstance().player;
        if (player == null || state.id != player.getId()) return;
        float t = state.ageInTicks - parryAt;
        float p = weight(t, 2, freeze ? 8 : 4, freeze ? 14 : 10);
        if (p > 0) { // wide cocked back guard that slashes through to the other side
            float cut = Mth.clamp((t - 1) / 2.5f, 0, 1);
            cut = 1 - (1 - cut) * (1 - cut) * (1 - cut);
            var lead = side > 0 ? model.rightArm : model.leftArm;
            var brace = side > 0 ? model.leftArm : model.rightArm;
            blend(lead, p, Mth.lerp(cut, -0.6f, -2.1f), side * Mth.lerp(cut, 0.7f, -0.9f), side * Mth.lerp(cut, 0.6f, -0.25f));
            blend(brace, p, -1.1f, side * 0.6f, side * -0.2f);
            float twist = side * Mth.lerp(cut, 0.55f, -0.45f) * p;
            model.body.yRot += twist;
            model.head.yRot -= twist * 0.3f;
            model.rightLeg.xRot += side * 0.45f * p;
            model.leftLeg.xRot -= side * 0.45f * p;
        }
        float d = weight(state.ageInTicks - dashAt, 2, 5, 11);
        if (d > 0) { // low lean with both arms swept back
            blend(model.rightArm, d, 1.25f, 0, 0.35f);
            blend(model.leftArm, d, 1.25f, 0, -0.35f);
            model.body.xRot += 0.5f * d;
            model.rightLeg.z += 4 * d;
            model.leftLeg.z += 4 * d;
            model.rightLeg.xRot += 0.7f * d;
            model.leftLeg.xRot -= 0.5f * d;
        }
    }

    /** Fast ease in, hold, smooth ease out. */
    private static float weight(float t, float in, float hold, float end) {
        if (t < 0 || t >= end) return 0;
        float x = t < in ? t / in : t < hold ? 1 : 1 - (t - hold) / (end - hold);
        return x * x * (3 - 2 * x);
    }

    private static void blend(net.minecraft.client.model.geom.ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }
}
