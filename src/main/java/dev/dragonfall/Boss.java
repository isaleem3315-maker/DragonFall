package dev.dragonfall;

import net.minecraft.world.entity.player.Player;

/** Anything with a posture bar and attack indicators. */
public interface Boss {
    int MAX_POSTURE = 100, PARRY_POSTURE = 22, STUN_TICKS = 80;
    void parriedBy(Player p);
    /** 0 nothing, 1 green (parry), 2 red (dash). */
    int glow();
    float posture();
}
