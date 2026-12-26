package dev.dragonfall.client;

import dev.dragonfall.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

public class DragonfallClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ClientFx.register();
        CombatClient.register();
        BossHud.register();
        EntityRendererRegistry.register(Arena.KNIGHT, KnightRenderer::new);
        ArmorModels.register();
        for (dev.dragonfall.Creature.Kind k : dev.dragonfall.Creature.Kind.values())
            EntityRendererRegistry.register(Content.CREATURES.get(k), context -> k == dev.dragonfall.Creature.Kind.FROST_STAG || k.ordinal() >= dev.dragonfall.Creature.Kind.WILD_WOLF.ordinal()
                    ? new BeastRenderer(context, k) : new CreatureRenderer(context, k));
        for (Species s : Species.values()) {
            ModelLayerRegistry.registerModelLayer(DragonRenderer.layer(s), () -> DragonModel.create(s));
            EntityRendererRegistry.register(Dragonfall.DRAGONS.get(s), context -> new DragonRenderer(context, s));
            int from = switch (s) { case EMBER -> 0xFFF2A0; case FROST -> 0xFFFFFF; case STORM -> 0xFFFFFF; case MOSS -> 0xE8FF7A; case SAND -> 0xFFF4C8; case TIDE -> 0xC8FFF4; case VOID -> 0xFF9CF8; };
            int to = switch (s) { case EMBER -> 0xD01800; case FROST -> 0x2A8CFF; case STORM -> 0x8A2BFF; case MOSS -> 0x1F7A2E; case SAND -> 0xB9822A; case TIDE -> 0x0E6E8C; case VOID -> 0x3A0670; };
            ParticleProviderRegistry.getInstance().register(Dragonfall.glow(s), sprites ->
                    (type, level, x, y, z, vx, vy, vz, random) -> new GlowParticle(level, x, y, z, vx, vy, vz, sprites, from, to));
        }
    }
}
