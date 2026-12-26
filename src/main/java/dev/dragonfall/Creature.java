package dev.dragonfall;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class Creature extends PathfinderMob {
    public enum Kind {
        FIRE_WOLF("fire_wolf", 0.9f, 1.0f, 26, 5, 0.32), SNOW_DEER("snow_deer", 1.0f, 1.6f, 30, 4, 0.27),
        MOUNTAIN_RAM("mountain_ram", 1.0f, 1.3f, 32, 6, 0.25), MOSS_OX("moss_ox", 1.4f, 1.4f, 45, 4, 0.18),
        GLOW_MOTH("glow_moth", 0.6f, 0.6f, 6, 1, 0.2),
        SAND_JACKAL("sand_jackal", 0.8f, 1.0f, 24, 5, 0.34), VOID_STALKER("void_stalker", 1.0f, 1.2f, 40, 8, 0.32),
        ASH_BOAR("ash_boar", 1.1f, 1.1f, 34, 6, 0.26), TIDE_TURTLE("tide_turtle", 1.4f, 0.9f, 50, 4, 0.14),
        CRYSTAL_FOX("crystal_fox", 0.7f, 0.8f, 18, 3, 0.33),
        FROST_STAG("frost_stag", 1.2f, 1.9f, 40, 6, 0.27), WILD_WOLF("wild_wolf", 0.9f, 1.1f, 24, 5, 0.33),
        MOON_HARE("moon_hare", 0.6f, 0.7f, 8, 1, 0.34), CRAG_LIZARD("crag_lizard", 1.2f, 0.8f, 30, 6, 0.25), MIRE_BOAR("mire_boar", 1.1f, 1.1f, 32, 6, 0.25),
        MEADOW_ELK("meadow_elk", 1.1f, 1.7f, 30, 3, 0.27), DUSK_HARE("dusk_hare", 0.5f, 0.6f, 6, 1, 0.36), DIRE_WOLF("dire_wolf", 1.2f, 1.4f, 42, 8, 0.31), BRISTLEBACK("bristleback", 1.4f, 1.4f, 55, 7, 0.23), MAGMA_LIZARD("magma_lizard", 1.4f, 0.9f, 40, 7, 0.26);
        public final String id; public final boolean hostile; final float width, height; final double health, damage, speed;
        Kind(String id, float width, float height, double health, double damage, double speed) {
            this.id = id; this.hostile = id.equals("fire_wolf") || id.equals("sand_jackal") || id.equals("void_stalker") || id.equals("ash_boar") || id.equals("wild_wolf") || id.equals("crag_lizard") || id.equals("magma_lizard"); this.width = width; this.height = height; this.health = health; this.damage = damage; this.speed = speed;
        }
    }
    private static final EntityDataAccessor<Boolean> GRAZING = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.BOOLEAN);
    public boolean isSitting() { return entityData.get(SITTING); }

    /** Biome colouring for the mesh beasts: 0 normal, 1 frost, 2 ember, 3 moss. */
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    public int variant() { return Math.max(0, entityData.get(VARIANT)); }

    public final Kind kind;
    private boolean sitting;
    private int grazeTime, harvestCooldown, chargeCooldown;
    private String owner = "";
    private Vec3 drift = Vec3.ZERO;
    public float graze, grazeO;
    private static final EntityDataAccessor<Integer> STRIKES = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    public static final int STRIKE_TICKS = 10;
    private int lastStrikes, strikeTime;
    public float strike(float partial) { return strikeTime <= 0 ? 0 : Math.clamp(1 - (strikeTime - partial) / STRIKE_TICKS, 0f, 1f); }

    public Creature(EntityType<? extends PathfinderMob> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        if (kind == Kind.GLOW_MOTH) setNoGravity(true);
        // registerGoals runs inside super(), before kind is known, so goals are added here
        if (!level.isClientSide()) addGoals();
    }

    public static AttributeSupplier.Builder attributes(Kind k) {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, k.health).add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.MOVEMENT_SPEED, k.speed).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.TEMPT_RANGE, 10);
    }

    private void addGoals() {
        if (kind == Kind.GLOW_MOTH) return;
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind.hostile) {
            goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4f));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (e, l) -> owner.isEmpty()));
        }
        if (kind == Kind.MOSS_OX) goalSelector.addGoal(4, new TemptGoal(this, 1.1, s -> s.is(Items.WHEAT), false));
        boolean passive = kind == Kind.MEADOW_ELK || kind == Kind.DUSK_HARE;
        if (passive) goalSelector.addGoal(1, new PanicGoal(this, 1.6));
        else goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        if (kind == Kind.DIRE_WOLF) targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        else if (!passive) targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(GRAZING, false); b.define(SITTING, false); b.define(STRIKES, 0); b.define(VARIANT, -1); }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (entityData.get(VARIANT) < 0) {
            float heat = level.getBiome(blockPosition()).value().getBaseTemperature();
            entityData.set(VARIANT, heat < 0.2f ? 1 : heat >= 1.5f ? 2 : heat > 0.8f ? 3 : 0);
        }
        if (harvestCooldown > 0) harvestCooldown--;
        if (chargeCooldown > 0) chargeCooldown--;
        if (kind == Kind.GLOW_MOTH) {
            if (tickCount % 30 == 0) {
                double lift = level.isEmptyBlock(blockPosition().below(3)) ? -0.05 : 0.04;
                drift = new Vec3((getRandom().nextFloat() - 0.5) * 0.15, lift, (getRandom().nextFloat() - 0.5) * 0.15);
                setYRot((float) Math.toDegrees(Math.atan2(-drift.x, drift.z)));
            }
            setDeltaMovement(drift);
            return;
        }
        if (sitting) { getNavigation().stop(); setTarget(null); }
        LivingEntity target = getTarget();
        if (target instanceof Player p && p.getStringUUID().equals(owner)) setTarget(null);
        if (!owner.isEmpty() && !sitting && target == null) {
            Player p = level.getNearestPlayer(this, 24);
            if (p != null && p.getStringUUID().equals(owner)) {
                if (p.getLastHurtByMob() != null && p.getLastHurtByMob() != this) setTarget(p.getLastHurtByMob());
                else if (distanceTo(p) > 6) getNavigation().moveTo(p, 1.2);
            }
        }
        if ((kind == Kind.MOUNTAIN_RAM || kind == Kind.ASH_BOAR) && target != null && chargeCooldown == 0 && onGround() && distanceTo(target) > 4) {
            chargeCooldown = 100;
            Vec3 d = target.position().subtract(position()).normalize();
            setDeltaMovement(d.x * 1.4, 0.25, d.z * 1.4);
            level.sendParticles(Dragonfall.glow(Species.STORM), getX(), getY() + 0.8, getZ(), 30, 0.5, 0.4, 0.5, 0.1);
            playSound(SoundEvents.GOAT_LONG_JUMP, 1.5f, 0.8f);
        }
        entityData.set(SITTING, sitting);
        boolean grazer = kind == Kind.FROST_STAG || kind == Kind.SNOW_DEER || kind == Kind.MOSS_OX || kind == Kind.MOUNTAIN_RAM || kind == Kind.TIDE_TURTLE || kind == Kind.MEADOW_ELK;
        if (grazer && target == null) {
            var ground = level.getBlockState(blockPosition().below());
            if (grazeTime == 0 && getNavigation().isDone() && getRandom().nextInt(200) == 0 && !ground.isAir()) grazeTime = 60;
            if (grazeTime > 0) {
                grazeTime--;
                getNavigation().stop();
                if (grazeTime % 10 == 0) {
                    Vec3 mouth = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(kind.width * 0.8));
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mouth.x, mouth.y + 0.2, mouth.z, 3, 0.2, 0.1, 0.2, 0);
                    playSound(SoundEvents.GRASS_BREAK, 0.4f, 1.3f);
                }
                if (grazeTime == 0 && ground.is(Blocks.GRASS_BLOCK)) heal(4);
            }
        } else grazeTime = 0;
        entityData.set(GRAZING, grazeTime > 0);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide()) return;
        grazeO = graze;
        if (entityData.get(STRIKES) != lastStrikes) { lastStrikes = entityData.get(STRIKES); strikeTime = STRIKE_TICKS; }
        else if (strikeTime > 0) strikeTime--;
        graze = Math.clamp(graze + (entityData.get(GRAZING) ? 0.1f : -0.1f), 0f, 1f);
        if (getRandom().nextInt(kind == Kind.GLOW_MOTH ? 3 : 12) == 0) {
            Species s = switch (kind) { case FIRE_WOLF, ASH_BOAR -> Species.EMBER; case SNOW_DEER, CRYSTAL_FOX -> Species.FROST; case MOUNTAIN_RAM -> Species.STORM;
                case SAND_JACKAL -> Species.SAND; case TIDE_TURTLE -> Species.TIDE; case VOID_STALKER -> Species.VOID; default -> Species.MOSS; };
            level().addParticle(Dragonfall.glow(s), getRandomX(0.7), getY() + getRandom().nextDouble() * getBbHeight(), getRandomZ(0.7), 0, 0.01, 0);
        }
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        entityData.set(STRIKES, entityData.get(STRIKES) + 1);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && kind == Kind.FIRE_WOLF) target.igniteForSeconds(3);
        return hit;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean hound = kind == Kind.FIRE_WOLF && stack.is(Content.JERKY), back = kind == Kind.MOSS_OX && stack.is(Items.WHEAT);
        if ((hound || back) && owner.isEmpty()) {
            if (level() instanceof ServerLevel l) {
                stack.consume(1, player);
                if (getRandom().nextInt(3) == 0) { owner = player.getStringUUID(); setTarget(null); setPersistenceRequired(); }
                l.sendParticles(owner.isEmpty() ? ParticleTypes.SMOKE : ParticleTypes.HEART, getX(), getY(1), getZ(), 8, 0.5, 0.3, 0.5, 0);
            }
            return InteractionResult.SUCCESS;
        }
        if (isOwner(player) && stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (level() instanceof ServerLevel l) {
                if (player.isShiftKeyDown()) { sitting = !sitting; getNavigation().stop(); }
                l.sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 2, 0.3, 0.2, 0.3, 0);
                playAmbientSound();
            }
            return InteractionResult.SUCCESS;
        }
        if (kind == Kind.GLOW_MOTH && stack.isEmpty()) {
            if (level() instanceof ServerLevel l && harvestCooldown == 0) { harvestCooldown = 2400; spawnAtLocation(l, Content.GLOW_DUST); }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override public boolean removeWhenFarAway(double d) { return kind.hostile && owner.isEmpty(); }
    public boolean isOwner(Player p) { return p.getStringUUID().equals(owner); }

    @Override protected SoundEvent getAmbientSound() {
        return switch (kind) {
            case MOON_HARE, DUSK_HARE, DIRE_WOLF -> SoundEvents.FOX_AMBIENT; case MEADOW_ELK -> SoundEvents.DONKEY_AMBIENT; case BRISTLEBACK, MAGMA_LIZARD -> SoundEvents.HOGLIN_AMBIENT; case CRAG_LIZARD -> SoundEvents.HOGLIN_AMBIENT; case MIRE_BOAR -> SoundEvents.HOGLIN_AMBIENT;
            case FROST_STAG -> SoundEvents.DONKEY_AMBIENT; case WILD_WOLF -> SoundEvents.FOX_AMBIENT;
            case FIRE_WOLF -> SoundEvents.BLAZE_AMBIENT; case SNOW_DEER -> SoundEvents.DONKEY_AMBIENT;
            case SAND_JACKAL, CRYSTAL_FOX -> SoundEvents.FOX_AMBIENT; case VOID_STALKER -> SoundEvents.ENDERMAN_AMBIENT;
            case ASH_BOAR -> SoundEvents.HOGLIN_AMBIENT; case TIDE_TURTLE -> SoundEvents.SNIFFER_IDLE;
            case MOUNTAIN_RAM -> SoundEvents.GOAT_AMBIENT; case MOSS_OX -> SoundEvents.SNIFFER_IDLE; case GLOW_MOTH -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
    }
    @Override public float getVoicePitch() { return kind == Kind.MOSS_OX || kind == Kind.FIRE_WOLF ? 0.7f : 1.1f; }
    @Override public boolean causeFallDamage(double d, float m, DamageSource s) { return kind != Kind.GLOW_MOTH && super.causeFallDamage(d, m, s); }

    @Override protected void addAdditionalSaveData(ValueOutput out) { super.addAdditionalSaveData(out); out.putString("PetOwner", owner); out.putBoolean("PetSitting", sitting); out.putInt("Variant", entityData.get(VARIANT)); }
    @Override protected void readAdditionalSaveData(ValueInput in) { super.readAdditionalSaveData(in); owner = in.getStringOr("PetOwner", ""); sitting = in.getBooleanOr("PetSitting", false); entityData.set(VARIANT, in.getIntOr("Variant", -1)); }
}
