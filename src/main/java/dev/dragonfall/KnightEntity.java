package dev.dragonfall;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Crimson Knight: an optional skill-check boss. */
public class KnightEntity extends PathfinderMob implements Boss {
    public enum Attack {
        SLASH(14, 24, true), THRUST(16, 28, true), SLAM(22, 36, false), SWEEP(20, 34, false), LEAP(18, 32, true), THROW(18, 30, true), ECLIPSE(32, 52, false);
        public final int warn, total; public final boolean parry;
        Attack(int warn, int total, boolean parry) { this.warn = warn; this.total = total; this.parry = parry; }
    }

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(KnightEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GLOW = SynchedEntityData.defineId(KnightEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(KnightEntity.class, EntityDataSerializers.INT);
    private int moveTick, cooldown = 40, stun, combo, clientMove, clientTick;

    public KnightEntity(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 450).add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.2);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(MOVE, 0); b.define(GLOW, 0); b.define(POSTURE, 0);
    }

    public Attack attack() {
        int i = entityData.get(MOVE);
        Attack[] attacks = Attack.values();
        return i < 1 || i > attacks.length ? null : attacks[i - 1];
    }
    public float moveTime(float partial) { return clientMove == 0 ? 0 : clientTick + partial; }
    public boolean stunnedPose() { return entityData.get(POSTURE) < 0; }
    @Override public int glow() { return entityData.get(GLOW); }
    @Override public float posture() { return stunnedPose() ? 1 : Mth.clamp(entityData.get(POSTURE) / (float) MAX_POSTURE, 0, 1); }

    @Override public void parriedBy(Player p) {
        if (stun > 0) return;
        int now = entityData.get(POSTURE) + PARRY_POSTURE;
        if (now >= MAX_POSTURE) {
            stun = STUN_TICKS; now = -1; combo = 0;
            entityData.set(MOVE, 0); entityData.set(GLOW, 0);
            getNavigation().stop();
            playSound(SoundEvents.ANVIL_LAND, 2f, 0.5f);
        }
        entityData.set(POSTURE, now);
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) { return false; } // only telegraphed moves hurt

