package dev.dragonfall.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class DragonState extends LivingEntityRenderState {
    public float fly, sleep, perch, open, attack, glide, bank, pitch, phase, death;
    public int seed, tier = 3;
    public boolean skeleton;
    public int moveAnim;
    public float moveTime, moveWarn = 1;
}
