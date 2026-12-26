package dev.dragonfall.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.dragonfall.Dragonfall;
import dev.dragonfall.KnightEntity;
import dev.dragonfall.KnightEntity.Attack;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class KnightRenderer extends MobRenderer<KnightEntity, KnightRenderer.State, KnightRenderer.Empty> {
    public static class State extends LivingEntityRenderState {
        public int attack = -1;
        public float time, warn = 1, total = 1;
        public boolean stunned;
    }

    public static class Empty extends EntityModel<State> {
        Empty() { super(new ModelPart(List.of(), Map.of())); }
    }

    private static final Identifier TEXTURE = Dragonfall.id("textures/entity/beast/crimson_knight.png");

    private static final Identifier WHITE = Dragonfall.id("textures/entity/white.png");

    public KnightRenderer(EntityRendererProvider.Context context) {
        super(context, new Empty(), 1.0f);
        addLayer(new Body(this));
    }

    @Override public State createRenderState() { return new State(); }
    @Override public Identifier getTextureLocation(State s) { return TEXTURE; }

    @Override public void extractRenderState(KnightEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        var a = e.attack();
        s.attack = a == null ? -1 : a.ordinal();
        s.warn = a == null ? 1 : a.warn;
        s.total = a == null ? 1 : a.total;
        s.time = e.moveTime(partial);
        s.stunned = e.stunnedPose();
    }

    private static class Body extends RenderLayer<State, Empty> {
        // bones: 0 root, 1 legR, 2 legL, 3 torso, 4 head, 5 armR, 6 armL, 7 continuous double-pointed blade, 8 mane
        private static final int[] PARENT = {-1, 0, 0, 0, 3, 3, 3, 6, 4};
        private final float[][] pivot = new float[9][3], v;
        private final int[] bone;
        private final boolean[] glow;

        Body(RenderLayerParent<State, Empty> parent) {
            super(parent);
            InputStream resource = KnightRenderer.class.getResourceAsStream("/assets/dragonfall/mesh/crimson_knight.bin");
            if (resource == null) throw new IllegalStateException("Missing Crimson Knight mesh resource");
            try (var in = new DataInputStream(resource)) {
                for (float[] p : pivot) for (int j = 0; j < 3; j++) p[j] = in.readFloat();
                int triangles = in.readInt();
                if (triangles <= 0 || triangles > 100_000) throw new IOException("Invalid triangle count: " + triangles);
                int n = Math.multiplyExact(triangles, 3);
                v = new float[n][8]; bone = new int[n]; glow = new boolean[n];
                for (int k = 0; k < n; k++) {
                    for (int j = 0; j < 8; j++) {
                        v[k][j] = in.readFloat();
                        if (!Float.isFinite(v[k][j])) throw new IOException("Non-finite knight mesh vertex at " + k);
                    }
                    bone[k] = in.readUnsignedByte();
                    if (bone[k] >= pivot.length) throw new IOException("Invalid knight mesh bone " + bone[k] + " at " + k);
                    glow[k] = in.readBoolean();
                }
                if (in.read() != -1) throw new IOException("Unexpected trailing data in knight mesh");
            } catch (IOException | ArithmeticException e) {
                throw new IllegalStateException("Could not read the knight mesh", e);
            }
        }

        // channels: 0 legR, 1 legL, 2 torsoX, 3 torsoY, 4 headX, 5 armRx, 6 armRz, 7 armLx, 8 armLz, 9 bladeRoll, 10 bladeYaw, 11 drop
        private static final float[][] WIND = {
            {-.3f,.3f,-.15f,.9f,0,-.6f,.4f,-2.6f,.9f,.3f,0,1},     // slash
            {-.5f,.5f,-.2f,.8f,0,-1.2f,.6f,.9f,-.2f,1.5f,0,2},     // thrust
            {.1f,-.1f,-.45f,0,-.3f,-3f,.2f,-3.1f,-.2f,.2f,0,-1},   // slam
            {-.6f,.6f,.15f,1.7f,0,-.4f,.8f,-1.4f,1.2f,1.4f,0,4},   // sweep
            {-1f,.7f,.35f,0,-.3f,-.4f,.7f,-2.8f,0,.2f,0,6},        // leap
            {-.5f,.4f,-.35f,.9f,0,-1.6f,.3f,-3f,.3f,1.5f,0,1},     // throw
            {0,0,-.35f,0,-.6f,-2.9f,.6f,-2.9f,-.6f,0,0,-3}};       // eclipse
        private static final float[][] HIT = {
            {-.5f,.4f,.3f,-.9f,.1f,-.3f,.5f,-.5f,-.8f,.3f,0,2},
            {-.9f,.7f,.5f,-.5f,0,.5f,.5f,-1.7f,0,1.55f,0,3},
            {-.7f,.5f,.75f,0,.3f,-.5f,.3f,-.5f,-.3f,.3f,0,5},
            {-.4f,.5f,.2f,-2.1f,0,.3f,.9f,-1.5f,-.8f,1.4f,0,3},
            {-.6f,.8f,.65f,0,.3f,.2f,.8f,-.3f,0,.4f,0,7},
            {-.8f,.6f,.55f,-.6f,.1f,.4f,.4f,-1.1f,-.2f,1.5f,0,3},
            {-.5f,.5f,.55f,0,.4f,-.3f,1.4f,-.3f,-1.4f,0,0,5}};

        private static float smooth(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

        /** Anticipation, held tremble, overshooting strike, follow through, recovery. */
        private float[] channels(State s, float time, float[] idle) {
            if (s.attack < 0) return idle;
            float[] out = new float[12];
            float snap = s.warn - 4;
            for (int i = 0; i < 12; i++) {
                float w = WIND[s.attack][i], h = HIT[s.attack][i];
                if (time < snap) {
                    out[i] = Mth.lerp(smooth(time / (snap * 0.8f)), idle[i], w);
                    if (i == 2 || i == 7) out[i] += Mth.sin(time * 2.6f) * 0.025f * smooth(time / snap);
                } else if (time < s.warn + 1) {
                    float x = Mth.clamp((time - snap) / 5, 0, 1) - 1;
                    out[i] = Mth.lerp(1 + 2.4f * x * x * x + 1.4f * x * x, w, h);
                } else out[i] = Mth.lerp(smooth((time - s.warn - 5) / Math.max(1, s.total - s.warn - 5)), h, idle[i]);
            }
            return out;
        }

        private Matrix4f[] bones(State s, float time, float yRot, float xRot) {
            float t = s.ageInTicks, walk = s.walkAnimationPos * 0.6f, amount = Math.min(s.walkAnimationSpeed, 1);
            float breath = Mth.sin(t * 0.07f), swing = Mth.sin(walk) * amount * 0.7f;
            float[] idle = {swing, -swing, breath * 0.025f + amount * 0.12f, -swing * 0.15f, 0, -0.9f + breath * 0.06f, 0.35f,
                    -0.55f + breath * 0.03f, -0.12f, 0, -0.48f, Math.abs(Mth.cos(walk)) * amount - breath * 0.3f};
            float[] c = s.stunned ? new float[]{-1.3f, 0.6f, 0.55f + breath * 0.08f, 0, 0.4f, 0.1f, 0.35f, -0.25f, -0.12f, 0, 0, 7} : channels(s, time, idle);
            float[][] r = new float[9][3];
            r[1][0] = c[0]; r[2][0] = c[1]; r[3][0] = c[2]; r[3][1] = c[3];
            r[4][0] = c[4] + xRot * Mth.DEG_TO_RAD; r[4][1] = yRot * Mth.DEG_TO_RAD - c[3] * 0.6f;
            r[5][0] = c[5]; r[5][2] = c[6]; r[6][0] = c[7]; r[6][2] = c[8]; r[7][2] = c[9]; r[7][1] = c[10];
            Matrix4f[] m = new Matrix4f[9];
            for (int i = 0; i < 9; i++) {
                float[] p = pivot[i];
                m[i] = PARENT[i] < 0 ? new Matrix4f().translate(0, c[11], 0) : new Matrix4f(m[PARENT[i]]);
                m[i].translate(p[0], p[1], p[2]).rotateZ(r[i][2]).rotateY(r[i][1]).rotateX(r[i][0]).translate(-p[0], -p[1], -p[2]);
            }
            return m;
        }

        @Override public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, State s, float yRot, float xRot) {
            if (s.isInvisible) return;
            Matrix4f[] m = bones(s, s.time, yRot, xRot);
            int overlay = LivingEntityRenderer.getOverlayCoords(s, 0);
            nodes.submitCustomGeometry(pose, getParentModel().renderType(TEXTURE), (p, buffer) -> draw(p, buffer, m, light, overlay, false));
            nodes.submitCustomGeometry(pose, RenderTypes.eyes(TEXTURE), (p, buffer) -> draw(p, buffer, m, 0xF000F0, overlay, true));
            nodes.submitCustomGeometry(pose, getParentModel().renderType(WHITE), (p, buffer) -> mane(p, buffer, m[4], s, light, overlay));
            nodes.submitCustomGeometry(pose, RenderTypes.eyes(WHITE), (p, buffer) -> effects(p, buffer, s, yRot, xRot, overlay));
        }

        /** Smooth flowing ribbons in place of the old blocky plume. */
        private void mane(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f head, State s, int light, int overlay) {
            float t = s.ageInTicks, move = Math.min(s.walkAnimationSpeed, 1);
            if (s.attack >= 0) move = 1;
            int[] shades = {0xFF5A0508, 0xFF8E0B10, 0xFFC0141A, 0xFF9C0D14, 0xFF6E070C};
            for (int i = 0; i < 7; i++) {
                float side = (i - 3) / 3f;
                Vector3f lastA = null, lastB = null;
                for (int k = 0; k <= 24; k++) {
                    float u = k / 24f, phase = t * (0.2f + move * 0.15f) - u * 6 + i * 1.3f;
                    float x = side * (3 + u * 4) + Mth.sin(phase * 0.8f) * u * 2.2f;
                    float y = -31 + Math.abs(side) * 3 + u * u * (22 - move * 14) + Mth.sin(phase) * u * 2.8f;
                    float z = 3.5f + u * (22 - Math.abs(side) * 5 + i % 2 * 3);
                    float half = 2.3f * (1 - u * u) + 0.05f;
                    Vector3f a = head.transformPosition(x - half * 0.3f, y - half, z, new Vector3f());
                    Vector3f b = head.transformPosition(x + half * 0.3f, y + half, z, new Vector3f());
                    if (lastA != null) quad(pose, buffer, lastA, lastB, b, a, shades[i % 5], shades[i % 5], light, overlay);
                    lastA = a; lastB = b;
                }
            }
        }

        private void effects(PoseStack.Pose pose, VertexConsumer buffer, State s, float yRot, float xRot, int overlay) {
            float t = s.ageInTicks;
            if (s.stunned) {
                for (int i = 0; i < 5; i++) {
                    float a = t * 0.2f + i * Mth.TWO_PI / 5;
                    ring(pose, buffer, Mth.cos(a) * 9, -35, Mth.sin(a) * 9, 0.2f, 1.6f, 0xFFFFD850, overlay);
                }
                return;
            }
            if (s.attack < 0) return;
            int colour = Attack.values()[s.attack].parry ? 0x30FF60 : 0xFF2028;
            float since = s.time - s.warn;
            if (since < 0) { // telegraph: a ring closing in on the feet
                float u = s.time / s.warn, rad = 40 - 28 * u;
                ring(pose, buffer, 0, 23.5f, 0, rad, rad + 1.5f, argb(u, colour), overlay);
                ring(pose, buffer, 0, 23.4f, 0, 11, 12, argb(u * 0.7f, colour), overlay);
            }
            if (since > -5 && since < 6 && s.attack != 5 && s.attack != 6) { // weapon trail, sampled back in time
                Vector3f lastA = null, lastB = null;
                int lastColour = 0;
                for (int k = 0; k <= 16; k++) {
                    float time = s.time - k * 0.3f;
                    if (time < s.warn - 5) break;
                    Matrix4f blade = bones(s, time, yRot, xRot)[7];
                    Vector3f a = blade.transformPosition(-43.5f, -1, -6, new Vector3f());
                    Vector3f b = blade.transformPosition(45.0f, -1, -6, new Vector3f());
                    int c = argb((1 - k / 16f) * Mth.clamp((6 - since) / 4, 0, 1), k < 3 ? 0xFFF0E0 : colour);
                    if (lastA != null) quad(pose, buffer, lastA, lastB, b, a, lastColour, c, 0xF000F0, overlay);
                    lastA = a; lastB = b; lastColour = c;
                }
            }
            boolean quake = s.attack == 2 || s.attack == 3 || s.attack == 4 || s.attack == 6;
            if (quake && since >= 0 && since < 12) {
                float u = since / 12, z = s.attack == 2 || s.attack == 4 ? -35 : 0;
                float reach = (s.attack == 6 ? 8 : s.attack == 3 ? 4 : 3) * 16;
                for (int w = 0; w < 3; w++) {
                    float rad = reach * (1 - (1 - u) * (1 - u)) * (1 - w * 0.25f);
                    ring(pose, buffer, 0, 23 - w * 0.3f, z, Math.max(0, rad - 7 * (1 - u)), rad, argb((1 - u) * (1 - w * 0.25f), w == 0 ? 0xFFF4E8 : colour), overlay);
                }
                for (int i = 0; i < 14; i++) { // light shards thrown upward
                    float a = i * Mth.TWO_PI / 14, rad = reach * (0.25f + 0.6f * u), x = Mth.cos(a) * rad, dz = z + Mth.sin(a) * rad;
                    float top = 23 - (18 + i % 3 * 8) * Mth.sin(u * Mth.PI);
                    int c = argb(1 - u, colour);
                    quad(pose, buffer, new Vector3f(x - 1, 23, dz), new Vector3f(x + 1, 23, dz), new Vector3f(x, top, dz), new Vector3f(x, top, dz), c, c, 0xF000F0, overlay);
                }
            }
        }

        private void ring(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float in, float out, int c, int overlay) {
            for (int i = 0; i < 40; i++) {
                float a = i * Mth.TWO_PI / 40, b = (i + 1) * Mth.TWO_PI / 40;
                quad(pose, buffer, new Vector3f(x + Mth.cos(a) * in, y, z + Mth.sin(a) * in), new Vector3f(x + Mth.cos(a) * out, y, z + Mth.sin(a) * out),
                        new Vector3f(x + Mth.cos(b) * out, y, z + Mth.sin(b) * out), new Vector3f(x + Mth.cos(b) * in, y, z + Mth.sin(b) * in), c, c, 0xF000F0, overlay);
            }
        }

        private static int argb(float alpha, int rgb) { return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF; }

        /** Draws both sides. Points are in model pixels; a and b share the first colour. */
        private void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int first, int second, int light, int overlay) {
            Vector3f[] q = {a, b, c, d};
            for (int side = 0; side < 2; side++)
                for (int i = 0; i < 4; i++) {
                    int k = side == 0 ? i : 3 - i;
                    buffer.addVertex(pose, q[k].x / 16, q[k].y / 16, q[k].z / 16).setColor(k < 2 ? first : second).setUv(0.5f, 0.5f)
                            .setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
                }
        }

        private void draw(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f[] m, int light, int overlay, boolean onlyGlow) {
            Vector3f a = new Vector3f(), n = new Vector3f();
            for (int t = 0; t < v.length; t += 3) {
                if (bone[t] == 8 || onlyGlow && !glow[t]) continue;
                for (int c = 0; c < 4; c++) {
                    int k = t + Math.min(c, 2);
                    float[] q = v[k];
                    m[bone[k]].transformPosition(q[0], q[1], q[2], a).div(16);
                    m[bone[k]].transformDirection(q[5], q[6], q[7], n);
                    buffer.addVertex(pose, a.x, a.y, a.z).setColor(-1).setUv(q[3], q[4]).setOverlay(overlay)
                            .setLight(light).setNormal(pose, n.x, n.y, n.z);
                }
            }
        }
    }
}
