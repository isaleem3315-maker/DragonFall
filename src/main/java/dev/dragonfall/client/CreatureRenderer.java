package dev.dragonfall.client;

import dev.dragonfall.Creature;
import dev.dragonfall.Dragonfall;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class CreatureRenderer extends MobRenderer<Creature, CreatureState, CreatureModel> {
    private final Identifier texture;

    public CreatureRenderer(EntityRendererProvider.Context context, Creature.Kind kind) {
        super(context, new CreatureModel(kind), kind == Creature.Kind.GLOW_MOTH ? 0.2f : 0.6f);
        texture = Dragonfall.id("textures/entity/" + kind.id + ".png");
    }

    @Override public CreatureState createRenderState() { return new CreatureState(); }
    @Override public Identifier getTextureLocation(CreatureState state) { return texture; }

    @Override public void extractRenderState(Creature e, CreatureState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.graze = Mth.lerp(partial, e.grazeO, e.graze);
        s.sitting = e.isSitting();
        s.seed = e.getId() % 17;
        s.attack = e.strike(partial);
    }
}
