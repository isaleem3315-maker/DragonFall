package dev.dragonfall.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.dragonfall.Creature;
import dev.dragonfall.Dragonfall;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Skinned mesh for the Frost Stag and Wild Wolf. Bones: body, four legs, head, tail. */
public class BeastRenderer extends CreatureRenderer {
    private final Identifier[] textures = new Identifier[4];

    public BeastRenderer(EntityRendererProvider.Context context, Creature.Kind kind) {
        super(context, kind);
        String[] suffix = {"", "_frost", "_ember", "_moss"};
        for (int i = 0; i < 4; i++) textures[i] = Dragonfall.id("textures/entity/beast/" + kind.id + suffix[i] + ".png");
        getModel().root().visible = false;
        addLayer(new Body(this, kind));
    }

    @Override public Identifier getTextureLocation(CreatureState state) { return textures[state.variant]; }

    @Override public void extractRenderState(Creature e, CreatureState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.variant = e.variant();
    }

    private class Body extends RenderLayer<CreatureState, CreatureModel> {
        private final boolean stag;
        private final float size;
        private final float[][] pivot = new float[7][3];
        private final float[][] v;
        private final int[] bone;

        Body(RenderLayerParent<CreatureState, CreatureModel> parent, Creature.Kind kind) {
            super(parent);
            stag = kind == Creature.Kind.FROST_STAG || kind == Creature.Kind.MEADOW_ELK;
            String mesh = switch (kind) { case MEADOW_ELK -> "frost_stag"; case DUSK_HARE -> "moon_hare"; case DIRE_WOLF -> "wild_wolf";
                case BRISTLEBACK -> "mire_boar"; case MAGMA_LIZARD -> "crag_lizard"; default -> kind.id; };
            size = switch (kind) { case MEADOW_ELK -> 0.9f; case DUSK_HARE -> 0.85f; case DIRE_WOLF -> 1.35f; case BRISTLEBACK -> 1.3f; case MAGMA_LIZARD -> 1.2f; default -> 1f; };
            String path = "/assets/dragonfall/mesh/" + mesh + ".bin";
            try (var in = new DataInputStream(BeastRenderer.class.getResourceAsStream(path))) {
                for (float[] p : pivot) for (int j = 0; j < 3; j++) p[j] = in.readFloat();
                int n = in.readInt() * 3;
                v = new float[n][9];
                bone = new int[n];
                for (int k = 0; k < n; k++) {
                    for (int j = 0; j < 8; j++) v[k][j] = in.readFloat();
                    bone[k] = in.readUnsignedByte();
                    v[k][8] = in.readFloat();
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not read " + path, e);
            }
        }

        private Matrix4f about(Matrix4f base, int i, float x, float y) {
            float[] p = pivot[i];
            return new Matrix4f(base).translate(p[0], p[1], p[2]).rotateY(y).rotateX(x).translate(-p[0], -p[1], -p[2]);
        }

        @Override public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, CreatureState s, float yRot, float xRot) {
            if (s.isInvisible) return;
            float t = s.ageInTicks + s.seed * 7, walk = s.walkAnimationPos * (stag ? 0.55f : 0.75f);
            float amount = Math.min(s.walkAnimationSpeed, 1);
            float strike = Mth.sin(s.attack * Mth.PI);
            // body: breathing, a bounce in step, and a forward lunge on attacks
            Matrix4f body = new Matrix4f().translate(0, Mth.sin(t * 0.08f) * 0.25f - Math.abs(Mth.sin(walk)) * amount * 1.2f,
                    -strike * (stag ? 4 : 6));
            Matrix4f[] m = new Matrix4f[7];
            m[0] = body;
            float swing = Mth.sin(walk) * amount * (stag ? 0.6f : 0.8f);
            for (int i = 1; i <= 4; i++) m[i] = about(new Matrix4f(), i, i == 1 || i == 4 ? swing : -swing, 0);
            // positive x rotation lowers the head: stags graze and gore, wolves snap upward
            float head = s.graze * (1.1f + Mth.sin(t * 0.4f) * 0.08f) + strike * (stag ? 0.8f : -0.35f)
                    + Mth.sin(t * 0.05f) * 0.04f + Mth.clamp(xRot * Mth.DEG_TO_RAD, -0.5f, 0.5f) * (1 - s.graze);
            m[5] = about(body, 5, head, Mth.clamp(yRot * Mth.DEG_TO_RAD, -0.7f, 0.7f) * (1 - s.graze));
            m[6] = about(body, 6, Mth.sin(t * 0.07f) * 0.08f + amount * 0.3f, Mth.sin(t * (stag ? 0.12f : 0.22f)) * 0.25f);
            int overlay = LivingEntityRenderer.getOverlayCoords(s, 0);
            nodes.submitCustomGeometry(pose, getModel().renderType(textures[s.variant]), (p, buffer) -> draw(p, buffer, m, light, overlay));
        }

        private void draw(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f[] m, int light, int overlay) {
            Vector3f a = new Vector3f(), b = new Vector3f(), n = new Vector3f();
            for (int t = 0; t < v.length; t += 3) {
                // entity buffers take quads, so the last corner is repeated
                for (int c = 0; c < 4; c++) {
                    int k = t + Math.min(c, 2);
                    float[] q = v[k];
                    m[0].transformPosition(q[0], q[1], q[2], a);
                    m[bone[k]].transformPosition(q[0], q[1], q[2], b);
                    a.lerp(b, q[8]).mul(size).add(0, 24 * (1 - size), 0).div(16); // scaled about the feet
                    m[bone[k]].transformDirection(q[5], q[6], q[7], n);
                    buffer.addVertex(pose, a.x, a.y, a.z).setColor(-1).setUv(q[3], q[4]).setOverlay(overlay)
                            .setLight(light).setNormal(pose, n.x, n.y, n.z);
                }
            }
        }
    }
}
