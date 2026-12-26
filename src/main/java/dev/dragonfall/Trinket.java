package dev.dragonfall;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Offhand: passive effect. Right click: a short stronger burst of it, on cooldown. */
public class Trinket extends Item {
    private final Holder<MobEffect> effect;
    public Trinket(Properties p, Holder<MobEffect> effect) { super(p); this.effect = effect; }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, EquipmentSlot slot) {
        if (slot == EquipmentSlot.OFFHAND && holder instanceof LivingEntity e && e.tickCount % 40 == 0) {
            e.addEffect(new MobEffectInstance(effect, 260, 0, true, false));
            level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY(0.5), e.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
        }
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
        player.getCooldowns().addCooldown(stack, 600);
        if (level instanceof ServerLevel l) {
            player.addEffect(new MobEffectInstance(effect, 200, 2));
            l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 40, 0.3, 0.6, 0.3, 0.3);
            l.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2f, 1f);
        }
        return InteractionResult.SUCCESS;
    }
}
