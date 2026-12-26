package dev.dragonfall;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;

public final class Content {
    public static final Map<Creature.Kind, EntityType<Creature>> CREATURES = new EnumMap<>(Creature.Kind.class);
    public static Item JERKY, GLOW_DUST, DRAGON_MEAL, DRAGON_STAFF;
    private static final Map<String, Block> BLOCKS = new HashMap<>();

    public static net.minecraft.world.level.block.state.BlockState block(String name) { return BLOCKS.get(name).defaultBlockState(); }
    public static Item item(String name) { return BuiltInRegistries.ITEM.getValue(Dragonfall.id(name)); }

    static void init() {
        ToolMaterial mat = ToolMaterial.NETHERITE;
        weapon("dragonbone_sword", mat, 3, -2.4f, Weapon.Ability.DASH);
        weapon("ember_sword", mat, 4, -2.4f, Weapon.Ability.FIRE_RING);
        weapon("frost_spear", mat, 3, -2.6f, Weapon.Ability.FROST_LANCE);
        weapon("storm_daggers", mat, 0, -1.4f, Weapon.Ability.CHAIN);
        weapon("moss_hammer", mat, 8, -3.3f, Weapon.Ability.QUAKE);
        weapon("dragonbone_greatsword", mat, 6, -3.0f, Weapon.Ability.CLEAVE);
        Dragonfall.item("dragonbone_pickaxe", p -> new Item(p.pickaxe(mat, 1f, -2.8f)));
        Dragonfall.item("dragonbone_axe", p -> new Item(p.axe(mat, 5f, -3f)));
        Dragonfall.item("dragonbone_shovel", p -> new Item(p.shovel(mat, 1.5f, -3f)));
        Dragonfall.item("dragonbone_hoe", p -> new Item(p.hoe(mat, -4f, 0f)));
        weapon("sand_khopesh", mat, 4, -2.3f, Weapon.Ability.SANDSTORM);
        weapon("tide_trident", mat, 4, -2.7f, Weapon.Ability.TIDAL_WAVE);
        weapon("void_scythe", mat, 6, -3.0f, Weapon.Ability.VOID_PULL);
        for (String s : new String[]{"sword", "pickaxe", "axe"}) {
            if (s.equals("sword")) weapon("dragonsteel_sword", mat, 7, -2.4f, Weapon.Ability.CLEAVE);
            else if (s.equals("pickaxe")) Dragonfall.item("dragonsteel_pickaxe", p -> new Item(p.pickaxe(mat, 3f, -2.8f).fireResistant()));
            else Dragonfall.item("dragonsteel_axe", p -> new Item(p.fireResistant().axe(mat, 9f, -3f)));
        }
        Armor.register();

        for (String s : new String[]{"dragon_flesh", "dragon_skull", "dragonsteel_ingot", "sapphire", "silver_ingot", "jackal_pelt",
                "stalker_claw", "boar_tusk", "turtle_shell", "crystal_shard"}) Dragonfall.item(s, Item::new);
        food("cooked_dragon_flesh", 10, 1.0f);
        DRAGON_MEAL = Dragonfall.item("dragon_meal", Item::new);
        DRAGON_STAFF = Dragonfall.item("dragon_staff", p -> new Item(p.stacksTo(1)));
        Dragonfall.item("dragon_flute", p -> new FluteItem(p.stacksTo(1)));

        cube("dragonbone_block", 0, SoundType.BONE_BLOCK);
        cube("treasure_pile", 6, SoundType.METAL);
        cube("silver_ore", 0, SoundType.STONE);
        cube("sapphire_ore", 3, SoundType.STONE);
        cube("dragonsteel_block", 4, SoundType.METAL);
        for (Species s : Species.values()) cube(s.id + "_scale_block", 5, SoundType.STONE);
        register("incubator", p -> new IncubatorBlock(p.strength(2.5f).noOcclusion().sound(SoundType.STONE)
                .lightLevel(s -> s.getValue(IncubatorBlock.FUEL) > 0 ? 10 : 0)));

        for (String s : new String[]{"wolf_fang", "deer_antler", "ram_horn", "ox_hide"}) Dragonfall.item(s, Item::new);
        GLOW_DUST = Dragonfall.item("glow_dust", Item::new);
        Dragonfall.item("ember_ring", p -> new Trinket(p.stacksTo(1), MobEffects.STRENGTH));
        Dragonfall.item("frost_amulet", p -> new Trinket(p.stacksTo(1), MobEffects.RESISTANCE));
        Dragonfall.item("storm_charm", p -> new Trinket(p.stacksTo(1), MobEffects.SPEED));
        Dragonfall.item("moss_charm", p -> new Trinket(p.stacksTo(1), MobEffects.REGENERATION));
        Dragonfall.item("glow_pendant", p -> new Trinket(p.stacksTo(1), MobEffects.NIGHT_VISION));
        JERKY = food("dragon_jerky", 8, 0.9f);
        food("moss_stew", 7, 0.8f);
        food("fire_pepper", 3, 0.4f);

        plant("fire_flower", 9); plant("ice_crystal", 7); plant("purple_reed", 4); plant("glow_mushroom", 11);
        plant("sun_bloom", 6); plant("sea_lantern_kelp", 12); plant("void_bloom", 8);

        for (Creature.Kind k : Creature.Kind.values()) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Dragonfall.id(k.id));
            EntityType<Creature> type = EntityType.Builder.<Creature>of((t, l) -> new Creature(t, l, k),
                    k.hostile ? MobCategory.MONSTER : MobCategory.CREATURE).sized(k.width, k.height).build(key);
            Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
            FabricDefaultAttributeRegistry.register(type, Creature.attributes(k));
            SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> !level.getBlockState(pos.below()).isAir()
                            && (!k.hostile || level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL));
            CREATURES.put(k, type);
            Dragonfall.item(k.id + "_spawn_egg", p -> new SpawnEggItem(p.spawnEgg(type)));
        }
        for (EntityType<DragonEntity> type : Dragonfall.DRAGONS.values())
            SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> random.nextInt(3) == 0 && !level.getBlockState(pos.below()).isAir());

        PayloadTypeRegistry.serverboundPlay().register(Armor.Trigger.TYPE, Armor.Trigger.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Armor.Trigger.TYPE, (payload, context) -> Armor.activate(context.player()));
        PayloadTypeRegistry.serverboundPlay().register(Armor.Breath.TYPE, Armor.Breath.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Armor.Breath.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof DragonEntity d && d.isOwner(context.player())) d.riderBreath();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 40 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) Armor.passive(p);
        });
    }

    private static void weapon(String name, ToolMaterial m, float damage, float speed, Weapon.Ability a) {
        Dragonfall.item(name, p -> new Weapon(p.sword(m, damage, speed).fireResistant(), a));
    }

    private static Item food(String name, int nutrition, float saturation) {
        return Dragonfall.item(name, p -> new Item(p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build())));
    }

    static Block register(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Dragonfall.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(BlockBehaviour.Properties.of().setId(key)));
        BLOCKS.put(name, block);
        Dragonfall.item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    private static void cube(String name, int light, SoundType sound) {
        register(name, p -> new Block(p.strength(3f, 6f).sound(sound).lightLevel(s -> light)));
    }

    private static void plant(String name, int light) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Dragonfall.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, new Block(BlockBehaviour.Properties.of()
                .noCollision().noOcclusion().instabreak().sound(SoundType.GRASS).lightLevel(s -> light).setId(key)));
        Dragonfall.item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
    }
}