    private void start(Attack a) {
        entityData.set(MOVE, a.ordinal() + 1);
        entityData.set(GLOW, a.parry ? 1 : 2);
        moveTick = 0;
        playSound(a.parry ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_BASS.value(), 2.5f, a.parry ? 1.6f : 0.6f);
    }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (stun > 0) {
            getNavigation().stop();
            if (stun % 4 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 3.2, getZ(), 5, 0.4, 0.1, 0.4, 0.1);
            if (--stun == 0) entityData.set(POSTURE, 0);
            return;
        }
        if (cooldown > 0) cooldown--;
        // left alone for a while: recover, so he cannot be chipped down between deaths
        if (getTarget() == null && tickCount % 20 == 0 && getHealth() < getMaxHealth()) heal(5);
        if (tickCount % 10 == 0 && entityData.get(POSTURE) > 0) entityData.set(POSTURE, entityData.get(POSTURE) - 1);
        LivingEntity target = getTarget();
        Attack a = attack();
        boolean enraged = getHealth() < getMaxHealth() / 2;
        if (a == null) {
            if (target == null || cooldown > 0 || !getSensing().hasLineOfSight(target)) return;
            double d = distanceTo(target);
            int roll = getRandom().nextInt(10);
            if (d < 4.5) start(enraged && roll == 0 ? Attack.ECLIPSE : roll < 4 ? Attack.SLASH : roll < 6 ? Attack.THRUST : roll < 8 ? Attack.SWEEP : Attack.SLAM);
            else if (d < 11) start(roll < 6 ? Attack.LEAP : Attack.THROW);
            else if (roll < 2) start(Attack.THROW);
            return;
        }
        moveTick++;
        getNavigation().stop();
        if (target != null && moveTick < a.warn - 3) {
            float want = (float) Math.toDegrees(Math.atan2(-(target.getX() - getX()), target.getZ() - getZ()));
            setYRot(Mth.approachDegrees(getYRot(), want, 12));
            yBodyRot = yHeadRot = getYRot();
        }
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        if (moveTick < a.warn && moveTick % 2 == 0)
            level.sendParticles(new DustParticleOptions(a.parry ? 0x30FF50 : 0xFF2020, 1.8f), getX(), getY() + 2.9, getZ(), 6, 0.25, 0.15, 0.25, 0);
        if (a == Attack.LEAP && moveTick == a.warn - 8 && target != null) {
            Vec3 to = target.position().subtract(position());
            setDeltaMovement(to.x * 0.14, 0.5, to.z * 0.14);
            syncVelocity = true;
        }
        if (moveTick == a.warn) {
            Vec3 front = position().add(ahead.scale(2.2)).add(0, 1, 0);
            switch (a) {
                case SLASH -> hit(level, front, 2.2, 0.8f, a);
                case THRUST -> { hit(level, front, 1.6, 0.6f, a); hit(level, front.add(ahead.scale(2)), 1.6, 0.6f, a); }
                case SLAM -> { hit(level, front, 3, 1.1f, a); level.sendParticles(ParticleTypes.EXPLOSION, front.x, getY() + 0.3, front.z, 3, 1, 0.1, 1, 0); }
                case SWEEP -> hit(level, position().add(0, 1, 0), 4, 0.9f, a);
                case LEAP -> hit(level, front, 2.6, 0.9f, a);
                case THROW -> {
                    if (target != null && getSensing().hasLineOfSight(target)) { // no throwing through walls
                        Vec3 from = position().add(0, 2.2, 0), dir = target.getEyePosition().subtract(from).normalize();
                        for (double s = 1; s < 20; s += 0.8) {
                            Vec3 c = from.add(dir.scale(s));
                            level.sendParticles(new DustParticleOptions(0xD01020, 2f), c.x, c.y, c.z, 3, 0.05, 0.05, 0.05, 0);
                            if (c.distanceTo(target.getEyePosition()) < 1.3) { hurt(level, target, 0.8f, a); break; }
                        }
                    }
                }
                case ECLIPSE -> {
                    hit(level, position().add(0, 1, 0), 8, 1.3f, a);
                    for (int i = 0; i < 48; i++) {
                        double r = i * Math.PI / 24;
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(r) * 7, getY() + 0.3, getZ() + Math.sin(r) * 7, 4, 0.2, 0.4, 0.2, 0.03);
                    }
                }
            }
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        }
        if (moveTick == a.warn + 2) entityData.set(GLOW, 0);
        if (moveTick >= a.total) {
            entityData.set(MOVE, 0);
            // short chains keep the pressure on, then he gives an opening
            if (++combo < (enraged ? 3 : 2)) cooldown = 6;
            else { combo = 0; cooldown = 35; }
        }
    }

    private void hit(ServerLevel level, Vec3 c, double r, float power, Attack a) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r), e -> e != this)) hurt(level, e, power, a);
    }

    private void hurt(ServerLevel level, LivingEntity e, float power, Attack a) {
        boolean previousUnparryable = Combat.unparryable;
        Combat.unparryable = !a.parry;
        try {
            e.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * power);
        } finally {
            Combat.unparryable = previousUnparryable;
        }
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, stun > 0 ? amount * 1.5f : amount); // parry reward
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide()) return;
        int now = entityData.get(MOVE);
        if (now != clientMove) { clientMove = now; clientTick = 0; } else clientTick++;
        Attack a = attack();
        if (a != null && clientTick == a.warn && level().getNearestPlayer(this, 12) != null)
            Dragonfall.shake.accept(a == Attack.ECLIPSE ? 6f : a == Attack.SLAM || a == Attack.LEAP ? 4f : 1.5f);
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel l) {
            spawnAtLocation(l, new ItemStack(Content.item("dragonsteel_ingot"), 12));
            spawnAtLocation(l, new ItemStack(Content.item("dragonsteel_sword")));
            ExperienceOrb.award(l, position(), 600);
        }
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(double d, float m, DamageSource s) { return false; }
}
