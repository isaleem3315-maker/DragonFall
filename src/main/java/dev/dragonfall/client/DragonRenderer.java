package dev.dragonfall.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.dragonfall.*;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class DragonRenderer extends MobRenderer<DragonEntity, DragonState, DragonModel> {
    private final Species species;
    private final Identifier texture;

    public static ModelLayerLocation layer(Species s) { return new ModelLayerLocation(Dragonfall.id(s.id + "_dragon"), "main"); }

    public DragonRenderer(EntityRendererProvider.Context context, Species species) {
        super(context, new DragonModel(context.bakeLayer(layer(species)), species), 1.0f * species.scale);
        this.species = species;
        this.texture = Dragonfall.id("textures/entity/" + species.id + ".png");
        getModel().root().visible = false; // the boxes only carry the animation
        addLayer(new MeshLayer(this, species, texture, Dragonfall.id("textures/entity/" + species.id + "_glow.png")));
    }

    private static class MeshLayer extends RenderLayer<DragonState, DragonModel> {
        private final Species species;
        private final Identifier texture;
        private final RenderType eyes;
        private final DragonMesh mesh;
        private final Map<String, ModelPart> parts;

        MeshLayer(RenderLayerParent<DragonState, DragonModel> parent, Species species, Identifier texture, Identifier glow) {
            super(parent);
            this.species = species; this.texture = texture; this.eyes = RenderTypes.eyes(glow);
            this.mesh = DragonMesh.of(species);
            this.parts = DragonMesh.parts(parent.getModel().root());
        }

        @Override public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, DragonState state, float yRot, float xRot) {
            if (state.isInvisible) return;
            getParentModel().setupAnim(state);
            DragonMesh body = state.skeleton ? DragonMesh.skeleton(species) : mesh;
            Matrix4f[] bones = body.pose(parts, species, state);
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
            float time = state.ageInTicks, ripple = (0.6f + state.fly * 1.8f) * (1 - state.death);
            nodes.submitCustomGeometry(pose, getParentModel().renderType(state.skeleton ? Dragonfall.id("textures/entity/skeleton.png") : texture),
                    (p, buffer) -> body.draw(p, buffer, bones, light, overlay, false, time, ripple, state.tier));
            if (!state.skeleton && state.death < 1) nodes.submitCustomGeometry(pose, eyes, (p, buffer) -> body.draw(p, buffer, bones, 0xF000F0, overlay, true, time, ripple, state.tier));
        }
    }

    @Override protected float getFlipDegrees() { return 0; } // the model plays its own death collapse

    @Override public DragonState createRenderState() { return new DragonState(); }
    @Override public Identifier getTextureLocation(DragonState state) { return texture; }
    @Override protected void scale(DragonState state, PoseStack pose) { pose.scale(species.scale, species.scale, species.scale); }

    @Override public void extractRenderState(DragonEntity e, DragonState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.fly = Mth.lerp(partial, e.flyO, e.fly);
        s.sleep = Mth.lerp(partial, e.sleepO, e.sleep);
        s.perch = Mth.lerp(partial, e.perchO, e.perch);
        s.open = Mth.lerp(partial, e.openO, e.open);
        s.glide = Mth.lerp(partial, e.glideO, e.glide);
        s.bank = Mth.lerp(partial, e.bankO, e.bank);
        s.pitch = Mth.lerp(partial, e.pitchO, e.pitch);
        s.phase = Mth.lerp(partial, e.phaseO, e.phase);
        s.death = e.isCorpse() ? Math.min(1, (e.corpseTicks + partial) / 30f) : 0;
        s.tier = e.stage();
        s.skeleton = e.isSkeleton();
        s.seed = e.getId() % 17;
        s.attack = e.bite(partial);
        var m = e.move();
        s.moveAnim = m == null ? 0 : m.anim();
        s.moveWarn = m == null ? 1 : m.warn();
        s.moveTime = e.moveTime(partial);
    }
}
