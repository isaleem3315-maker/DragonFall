package dev.dragonfall.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.dragonfall.Dragonfall;
import dev.dragonfall.Species;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Skinned triangle mesh driven by the box model's bones, so the existing animations move the real model. */
public final class DragonMesh {
    private record Bone(String part, int parent, float x, float y, float z, float share) {}
    private final Bone[] bones;
    private final boolean[] glow;
    private final int[] lo, hi;
    private final float[][] v;     // x y z u v nx ny nz weight
    private final int[][] ids;     // two bone indices per vertex
    private final boolean serpent;
    private static final Map<String, DragonMesh> CACHE = new HashMap<>();

    public static DragonMesh skeleton(Species s) { return CACHE.computeIfAbsent("skeleton_" + s.id, DragonMesh::new); }

    public static DragonMesh of(Species s) {
        String name = (s == Species.MOSS || s == Species.VOID ? "serpent_" : "western_") + s.id;
        return CACHE.computeIfAbsent(name, DragonMesh::new);
    }

    private DragonMesh(String name) {
        serpent = name.startsWith("serpent");
        String path = "/assets/" + Dragonfall.id(name).getNamespace() + "/mesh/" + name + ".bin";
        try (var in = new DataInputStream(DragonMesh.class.getResourceAsStream(path))) {
            bones = new Bone[in.readInt()];
            for (int i = 0; i < bones.length; i++)
                bones[i] = new Bone(in.readUTF(), in.readInt(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
            int tris = in.readInt();
            glow = new boolean[tris]; lo = new int[tris]; hi = new int[tris]; v = new float[tris * 3][10]; ids = new int[tris * 3][2];
            for (int t = 0; t < tris; t++) {
                glow[t] = in.readBoolean(); lo[t] = in.readUnsignedByte(); hi[t] = in.readUnsignedByte();
                for (int k = t * 3; k < t * 3 + 3; k++) {
                    for (int j = 0; j < 8; j++) v[k][j] = in.readFloat();
                    ids[k][0] = in.readUnsignedByte(); ids[k][1] = in.readUnsignedByte();
                    v[k][8] = in.readFloat(); v[k][9] = in.readFloat();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + path, e);
        }
    }

    /** One matrix per bone from the model's current pose. Call after setupAnim. */
    public Matrix4f[] pose(Map<String, ModelPart> parts, Species species, DragonState s) {
        float fly = Mth.clamp(s.fly, 0, 1), ground = 1 - fly, sleep = s.sleep;
        float n = species.neckPitch * ground;
        float wingShare = Mth.clamp(Math.max(fly, Math.max(s.open * 0.8f, s.death)) + sleep * 0.7f + 0.08f, 0, 1);
        Matrix4f[] out = new Matrix4f[bones.length];
        for (int i = 0; i < bones.length; i++) {
            Bone b = bones[i];
            Matrix4f m = b.parent < 0 ? new Matrix4f() : new Matrix4f(out[b.parent]);
            ModelPart p = parts.get(b.part);
            PartPose r = p.getInitialPose();
            float x = p.xRot, y = p.yRot;
            // the mesh is already sculpted in its standing pose, so remove the box model's standing offsets
            switch (b.part) {
                case "neck" -> x -= n;
                case "neck2" -> x -= n * 0.4f;
                case "neck3" -> x += n * 0.35f;
                case "head" -> x += n;
                case "tail0" -> x += 0.3f * ground * (1 - sleep);
                case "tail1", "tail2" -> x -= 0.05f * ground * (1 - sleep);
                case "tail3", "tail4" -> x -= 0.14f * ground * (1 - sleep);
                default -> {}
            }
            Quaternionf now = new Quaternionf().rotationZYX(p.zRot, y, x);
            Quaternionf rest = new Quaternionf().rotationZYX(r.zRot(), r.yRot(), r.xRot());
            float share = b.share;
            if (b.part.startsWith("wing")) share = wingShare;
            else if (b.part.startsWith("mid") || b.part.startsWith("tip")) share = wingShare * (1 - sleep * 0.4f);
            Quaternionf delta = new Quaternionf().slerp(now.mul(rest.conjugate()), share);
            if (serpent && (b.part.startsWith("tail") || b.part.startsWith("neck"))) {
                // a slow travelling wave down the whole body
                float wave = s.ageInTicks * (0.09f + fly * 0.12f) - i * 0.7f;
                float amp = (b.part.startsWith("tail") ? 0.07f : 0.025f) * (1 - sleep) * (1 - s.death);
                delta.rotateY(Mth.sin(wave) * amp).rotateX(Mth.cos(wave) * amp * (0.3f + fly));
            }
            float t = s.ageInTicks, walk = s.walkAnimationPos * 0.5f, moving = Math.min(s.walkAnimationSpeed, 1) * ground;
            float alive = (1 - s.death) * (1 - sleep), beat = fly * (1 - s.glide * 0.85f);
            // wing tips trail the stroke and shiver on a roar; heavier kinds beat shallower
            float power = switch (species) { case STORM -> 1.3f; case SAND -> 0.7f; case EMBER -> 1.1f; default -> 1; };
            if (b.part.startsWith("mid") || b.part.startsWith("tip")) {
                float side = b.part.endsWith("L") ? 1 : -1, lag = b.part.startsWith("tip") ? 2.2f : 1.1f;
                delta.rotateZ(side * power * (Mth.sin(s.phase - lag) * 0.18f * beat + Mth.sin(t * 2.2f) * 0.04f * s.open));
            }
            // weight shift while walking, chest rise while resting
            float bob = b.part.equals("body") ? -Math.abs(Mth.sin(walk)) * 1.6f * moving + Mth.sin(t * 0.06f) * 0.5f * (1 - fly) : 0;
            if (b.part.equals("body")) delta.rotateZ(Mth.sin(walk) * 0.035f * moving);
            // tail tip flicks now and then
            if (b.part.equals("tail4")) delta.rotateY(Mth.sin(t * 0.9f) * 0.3f * Math.max(0, Mth.sin(t * 0.021f + s.seed) - 0.85f) * 6 * alive);
            // eastern dragons paddle the air
            if (serpent && b.part.startsWith("leg")) delta.rotateX(Mth.sin(t * 0.2f + i * 1.7f) * 0.35f * fly);
            if (s.moveAnim != 0 && s.death == 0) {
                // wind up slowly, snap on the hit, then ease back
                float since = s.moveTime - s.moveWarn;
                float snap = s.moveWarn - 4, q = Mth.clamp((s.moveTime - snap) / 5, 0, 1), o = q - 1;
                float ready = Mth.clamp(s.moveTime / (snap * 0.8f), 0, 1);
                float wind = s.moveTime < snap ? ready * ready * (3 - 2 * ready) : Math.max(0, 1 - q * 1.6f);
                float fade = Mth.clamp((since - 1) / 12, 0, 1); // overshoot on the blow, then settle
                float hit = s.moveTime < snap ? 0 : since < 1 ? 1 + 2.4f * o * o * o + 1.4f * o * o : 1 - fade * fade * (3 - 2 * fade);
                String part = b.part;
                boolean neck = part.startsWith("neck"), body = part.equals("body"), head = part.equals("head"), jaw = part.equals("jaw");
                boolean front = part.equals("leg0") || part.equals("leg1");
                switch (s.moveAnim) {
                    case 1 -> { if (neck) delta.rotateX(-0.3f * wind + 0.28f * hit); if (jaw) delta.rotateX(0.8f * wind); }
                    case 2 -> { if (body) delta.rotateX(-0.45f * wind + 0.12f * hit); if (front) delta.rotateX(-0.9f * wind + 0.3f * hit); if (neck) delta.rotateX(0.1f * hit); }
                    case 3 -> { if (body) { delta.rotateX(0.2f * hit); bob += 3 * wind - 2 * hit; } if (neck) delta.rotateX(0.2f * wind - 0.15f * hit); if (jaw) delta.rotateX(0.7f * hit); if (part.startsWith("wing")) delta.rotateX(-0.5f * wind); }
                    case 4 -> { if (part.equals("leg0")) delta.rotateX(-1.4f * wind + 0.7f * hit); if (body) delta.rotateY(0.2f * wind - 0.25f * hit); }
                    case 5 -> { if (body) delta.rotateY(0.6f * wind - 0.9f * hit); if (part.startsWith("tail")) delta.rotateY(-0.3f * wind + 0.55f * hit); }
                    case 6 -> { if (neck) delta.rotateX(-0.22f * Math.max(wind, hit)); if (head) delta.rotateX(-0.3f * wind); if (jaw) delta.rotateX(Math.max(wind, hit)); if (part.startsWith("wing")) delta.rotateX(-0.4f * wind); }
                    default -> { if (neck) delta.rotateX(-0.25f * wind + 0.2f * hit); if (jaw) delta.rotateX(0.9f * Math.max(wind * 0.5f, hit)); }
                }
            }
            m.translate(b.x + p.x - r.x(), b.y + p.y - r.y() + bob, b.z + p.z - r.z()).rotate(delta).translate(-b.x, -b.y, -b.z);
            // each tier has its own silhouette: hatchlings are all head, ancients are all wing and horn
            int tier = s.tier;
            if (b.part.equals("head")) scaleAbout(m, b, new float[]{1.6f, 1.35f, 1, 1.05f, 1.12f}[tier - 1]);
            if (b.part.startsWith("wing")) scaleAbout(m, b, new float[]{0.45f, 0.7f, 1, 1.12f, 1.3f}[tier - 1]);
            out[i] = m;
        }
        return out;
    }

    private static void scaleAbout(Matrix4f m, Bone b, float k) {
        m.translate(b.x, b.y, b.z).scale(k).translate(-b.x, -b.y, -b.z);
    }

    /** Draws either the whole body or only the glowing eye triangles. Coordinates are in model pixels. */
    public void draw(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f[] m, int light, int overlay, boolean eyesOnly, float time, float ripple, int tier) {
        // hatchlings are pale, elders weathered, ancients dark
        int color = eyesOnly ? -1 : new int[]{-1, -1, -1, 0xFFD6CCD2, 0xFFAA9CB4}[tier - 1];
        Vector3f a = new Vector3f(), b = new Vector3f(), nrm = new Vector3f();
        for (int t = 0; t < glow.length; t++) {
            if (eyesOnly && !glow[t] || tier < lo[t] || tier > hi[t]) continue;
            // entity buffers take quads, so the last corner is repeated
            for (int c = 0; c < 4; c++) {
                int k = t * 3 + Math.min(c, 2);
                float[] q = v[k];
                Matrix4f m0 = m[ids[k][0]], m1 = m[ids[k][1]];
                m0.transformPosition(q[0], q[1], q[2], a);
                m1.transformPosition(q[0], q[1], q[2], b);
                a.lerp(b, q[8]);
                // membranes, whiskers and tail plumes flutter behind the motion
                if (q[9] > 0) a.y += Mth.sin(time * 0.45f - q[9] * 4 + q[2] * 0.12f) * q[9] * ripple;
                a.div(16);
                m0.transformDirection(q[5], q[6], q[7], nrm);
                buffer.addVertex(pose, a.x, a.y, a.z).setColor(color).setUv(q[3], q[4]).setOverlay(overlay)
                        .setLight(light).setNormal(pose, nrm.x, nrm.y, nrm.z);
            }
        }
    }

    public static Map<String, ModelPart> parts(ModelPart root) {
        Map<String, ModelPart> map = new HashMap<>();
        ModelPart body = root.getChild("body"), neck = body.getChild("neck"), n2 = neck.getChild("neck2"), n3 = n2.getChild("neck3");
        ModelPart head = n3.getChild("head");
        map.put("body", body); map.put("neck", neck); map.put("neck2", n2); map.put("neck3", n3);
        map.put("head", head); map.put("jaw", head.getChild("jaw"));
        ModelPart tail = body;
        for (int i = 0; i < 5; i++) map.put("tail" + i, tail = tail.getChild("tail" + i));
        for (String side : new String[]{"L", "R"}) {
            ModelPart wing = body.getChild("wing" + side), mid = wing.getChild("mid");
            map.put("wing" + side, wing); map.put("mid" + side, mid); map.put("tip" + side, mid.getChild("tip"));
        }
        for (int i = 0; i < 4; i++) {
            ModelPart leg = body.getChild("leg" + i), shin = leg.getChild("shin");
            map.put("leg" + i, leg); map.put("shin" + i, shin); map.put("foot" + i, shin.getChild("foot"));
        }
        return map;
    }
}
