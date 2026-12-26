package dev.dragonfall.client;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.Mth;

/** Full-bright particle that shifts from one colour to another while growing then fading. */
public class GlowParticle extends SingleQuadParticle {
    private final int from, to;
    private final float size;

    GlowParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, FabricSpriteSet sprites, int from, int to) {
        super(level, x, y, z, vx, vy, vz, sprites.get(level.getRandom()));
        this.xd = vx; this.yd = vy; this.zd = vz;
        this.from = from; this.to = to;
        this.friction = 0.93f;
        this.hasPhysics = false;
        this.lifetime = 12 + level.getRandom().nextInt(14);
        this.size = 0.15f + level.getRandom().nextFloat() * 0.2f;
        update();
    }

    private void update() {
        float t = (float) age / lifetime;
        setColor(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255) / 255f, Mth.lerp(t, from >> 8 & 255, to >> 8 & 255) / 255f, Mth.lerp(t, from & 255, to & 255) / 255f);
        setAlpha(1 - t * t);
        quadSize = size * (0.6f + Mth.sin(t * Mth.PI));
    }

    @Override public void tick() { super.tick(); update(); }
    @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    public int getLightCoords(float partial) { return 0xF000F0; }
}
