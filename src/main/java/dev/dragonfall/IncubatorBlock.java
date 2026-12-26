package dev.dragonfall;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Put in an egg, feed it the matching fuel, wait, then right-click to hatch.
 * Everything lives in the block state, so it survives reloads without a block entity.
 */
public class IncubatorBlock extends Block {
    public static final IntegerProperty EGG = IntegerProperty.create("egg", 0, Species.values().length);
    public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 10);
    public static final IntegerProperty PROGRESS = IntegerProperty.create("progress", 0, 10);
    private static final int STEP = 720; // ten steps = 6 minutes, like an Ice and Fire egg

    public IncubatorBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(EGG, 0).setValue(FUEL, 0).setValue(PROGRESS, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(EGG, FUEL, PROGRESS); }

    private static Species species(BlockState s) { return Species.values()[s.getValue(EGG) - 1]; }

    private static boolean isFuel(ItemStack stack, Species s) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(s.fuel);
    }

    @Override public InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(EGG) == 0) {
            for (Species s : Species.values()) if (stack.is(Content.item(s.id + "_dragon_egg"))) {
                if (!level.isClientSide()) {
                    stack.consume(1, player);
                    level.setBlock(pos, state.setValue(EGG, s.ordinal() + 1).setValue(PROGRESS, 0), 3);
                    level.scheduleTick(pos, this, STEP);
                    sound(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f);
                    player.sendSystemMessage(Component.translatable("dragonfall.needs_fuel", Component.translatable("block." + s.fuel.replace(':', '.'))));
                }
                return InteractionResult.SUCCESS;
            }
        } else if (isFuel(stack, species(state))) {
            if (!level.isClientSide() && state.getValue(FUEL) < 9) {
                stack.consume(1, player);
                level.setBlock(pos, state.setValue(FUEL, Math.min(10, state.getValue(FUEL) + 2)), 3);
                level.scheduleTick(pos, this, STEP);
                sound(level, pos, SoundEvents.BLAZE_SHOOT, 1.6f);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(EGG) == 0) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel l)) return InteractionResult.SUCCESS;
        Species s = species(state);
        if (state.getValue(PROGRESS) < 10) {
            player.sendSystemMessage(Component.translatable("dragonfall.incubating", state.getValue(PROGRESS) * 10, state.getValue(FUEL)));
            l.scheduleTick(pos, this, STEP);
        } else {
            DragonEntity dragon = Dragonfall.DRAGONS.get(s).spawn(l, pos.above(), EntitySpawnReason.SPAWN_ITEM_USE);
            if (dragon == null) return InteractionResult.FAIL;
            dragon.hatch(player);
            level.setBlock(pos, state.setValue(EGG, 0).setValue(PROGRESS, 0), 3);
            l.sendParticles(Dragonfall.glow(s), pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 60, 0.3, 0.3, 0.3, 0.15);
            l.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 15, 0.3, 0.2, 0.3, 0.05);
            sound(level, pos, SoundEvents.TURTLE_EGG_HATCH, 0.8f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int progress = state.getValue(PROGRESS), fuel = state.getValue(FUEL);
        if (state.getValue(EGG) == 0 || progress >= 10 || fuel == 0) return; // paused until fed or clicked
        level.setBlock(pos, state.setValue(PROGRESS, progress + 1).setValue(FUEL, fuel - 1), 3);
        sound(level, pos, SoundEvents.TURTLE_EGG_CRACK, progress >= 7 ? 1.2f : 0.7f);
        level.scheduleTick(pos, this, STEP);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (state.getValue(EGG) == 0) return;
        Species s = species(state);
        int n = state.getValue(FUEL) == 0 ? 0 : 1 + state.getValue(PROGRESS) / 4;
        for (int i = 0; i < n; i++)
            level.addParticle(Dragonfall.glow(s), pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 0.5 + r.nextDouble() * 0.5,
                    pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.02, 0);
        if (state.getValue(PROGRESS) == 10) level.addParticle(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 0, 0.05, 0);
    }

    private static void sound(Level level, BlockPos pos, SoundEvent e, float pitch) {
        level.playSound(null, pos, e, SoundSource.BLOCKS, 1f, pitch);
    }
}
