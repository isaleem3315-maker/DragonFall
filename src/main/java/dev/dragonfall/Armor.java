package dev.dragonfall;

import java.util.*;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.*;

public final class Armor {
    public enum Set {
        DRAGONBONE("dragonbone", 25, 3, 6, 8, 3, 2f), ASHEN("ashen", 40, 3, 6, 8, 3, 3f), FROST("frost", 40, 3, 6, 8, 3, 3f),
        STORM("storm", 34, 3, 6, 7, 3, 2.5f), MOSS("moss", 44, 3, 6, 8, 3, 3.5f),
        SAND("sand", 38, 3, 6, 8, 3, 3f), TIDE("tide", 40, 3, 6, 8, 3, 3f), VOID("void", 46, 3, 6, 8, 3, 3.5f),
        DRAGONSTEEL("dragonsteel", 60, 4, 7, 9, 4, 4f);
        public final String id; final int durability, boots, legs, chest, helmet; final float tough;
        public final List<Item> items = new ArrayList<>();
        Set(String id, int durability, int boots, int legs, int chest, int helmet, float tough) {
            this.id = id; this.durability = durability; this.boots = boots; this.legs = legs; this.chest = chest; this.helmet = helmet; this.tough = tough;
        }
    }

    static void register() {
        for (Set s : Set.values()) {
            ArmorMaterial m = new ArmorMaterial(s.durability, Map.of(ArmorType.BOOTS, s.boots, ArmorType.LEGGINGS, s.legs,
                    ArmorType.CHESTPLATE, s.chest, ArmorType.HELMET, s.helmet, ArmorType.BODY, 11), 18, SoundEvents.ARMOR_EQUIP_NETHERITE,
                    s.tough, 0.1f, TagKey.create(Registries.ITEM, Dragonfall.id("repairs_" + s.id)),
                    ResourceKey.create(EquipmentAssets.ROOT_ID, Dragonfall.id(s.id)));
            String[] names = {"helmet", "plate", "leggings", "boots"};
            ArmorType[] types = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
            for (int i = 0; i < 4; i++) {
                ArmorType t = types[i];
                s.items.add(Dragonfall.item(s.id + "_" + names[i], p -> new Item(p.humanoidArmor(m, t).fireResistant())));
            }
        }
    }

    public static Set worn(Player p) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        next: for (Set s : Set.values()) {
            for (int i = 0; i < 4; i++) if (!p.getItemBySlot(slots[i]).is(s.items.get(i))) continue next;
            return s;
        }
        return null;
    }

    static void passive(ServerPlayer p) {
        Set s = worn(p);
        if (s == null) return;
        var effect = switch (s) {
            case DRAGONBONE -> MobEffects.STRENGTH; case ASHEN -> MobEffects.FIRE_RESISTANCE; case FROST -> MobEffects.RESISTANCE;
            case STORM -> MobEffects.SPEED; case MOSS -> MobEffects.REGENERATION;
            case SAND -> MobEffects.HASTE; case TIDE -> MobEffects.WATER_BREATHING; case VOID -> MobEffects.NIGHT_VISION;
            case DRAGONSTEEL -> MobEffects.RESISTANCE;
        };
        p.addEffect(new MobEffectInstance(effect, s == Set.VOID ? 260 : 60, 0, true, false));
    }

    static void activate(ServerPlayer p) {
        Set s = worn(p);
        if (s == null || !(p.level() instanceof ServerLevel l)) return;
        var chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (p.getCooldowns().isOnCooldown(chest)) return;
        p.getCooldowns().addCooldown(chest, 500);
        ParticleOptions fx = switch (s) {
            case ASHEN -> Dragonfall.glow(Species.EMBER); case FROST -> Dragonfall.glow(Species.FROST);
            case STORM -> Dragonfall.glow(Species.STORM); case MOSS -> Dragonfall.glow(Species.MOSS);
            case SAND -> Dragonfall.glow(Species.SAND); case TIDE -> Dragonfall.glow(Species.TIDE); case VOID -> Dragonfall.glow(Species.VOID); default -> ParticleTypes.END_ROD;
        };
        for (int i = 0; i < 80; i++) {
            double a = i * 0.4, y = i / 40.0;
            l.sendParticles(fx, p.getX() + Math.cos(a) * 1.2, p.getY() + y, p.getZ() + Math.sin(a) * 1.2, 1, 0, 0, 0, 0.02);
        }
        switch (s) {
            case STORM -> Weapon.launch(p, p.getLookAngle().x * 2, 1.1, p.getLookAngle().z * 2);
            case MOSS -> p.heal(10);
            case VOID -> Weapon.launch(p, p.getLookAngle().x * 2.4, p.getLookAngle().y * 1.5 + 0.4, p.getLookAngle().z * 2.4);
            case TIDE -> p.clearFire();
            case FROST -> p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 3));
            default -> { }
        }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), e -> Weapon.foe(p, e))) {
            if (s == Set.ASHEN) { e.igniteForSeconds(6); e.hurtServer(l, l.damageSources().playerAttack(p), 8); }
            if (s == Set.FROST) e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 4));
            if (s == Set.SAND) e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
            if (s == Set.DRAGONBONE || s == Set.TIDE || s == Set.DRAGONSTEEL) e.knockback(1.8, p.getX() - e.getX(), p.getZ() - e.getZ(), l.damageSources().playerAttack(p), 0.0f);
        }
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7f, 1.6f);
    }

    public record Breath() implements CustomPacketPayload {
        public static final Breath INSTANCE = new Breath();
        public static final CustomPacketPayload.Type<Breath> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("dragon_breath"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Breath> CODEC = StreamCodec.unit(INSTANCE);
        @Override public CustomPacketPayload.Type<Breath> type() { return TYPE; }
    }

    public record Trigger() implements CustomPacketPayload {
        public static final Trigger INSTANCE = new Trigger();
        public static final CustomPacketPayload.Type<Trigger> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("armor_ability"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Trigger> CODEC = StreamCodec.unit(INSTANCE);
        @Override public CustomPacketPayload.Type<Trigger> type() { return TYPE; }
    }
}
