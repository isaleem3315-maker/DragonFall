package dev.dragonfall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Parry and dash. Also adds the new beasts to Overworld spawns. */
public final class Combat {
    public static final int WINDOW = 8, PARRY_COOLDOWN = 14, DASH_IFRAMES = 8, DASH_COOLDOWN = 20;
    private static final Map<UUID, Long> PARRY = new HashMap<>(), DASH = new HashMap<>();

    /** Set while a red (dodge only) attack deals its damage. */
    public static boolean unparryable;

    public record Attack(int slot) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Attack> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("mount_attack"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Attack> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Attack::slot, Attack::new);
        @Override public CustomPacketPayload.Type<Attack> type() { return TYPE; }
    }

    public record Parry() implements CustomPacketPayload {
        public static final Parry INSTANCE = new Parry();
        public static final CustomPacketPayload.Type<Parry> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("parry"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Parry> CODEC = StreamCodec.unit(INSTANCE);
        @Override public CustomPacketPayload.Type<Parry> type() { return TYPE; }
    }

    /** Server to client: your parry landed. */
    public record Success() implements CustomPacketPayload {
        public static final Success INSTANCE = new Success();
        public static final CustomPacketPayload.Type<Success> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("parry_success"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Success> CODEC = StreamCodec.unit(INSTANCE);
        @Override public CustomPacketPayload.Type<Success> type() { return TYPE; }
    }

    private record Reflect(Projectile shot, Player by, Entity shooter) {}
    private static final List<Reflect> REFLECT = new ArrayList<>();

    public record Dash() implements CustomPacketPayload {
        public static final Dash INSTANCE = new Dash();
        public static final CustomPacketPayload.Type<Dash> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("dash"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Dash> CODEC = StreamCodec.unit(INSTANCE);
        @Override public CustomPacketPayload.Type<Dash> type() { return TYPE; }
    }

    static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Success.TYPE, Success.CODEC);
        // done at the end of the tick, after the projectile's own bounce has run
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Reflect r : REFLECT) {
                if (r.shot().isRemoved() || !r.by().isAlive()) continue;
                Vec3 from = r.by().getEyePosition().add(r.by().getLookAngle());
                Vec3 to = r.shooter() != null && r.shooter().isAlive() ? r.shooter().getEyePosition().subtract(from).normalize() : r.by().getLookAngle();
                r.shot().setOwner(r.by());
                r.shot().setPos(from.x, from.y, from.z);
                r.shot().setDeltaMovement(to.scale(2.2));
                r.shot().syncVelocity = true;
            }
            REFLECT.clear();
        });
        PayloadTypeRegistry.serverboundPlay().register(Parry.TYPE, Parry.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Dash.TYPE, Dash.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Attack.TYPE, Attack.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Attack.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof DragonEntity d && d.isOwner(context.player())) d.riderMove(context.player(), payload.slot());
        });
        ServerPlayNetworking.registerGlobalReceiver(Parry.TYPE, (payload, context) -> start(PARRY, context.player(), PARRY_COOLDOWN));
        ServerPlayNetworking.registerGlobalReceiver(Dash.TYPE, (payload, context) -> start(DASH, context.player(), DASH_COOLDOWN));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof Player p) || !(p.level() instanceof ServerLevel level)) return true;
            Entity direct = source.getDirectEntity();
            // explosions, fire ticks, falls and the like can be neither parried nor dodged
            if (direct == null || source.is(DamageTypeTags.IS_EXPLOSION)) return true;
            if (within(DASH, p, DASH_IFRAMES)) return false;
            if (unparryable || !within(PARRY, p, WINDOW)) return true;
            if (direct.position().subtract(p.position()).dot(p.getLookAngle()) <= 0) return true; // must face it
            parried(level, p, direct, source.getEntity());
            return false;
        });
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.FROST_STAG), 6, 2, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER,
                Content.CREATURES.get(Creature.Kind.WILD_WOLF), 20, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.MOON_HARE), 6, 2, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER,
                Content.CREATURES.get(Creature.Kind.CRAG_LIZARD), 15, 1, 2);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.MIRE_BOAR), 5, 2, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.MEADOW_ELK), 8, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.DUSK_HARE), 6, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.DIRE_WOLF), 4, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.CREATURE,
                Content.CREATURES.get(Creature.Kind.BRISTLEBACK), 4, 1, 3);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER,
                Content.CREATURES.get(Creature.Kind.MAGMA_LIZARD), 6, 1, 3);
    }

    private static void start(Map<UUID, Long> map, Player p, int cooldown) {
        long now = p.level().getGameTime();
        Long last = map.get(p.getUUID());
        // now < last: a different world, so the stored time is stale
        if (last == null || now < last || now - last >= cooldown - 3) map.put(p.getUUID(), now); // slack for network jitter
    }

    private static boolean within(Map<UUID, Long> map, Player p, int ticks) {
        Long at = map.get(p.getUUID());
        if (at == null) return false;
        long since = p.level().getGameTime() - at;
        return since >= 0 && since <= ticks;
    }

    private static void parried(ServerLevel level, Player p, Entity direct, Entity attacker) {
        Vec3 at = p.getEyePosition().add(p.getLookAngle());
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y - 0.3, at.z, 25, 0.3, 0.3, 0.3, 0.4);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 1.8f);
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16;
            Vec3 side = new Vec3(Math.cos(p.getYRot() * Math.PI / 180), 0, Math.sin(p.getYRot() * Math.PI / 180));
            Vec3 dir = side.scale(Math.cos(a)).add(0, Math.sin(a), 0);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y - 0.3, at.z, 0, dir.x, dir.y, dir.z, 0.35);
        }
        level.sendParticles(Dragonfall.glow(Species.SAND), at.x, at.y - 0.3, at.z, 30, 0.15, 0.15, 0.15, 0.25);
        PARRY.remove(p.getUUID());
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y - 0.3, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y - 0.4, at.z, 4, 0.5, 0.3, 0.5, 0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y - 0.3, at.z, 60, 0.2, 0.2, 0.2, 1.1);
        if (p instanceof ServerPlayer sp) ServerPlayNetworking.send(sp, Success.INSTANCE);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2f, 2.0f);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 1.5f);
        for (int i = 0; i < 48; i++) { // flat shock ring
            double a = i * Math.PI / 24;
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y - 0.4, at.z, 0, Math.cos(a), 0, Math.sin(a), 0.5);
        }
        if (direct instanceof Projectile) {
            REFLECT.add(new Reflect((Projectile) direct, p, attacker));
            return;
        }
        if (!(attacker instanceof LivingEntity foe)) return;
        if (foe instanceof Boss boss) boss.parriedBy(p);
        if (!(foe instanceof Boss)) {
            foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 3));
            Vec3 away = foe.position().subtract(p.position()).normalize();
            foe.push(away.x * 0.6, 0.2, away.z * 0.6);
        }
    }
}
