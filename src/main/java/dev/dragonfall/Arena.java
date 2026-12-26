package dev.dragonfall;

import java.util.function.Function;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

/** The knight's underground arena, the chart that leads to it and the altar that wakes him. */
public final class Arena {
    public static EntityType<KnightEntity> KNIGHT;
    private static final int RADIUS = 18, HEIGHT = 14, FLOOR = -30;

    private static final class Altar extends Block {
        Altar(BlockBehaviour.Properties p) { super(p); }
        @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level instanceof ServerLevel l)) return InteractionResult.SUCCESS;
            if (!l.getEntitiesOfClass(KnightEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(40), e -> e.isAlive()).isEmpty()) return InteractionResult.SUCCESS;
            KnightEntity k = KNIGHT.create(l, EntitySpawnReason.EVENT);
            if (k == null) return InteractionResult.SUCCESS;
            k.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() - 7.5);
            k.setPersistenceRequired();
            l.addFreshEntity(k);
            l.playSound(null, pos, SoundEvents.WITHER_SPAWN, k.getSoundSource(), 1.5f, 0.7f);
            return InteractionResult.SUCCESS;
        }
    }

    private static final class Chart extends Item {
        Chart(Item.Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel l)) return InteractionResult.SUCCESS;
            if (l.dimension() != Level.OVERWORLD) return InteractionResult.PASS;
            // one arena per world, placed from the seed so every chart agrees
            double angle = Math.floorMod(l.getSeed(), 360L) * Math.PI / 180;
            int x = (int) (Math.cos(angle) * 700), z = (int) (Math.sin(angle) * 700);
            build(l, x, z);
            int dx = x - player.getBlockX(), dz = z - player.getBlockZ();
            player.sendSystemMessage(Component.literal("The Crimson Arena: X " + x + ", Z " + z + " (" + (int) Math.sqrt((double) dx * dx + (double) dz * dz) + " blocks). Look for the red-lit ladder shaft."));
            return InteractionResult.SUCCESS;
        }
    }

    private static void build(ServerLevel l, int cx, int cz) {
        l.getChunk(cx >> 4, cz >> 4);
        BlockPos altar = new BlockPos(cx, FLOOR + 1, cz);
        if (l.getBlockState(altar).getBlock() instanceof Altar) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -RADIUS - 1; x <= RADIUS + 1; x++) for (int z = -RADIUS - 1; z <= RADIUS + 1; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > RADIUS + 1.5) continue;
            for (int y = 0; y <= HEIGHT; y++) {
                boolean shell = d > RADIUS || y == 0 || y == HEIGHT;
                BlockState s = shell ? (y == 0 && Math.abs(d - 9) < 0.6 ? Blocks.CRIMSON_NYLIUM : Blocks.DEEPSLATE_BRICKS).defaultBlockState() : Blocks.AIR.defaultBlockState();
                l.setBlock(p.set(cx + x, FLOOR + y, cz + z), s, 2);
            }
        }
        for (int i = 0; i < 8; i++) {
            int x = cx + (int) Math.round(Math.cos(i * Math.PI / 4) * 14), z = cz + (int) Math.round(Math.sin(i * Math.PI / 4) * 14);
            for (int y = 1; y < HEIGHT; y++) l.setBlock(p.set(x, FLOOR + y, z), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
            l.setBlock(p.set(x, FLOOR + 4, z), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
        }
        l.setBlock(altar, Content.block("crimson_altar"), 3);
        // ladder shaft up to the surface, near the edge
        int sz = cz + RADIUS - 2;
        l.getChunk(cx >> 4, sz >> 4);
        int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, sz);
        for (int y = FLOOR + 1; y <= top; y++) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                if (y > FLOOR + HEIGHT) l.setBlock(p.set(cx + x, y, sz + z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
            l.setBlock(p.set(cx, y, sz + 1), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
            l.setBlock(p.set(cx, y, sz), Blocks.LADDER.defaultBlockState(), 2);
        }
        for (int x : new int[]{-2, 2}) l.setBlock(p.set(cx + x, top, sz), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
    }

    static void init() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Dragonfall.id("crimson_knight"));
        KNIGHT = EntityType.Builder.<KnightEntity>of(KnightEntity::new, MobCategory.MONSTER).sized(2.2f, 4.2f).clientTrackingRange(12).build(key);
        Registry.register(BuiltInRegistries.ENTITY_TYPE, key, KNIGHT);
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(KNIGHT, KnightEntity.attributes());
        Dragonfall.item("crimson_knight_spawn_egg", p -> new SpawnEggItem(p.spawnEgg(KNIGHT)));
        Dragonfall.item("arena_chart", p -> new Chart(p.stacksTo(1)));
        Content.register("crimson_altar", p -> new Altar(p.strength(50f, 1200f).lightLevel(s -> 10)));

        // sneak-use a cartographer with 12 emeralds to buy the chart
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(entity instanceof Villager v) || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                    || !v.getVillagerData().profession().is(VillagerProfession.CARTOGRAPHER)) return InteractionResult.PASS;
            ItemStack held = player.getMainHandItem();
            if (!held.is(Items.EMERALD) || held.getCount() < 12) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                held.shrink(12);
                ItemStack chart = new ItemStack(Content.item("arena_chart"));
                if (!player.getInventory().add(chart)) player.drop(chart, false, net.minecraft.util.Prediction.SERVER_ONLY);
                level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_YES, v.getSoundSource(), 1f, 1f);
            }
            return InteractionResult.SUCCESS;
        });
    }
}
