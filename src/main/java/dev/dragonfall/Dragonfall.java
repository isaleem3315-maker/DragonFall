package dev.dragonfall;

import java.util.*;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;

public class Dragonfall implements ModInitializer {
    public static final String ID = "dragonfall";
    public static final Map<Species, EntityType<DragonEntity>> DRAGONS = new EnumMap<>(Species.class);
    private static final Map<Species, SimpleParticleType> GLOW = new EnumMap<>(Species.class);
    private static final List<Item> ITEMS = new ArrayList<>();

    public static java.util.function.Consumer<Float> shake = f -> {};
    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(ID, path); }
    public static SimpleParticleType glow(Species s) { return GLOW.get(s); }

    static Item item(String name, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        ITEMS.add(item);
        return item;
    }

    @Override public void onInitialize() {
        item("dragonbone", Item::new);
        item("dragon_blood", Item::new);
        for (Species s : Species.values()) {
            GLOW.put(s, Registry.register(BuiltInRegistries.PARTICLE_TYPE, id(s.id + "_glow"), FabricParticleTypes.simple(true)));
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(s.id + "_dragon"));
            EntityType<DragonEntity> type = EntityType.Builder.<DragonEntity>of((t, l) -> new DragonEntity(t, l, s), MobCategory.CREATURE)
                    .sized(1.6f * s.scale, 1.5f * s.scale).passengerAttachments(1.45f * s.scale).clientTrackingRange(10).build(key);
            Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
            FabricDefaultAttributeRegistry.register(type, DragonEntity.attributes(s));
            DRAGONS.put(s, type);
            item(s.id + "_scale", Item::new);
            item(s.id + "_dragon_egg", p -> new Item(p.stacksTo(1).fireResistant()));
            item(s.id + "_heart", p -> new Item(p.fireResistant()));
            item(s.id + "_dragon_spawn_egg", p -> new SpawnEggItem(p.spawnEgg(type)));
        }
        Content.init();
        Arena.init();
        Combat.init();
        Events.init();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.dragonfall"))
                .icon(() -> new ItemStack(ITEMS.get(1)))
                .displayItems((params, out) -> ITEMS.forEach(out::accept))
                .build());
    }
}
