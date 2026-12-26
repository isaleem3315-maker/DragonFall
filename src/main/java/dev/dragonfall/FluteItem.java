package dev.dragonfall;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Calls every dragon you own that is loaded nearby: they switch to follow, far ones glide in. */
public class FluteItem extends Item {
    public FluteItem(Properties p) { super(p); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
        player.getCooldowns().addCooldown(stack, 100);
        if (level instanceof ServerLevel l) {
            var mine = l.getEntitiesOfClass(DragonEntity.class, player.getBoundingBox().inflate(160), d -> d.isOwner(player) && !d.isVehicle());
            for (DragonEntity d : mine) d.call(player);
            l.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 3f, 0.6f);
            player.sendSystemMessage(Component.translatable("dragonfall.called", mine.size()));
        }
        return InteractionResult.SUCCESS;
    }
}
