package dev.dragonfall.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.dragonfall.Dragonfall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Wind ribbons for the dash and a big slash, star and shock rings for the parry. */
final class PlayerFxLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WHITE = Dragonfall.id("textures/entity/white.png");

    PlayerFxLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState s, float yRot, float xRot) {
        var player = Minecraft.getInstance().player;
        if (player == null || s.id != player.getId()) return;
        float dash = s.ageInTicks - PlayerPose.dashAt, parry = s.ageInTicks - PlayerPose.parryAt;
        if (dash >= 0 && dash < 11) nodes.submitCustomGeometry(pose, RenderTypes.eyes(WHITE), (p, b) -> wind(p, b, dash));
        if (parry >= 0 && parry < 13) nodes.submitCustomGeometry(pose, RenderTypes.eyes(WHITE), (p, b) -> clash(p, b, parry));
    }

    private void wind(PoseStack.Pose pose, VertexConsumer b, float t) {
        float fade = 1 - t / 11, dx = PlayerPose.tailX, dz = PlayerPose.tailZ; // direction the wind trails
        for (int i = 0; i < 22; i++) {
            float side = ((i * 37) % 23 - 11), y = -6 + (i * 53) % 29, start = -10 + (i * 29) % 17 + t * 2.2f, len = 22 + (i * 13) % 20;
            float[] last = null;
            for (int k = 0; k <= 8; k++) {
                float u = k / 8f, along = start + len * u, sway = Mth.sin(u * 4 - t * 1.3f + i) * 2.5f * u;
                float x = dx * along - dz * (side + sway), z = dz * along + dx * (side + sway), h = Mth.sin(u * Mth.PI) * 0.7f + 0.05f;
                float[] now = {x, y + sway - h, z, x, y + sway + h, z};
                if (last != null) quad(pose, b, last[0], last[1], last[2], last[3], last[4], last[5], now[3], now[4], now[5], now[0], now[1], now[2],
                        argb(fade * 0.8f * Mth.sin(u * Mth.PI), i % 3 == 0 ? 0xBFEFFF : 0xFFFFFF));
                last = now;
            }
        }
        for (int i = 0; i < 2; i++) arc(pose, b, 0, 22 - i * 9, 0, 10 + t * 2, 13 + t * 2.4f, t * 0.9f + i * 3, 4.2f, 0.15f, argb(fade * 0.7f, 0xE8FBFF));
    }

    private void clash(PoseStack.Pose pose, VertexConsumer b, float t) {
        float fade = 1 - t / 13, grow = 1 - fade * fade * fade;
        int side = PlayerPose.side;
        // layered crescent sweeping across the front
        float sweep = Mth.clamp(t / 4, 0, 1) * 4.2f, from = -Mth.HALF_PI - side * 2.1f;
        for (int i = 0; i < 3; i++)
            arc(pose, b, 0, 5 + i, 0, 17 + i * 4 + grow * 6, 26 + i * 3 + grow * 8, side > 0 ? from : from - sweep, sweep, 0.22f * side,
                    argb(fade * (1 - i * 0.28f), i == 0 ? 0xFFFFFF : i == 1 ? 0xFFD860 : 0xFF8A20));
        boolean hit = PlayerPose.freeze;
        if (t > 9 && !hit) return;
        float size = hit ? 1.7f : 0.7f, cy = 3, cz = -17;
        for (int i = 0; i < 12; i++) { // jagged impact star
            float a = i * Mth.TWO_PI / 12 + 0.2f, len = (i % 3 == 0 ? 30 : i % 2 == 0 ? 19 : 12) * size * (0.4f + grow), w = 1.8f * size * fade;
            float c = Mth.cos(a), n = Mth.sin(a);
            quad(pose, b, -n * w, cy + c * w, cz, n * w, cy - c * w, cz, c * len, cy + n * len, cz, c * len, cy + n * len, cz, argb(fade, i % 2 == 0 ? 0xFFFFFF : 0xFFE070));
        }
        for (int r = 0; hit && r < 3; r++) { // shock rings facing forward
            float out = Math.max(0, grow * 40 - r * 9);
            for (int i = 0; i < 36; i++) {
                float a = i * Mth.TWO_PI / 36, c = (i + 1) * Mth.TWO_PI / 36, in = Math.max(0, out - 4 * fade);
                quad(pose, b, Mth.cos(a) * in, cy + Mth.sin(a) * in, cz - r, Mth.cos(a) * out, cy + Mth.sin(a) * out, cz - r,
                        Mth.cos(c) * out, cy + Mth.sin(c) * out, cz - r, Mth.cos(c) * in, cy + Mth.sin(c) * in, cz - r, argb(fade, r == 0 ? 0xFFFFFF : 0xFFC040));
            }
        }
    }

    /** Flat crescent around (x,y,z), thin at both ends. */
    private void arc(PoseStack.Pose pose, VertexConsumer b, float x, float y, float z, float in, float out, float start, float span, float tilt, int colour) {
        float mid = (in + out) / 2, half = (out - in) / 2;
        for (int i = 0; i < 28; i++) {
            float u = i / 28f, v = (i + 1) / 28f, a = start + span * u, c = start + span * v;
            float h = half * Mth.sin(u * Mth.PI), k = half * Mth.sin(v * Mth.PI);
            float x1 = Mth.cos(a), z1 = Mth.sin(a), x2 = Mth.cos(c), z2 = Mth.sin(c);
            quad(pose, b, x + x1 * (mid - h), y + x1 * mid * tilt, z + z1 * (mid - h), x + x1 * (mid + h), y + x1 * mid * tilt, z + z1 * (mid + h),
                    x + x2 * (mid + k), y + x2 * mid * tilt, z + z2 * (mid + k), x + x2 * (mid - k), y + x2 * mid * tilt, z + z2 * (mid - k), colour);
        }
    }

    private static int argb(float alpha, int rgb) { return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb; }

    private void quad(PoseStack.Pose pose, VertexConsumer b, float ax, float ay, float az, float bx, float by, float bz,
                      float cx, float cy, float cz, float dx, float dy, float dz, int colour) {
        float[][] q = {{ax, ay, az}, {bx, by, bz}, {cx, cy, cz}, {dx, dy, dz}};
        for (int i = 0; i < 8; i++) { // both windings
            float[] p = q[i < 4 ? i : 7 - i];
            b.addVertex(pose, p[0] / 16, p[1] / 16, p[2] / 16).setColor(colour).setUv(0.5f, 0.5f)
                    .setOverlay(655360).setLight(0xF000F0).setNormal(pose, 0, -1, 0);
        }
    }
}
