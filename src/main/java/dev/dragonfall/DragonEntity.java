package dev.dragonfall;

import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class DragonEntity extends PathfinderMob implements Boss {
    public static final int IDLE = 0, FLY = 1, SLEEP = 2, ROAR = 3, BREATH = 4, PERCH = 5;
    public static final int WANDER = 0, SIT = 1, FOLLOW = 2;
    public static final int BITE_TICKS = 14, DEATH_TICKS = 70;

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DAYS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    /** 0 alive, 1 carcass, 2 skeleton. */
    private static final EntityDataAccessor<Integer> CORPSE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BITES = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.STRING);

    /** move index + 1, or 0. */
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GLOW = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private int moveTick, moveCooldown = 40, stun, skyTicks, orbTicks;
    private boolean raiding;
    private Vec3 sky, aim, orb, orbDir;
    private Moves.Move orbMove;
    private int clientMove, clientMoveTick;

    public final Species species;
    private int timer, breathCooldown = 100, flightCooldown = 200, biteCooldown, ageTicks, riderBreath, breathFuel = 100;
    private int command = WANDER, hunger = 100;
    private boolean nestBuilt, looted, wild = true;
    private BlockPos home;
    private Vec3 waypoint;
    private Player lastRider;

    // client-side animation values; every one has an "O" (previous tick) twin so rendering interpolates
    public int corpseTicks;
    private int blood, strikes;
    public float fly, flyO, sleep, sleepO, perch, perchO, open, openO, glide, glideO, bank, bankO, pitch, pitchO, phase, phaseO;
    private float flapSpeed = 0.3f;
    private int lastAction, lastBites, biteClient;

    public DragonEntity(EntityType<? extends PathfinderMob> type, Level level, Species species) {
        super(type, level);
        this.species = species;
        if (!level.isClientSide()) {
            // wild adults are tier 3 or better; tier 1 only appears as a baby in a nest, or from an incubator
            int roll = getRandom().nextInt(100);
            int stage = roll < 60 ? 3 : roll < 87 ? 4 : 5;
            setDays((stage - 1) * DragonStage.DAYS_PER_STAGE + getRandom().nextInt(DragonStage.DAYS_PER_STAGE));
            setHealth(getMaxHealth());
        }
    }

    public static AttributeSupplier.Builder attributes(Species s) {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, s.health).add(Attributes.ATTACK_DAMAGE, s.damage)
                .add(Attributes.MOVEMENT_SPEED, s.speed).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.CAMERA_DISTANCE, 12)
                .add(Attributes.KNOCKBACK_RESISTANCE, s == Species.SAND ? 1 : 0.9).add(Attributes.ARMOR, s == Species.SAND ? 20 : 8)
                .add(Attributes.ARMOR_TOUGHNESS, s == Species.SAND ? 10 : 0).add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACTION, IDLE); b.define(CORPSE, 0); b.define(DAYS, 75); b.define(BITES, 0); b.define(OWNER, ""); b.define(MOVE, 0); b.define(GLOW, 0); b.define(POSTURE, 0);
    }

    // ---------------------------------------------------------------- moves and posture

    public Moves.Move move() {
        int i = entityData.get(MOVE);
        return i == 0 ? null : Moves.of(species)[i - 1];
    }
    public float moveTime(float partial) { return clientMove == 0 ? 0 : clientMoveTick + partial; }
    @Override public int glow() { return entityData.get(GLOW); }
    @Override public float posture() { return entityData.get(POSTURE) / (float) MAX_POSTURE; }

    @Override public void parriedBy(Player p) {
        if (stage() < 3 || stun > 0) return;
        int now = entityData.get(POSTURE) + PARRY_POSTURE;
        if (now >= MAX_POSTURE) {
            stun = STUN_TICKS; now = 0;
            entityData.set(MOVE, 0); entityData.set(GLOW, 0);
            getNavigation().stop(); setNoGravity(false); act(IDLE, 0);
            playSound(SoundEvents.ANVIL_LAND, 2f, 0.5f);
            dust(60);
        }
        entityData.set(POSTURE, now);
    }

    /** Rider pressed an attack button. */
    public void riderMove(Player rider, int slot) {
        Moves.Move[] all = Moves.of(species);
        if (stage() < DragonStage.RIDE_STAGE || slot < 0 || slot >= all.length || move() != null || moveCooldown > 0 || stun > 0) return;
        if (!all[slot].air() && !onGround()) {
            rider.sendOverlayMessage(Component.literal("This attack is not usable in the air"));
            return;
        }
        aim = rider.getEyePosition().add(rider.getLookAngle().scale(16));
        startMove(slot);
    }

    private void startMove(int slot) {
        entityData.set(MOVE, slot + 1);
        moveTick = 0;
        Moves.Move m = move();
        entityData.set(GLOW, m.parry() ? 1 : 2);
        playSound(m.parry() ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_BASS.value(), 2.5f, m.parry() ? 1.6f : 0.6f);
    }

    private void moveTick(ServerLevel level) {
        Moves.Move m = move();
        if (m == null) return;
        moveTick++;
        LivingEntity target = getTarget();
        if (moveTick < m.warn()) {
            if (target != null && !isVehicle()) {
                aim = target.getEyePosition();
                getNavigation().stop();
                getLookControl().setLookAt(target, 30, 30);
                float want = (float) Math.toDegrees(Math.atan2(-(target.getX() - getX()), target.getZ() - getZ()));
                setYRot(Mth.approachDegrees(getYRot(), want, 8));
                yBodyRot = yHeadRot = getYRot();
            }
            Vec3 head = mouth();
            level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(m.parry() ? 0x30FF50 : 0xFF2020, 2.5f),
                    head.x, head.y, head.z, 6, 0.3, 0.3, 0.3, 0);
        }
        if (moveTick == m.warn()) strike(level, m);
        if (moveTick == m.warn() + 2) entityData.set(GLOW, 0);
        if (moveTick >= m.total()) {
            entityData.set(MOVE, 0);
            moveCooldown = isVehicle() ? 8 : 35 - stage() * 3;
        }
    }

    private boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || getPassengers().contains(e)) return false;
        if (e instanceof Player p) return !isOwner(p) && !p.isCreative() && !p.isSpectator();
        if (e instanceof DragonEntity d) return d == getTarget() || isVehicle() && !d.isTamed();
        return true;
    }

    private void damage(ServerLevel level, LivingEntity e, Moves.Move m) {
        boolean previousUnparryable = Combat.unparryable;
        Combat.unparryable = !m.parry();
        try {
            e.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * m.power());
        } finally {
            Combat.unparryable = previousUnparryable;
        }
        switch (species) {
            case EMBER -> e.igniteForSeconds(2);
            case FROST -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
            default -> {}
        }
    }

    private void area(ServerLevel level, Vec3 c, double r, Moves.Move m) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(r), this::foe)) {
            damage(level, e, m);
            Vec3 away = e.position().subtract(c).normalize();
            e.push(away.x * 0.6, 0.35, away.z * 0.6);
            e.syncVelocity = true;
        }
    }

    private void burst(ServerLevel level, Vec3 c, double spread, int n) {
        level.sendParticles(breathDebris(), c.x, c.y, c.z, n, spread, 0.3, spread, 0.1);
        level.sendParticles(Dragonfall.glow(species), c.x, c.y, c.z, n, spread, 0.3, spread, 0.1);
    }

    private void strike(ServerLevel level, Moves.Move m) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        double w = getBbWidth();
        Vec3 front = position().add(ahead.scale(w * 0.6 + m.reach() * 0.5));
        Vec3 at = aim != null ? aim : front;
        float size = (float) Math.max(1, w / 2);
        switch (m.shape()) {
            case FRONT -> { area(level, front.add(0, 1, 0), m.reach() * 0.6 * size, m); burst(level, front.add(0, 1, 0), 0.8, 20); }
            case AROUND -> {
                double r = m.reach() * size * 0.8;
                area(level, position(), r, m);
                for (int i = 0; i < 40; i++) {
                    double a = i * Math.PI / 20;
                    burst(level, position().add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 0.3, 3);
                }
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.7f);
            }
            case LUNGE -> {
                setDeltaMovement(ahead.x * 1.6, 0.25, ahead.z * 1.6);
                syncVelocity = true;
                area(level, front.add(0, 1, 0), m.reach() * 0.45 * size, m);
            }
            case ORB -> {
                orb = mouth(); orbDir = at.subtract(orb).normalize(); orbTicks = 40; orbMove = m;
                playSound(SoundEvents.BLAZE_SHOOT, 2f, 0.7f);
            }
            case THROW -> {
                area(level, front.add(0, 1, 0), m.reach() * 0.6 * size, m);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(front, front).inflate(m.reach() * 0.6 * size), this::foe)) {
                    e.push(ahead.x * 0.8, 0.8, ahead.z * 0.8);
                    e.syncVelocity = true;
                }
            }
            case LINE -> {
                for (double s = w * 0.6; s < m.reach() + w; s += 2) {
                    Vec3 c = position().add(ahead.scale(s));
                    area(level, c, 1.6, m);
                    burst(level, c.add(0, 0.5, 0), 0.4, 15);
                }
            }
            case AT_TARGET -> {
                area(level, at.subtract(0, 1, 0), 3, m);
                for (int i = 0; i < 20; i++) burst(level, at.add(0, i * 0.6, 0), 0.2, 4);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, getSoundSource(), 2f, 1.2f);
            }
            case FEAR -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(m.reach()), this::foe)) {
                    e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
                }
                playSound(SoundEvents.ENDER_DRAGON_GROWL, 4f, 0.6f);
                burst(level, mouth(), 3, 60);
            }
            case TORNADO -> {
                for (int i = 0; i < 40; i++) {
                    double a = i * 0.7, r = 0.5 + i * 0.07;
                    level.sendParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * r, at.y - 1.5 + i * 0.2, at.z + Math.sin(a) * r, 3, 0.2, 0.1, 0.2, 0.02);
                }
                area(level, at, 4, m);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(4), this::foe)) {
                    e.push(0, 1.0, 0); e.syncVelocity = true;
                }
            }
            case PULL -> {
                Vec3 c = position().add(ahead.scale(w));
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(m.reach()), this::foe)) {
                    Vec3 in = c.subtract(e.position()).normalize();
                    damage(level, e, m);
                    e.push(in.x * 1.3, 0.3, in.z * 1.3); e.syncVelocity = true;
                }
                burst(level, c.add(0, 1, 0), 3, 80);
            }
        }
    }

    private void orbTick(ServerLevel level) {
        if (orbTicks <= 0) return;
        orbTicks--;
        orb = orb.add(orbDir.scale(0.9));
        burst(level, orb, 0.25, 8);
        var hit = level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(orb, orb).inflate(1.2), this::foe);
        if (!hit.isEmpty() || !level.getBlockState(net.minecraft.core.BlockPos.containing(orb)).isAir()) {
            area(level, orb, 2.5, orbMove);
            burst(level, orb, 1.2, 40);
            orbTicks = 0;
        }
    }

    private void chooseMove(LivingEntity target) {
        Moves.Move[] all = Moves.of(species);
        double gap = distanceTo(target) - getBbWidth();
        int start = getRandom().nextInt(all.length);
        for (int i = 0; i < all.length; i++) {
            int k = (start + i) % all.length;
            Moves.Move m = all[k];
            boolean far = m.shape() == Moves.Shape.ORB || m.shape() == Moves.Shape.AT_TARGET || m.shape() == Moves.Shape.TORNADO;
            if (!m.air() && !onGround()) continue;
            if (far ? gap > 3 && gap < 24 : gap < m.reach()) { startMove(k); return; }
        }
    }

    // ---------------------------------------------------------------- sky sightings and village raids

    public void visit(Vec3 goal, boolean raid) {
        sky = goal; raiding = raid; skyTicks = raid ? 1800 : 600;
        setNoGravity(true);
        act(FLY, 400);
    }

    private boolean visitTick(ServerLevel level) {
        if (sky == null) return false;
        if (--skyTicks <= 0 || !raiding && position().distanceToSqr(sky) < 100) {
            if (getTarget() == null) discard(); else sky = null;
            return true;
        }
        Vec3 goal = sky;
        if (raiding) { // circle the village
            double a = tickCount * 0.025;
            goal = sky.add(Math.cos(a) * 18, 12, Math.sin(a) * 18);
        }
        Vec3 dir = goal.subtract(position()).normalize().scale(species.speed * 1.8);
        setDeltaMovement(getDeltaMovement().scale(0.88).add(dir.scale(0.12)));
        setNoGravity(true);
        setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-getDeltaMovement().x, getDeltaMovement().z)), 6));
        yBodyRot = yHeadRot = getYRot();
        entityData.set(ACTION, FLY);
        if (raiding && tickCount % 70 == 0 && move() == null && species != Species.SAND) {
            var prey = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32), this::foe);
            Moves.Move[] all = Moves.of(species);
            for (int k = 0; k < all.length && !prey.isEmpty(); k++)
                if (all[k].shape() == Moves.Shape.ORB || all[k].shape() == Moves.Shape.TORNADO || all[k].shape() == Moves.Shape.PULL) {
                    aim = prey.get(getRandom().nextInt(prey.size())).getEyePosition();
                    startMove(k);
                    break;
                }
        }
        return true;
    }

    public boolean isCorpse() { return entityData.get(CORPSE) > 0; }
    public boolean isSkeleton() { return entityData.get(CORPSE) == 2; }
    @Override protected boolean isImmobile() { return isCorpse() || super.isImmobile(); }
    @Override public boolean canBeSeenAsEnemy() { return !isCorpse() && super.canBeSeenAsEnemy(); }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isCorpse()) return harvest(level, source);
        if (source.getEntity() instanceof LivingEntity) sky = null; // a passing dragon that is shot turns to fight
        // parents answer when their hatchling is attacked
        if (wild && stage() == 1 && source.getEntity() instanceof LivingEntity attacker)
            for (DragonEntity d : level.getEntitiesOfClass(DragonEntity.class, getBoundingBox().inflate(48),
                    d -> d != this && d.species == species && !d.isTamed() && !d.isCorpse() && d.stage() >= 3)) d.setTarget(attacker);
        return super.hurtServer(level, source, amount);
    }

    /** Bare hands: five blows strip the carcass to its skeleton, then each blow breaks bones loose. */
    private boolean harvest(ServerLevel level, DamageSource source) {
        if (!(source.getEntity() instanceof Player p)) return false;
        if (!p.getMainHandItem().isEmpty()) return false;
        strikes++;
        playSound(isSkeleton() ? SoundEvents.SKELETON_HURT : SoundEvents.GENERIC_EAT.value(), 1.5f, 0.6f);
        if (!isSkeleton()) {
            if (strikes >= 5) { entityData.set(CORPSE, 2); strikes = 0; dust(40); }
        } else {
            drop(level, "dragonbone", 2);
            if (strikes >= stage() + 1) { dust(40); discard(); }
        }
        return true;
    }

    public int action() { return entityData.get(ACTION); }
    public int days() { return entityData.get(DAYS); }
    public int stage() { return DragonStage.stage(days()); }
    public boolean isTamed() { return !entityData.get(OWNER).isEmpty(); }
    public boolean isOwner(Player p) { return p.getStringUUID().equals(entityData.get(OWNER)); }
    public float breathLeft() { return breathFuel / 100f; }
    private void act(int action, int ticks) { entityData.set(ACTION, action); timer = ticks; }

    public void setDays(int days) {
        days = Math.clamp(days, 0, DragonStage.MAX_DAYS);
        entityData.set(DAYS, days);
        float healthRatio = getHealth() / getMaxHealth();
        getAttribute(Attributes.SCALE).setBaseValue(DragonStage.size(days));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(species.health * DragonStage.health(days));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(species.damage * DragonStage.damage(days));
        setHealth(Math.max(1, getMaxHealth() * healthRatio));
    }

    /** Hatched from the incubator: stage 1, tamed to whoever hatched it (the only way to tame). */
    public void hatch(Player p) {
        wild = false; nestBuilt = true; command = FOLLOW;
        setDays(0); setHealth(getMaxHealth());
        entityData.set(OWNER, p.getStringUUID());
        setPersistenceRequired();
    }

    public void call(Player p) {
        command = FOLLOW; act(IDLE, 0); setNoGravity(false);
        if (distanceTo(p) > 24) teleportTo(p.getX() + 4, p.getY() + 8, p.getZ() + 4); // drops in from above on its wings
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8, 160));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24f, 0.1f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    // ---------------------------------------------------------------- server logic

    @Override public void tick() {
        super.tick();
        if (level().isClientSide() || !isAlive()) return;
        if (isCorpse()) {
            corpseTicks++;
            setTarget(null);
            if (corpseTicks == 2400) entityData.set(CORPSE, 2); // rots to bone after two minutes
            if (corpseTicks > 12000) discard();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (moveCooldown > 0) moveCooldown--;
        if (stun > 0) stun--;
        moveTick(level);
        orbTick(level);
        if (tickCount % 10 == 0 && entityData.get(POSTURE) > 0) entityData.set(POSTURE, entityData.get(POSTURE) - 1);
        if (biteCooldown > 0) biteCooldown--;
        if (breathCooldown > 0) breathCooldown--;
        if (flightCooldown > 0) flightCooldown--;
        if (++ageTicks >= DragonStage.DAY) {
            ageTicks = 0;
            if (days() < DragonStage.MAX_DAYS) setDays(days() + 1);
            if (isTamed()) hunger = Math.max(0, hunger - 25);
        }
        // sneaking to dismount in mid-air should not be a death sentence
        if (isVehicle() && getFirstPassenger() instanceof Player p) lastRider = p;
        else if (lastRider != null) {
            if (!lastRider.onGround()) lastRider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
            lastRider = null;
        }
        if (isVehicle()) {
            // keeps the server from treating a flying mount as illegal hovering
            boolean air = !onGround() && !isInWater();
            setNoGravity(air);
            entityData.set(ACTION, riderBreath > 0 ? BREATH : air ? FLY : IDLE);
            if (riderBreath > 0 && breathFuel > 0 && getFirstPassenger() instanceof Player rider) {
                riderBreath--; breathFuel--;
                breathe(level, mouth().add(rider.getLookAngle().scale(10)), rider.getLookAngle());
            } else if (breathFuel < 100 && tickCount % 3 == 0) breathFuel++;
        } else if (isNoGravity() && action() != FLY && action() != ROAR && action() != BREATH) setNoGravity(false);
    }

    /** Called every few ticks while the rider holds the breath key. */
    public void riderBreath() {
        if (stage() < DragonStage.RIDE_STAGE || species == Species.SAND) return;
        if (riderBreath == 0 && breathFuel > 0) playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.5f, 1.3f);
        riderBreath = 6;
    }

    private boolean prey(Player p) { return !isTamed() && !p.isCreative() && !p.isSpectator() && p.isAlive(); }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (isVehicle()) return;
        if (stun > 0) {
            getNavigation().stop();
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            if (stun % 4 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY(1.1), getZ(), 6, 0.8, 0.2, 0.8, 0.1);
            return;
        }
        if (visitTick(level)) return;
        if (move() != null) { if (isNoGravity()) setDeltaMovement(getDeltaMovement().scale(0.85)); return; }
        if (!nestBuilt && onGround() && stage() >= DragonStage.EGG_STAGE && tickCount > 20) buildNest(level);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target instanceof Player p && isOwner(p))) { setTarget(null); target = null; }
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) { setTarget(null); target = null; }

        int action = action();
        if (action == SLEEP) {
            getNavigation().stop();
            setTarget(null);
            Player near = level.getNearestPlayer(this, 24);
            boolean disturbed = near != null && prey(near) && distanceTo(near) < (near.isShiftKeyDown() ? 5 : 14);
            if (hurtTime > 0 || command != SIT && (disturbed || --timer <= 0)) {
                command = command == SIT ? WANDER : command;
                if (disturbed) setTarget(near);
                roar();
            }
            return;
        }
        if (action == ROAR || action == BREATH) {
            getNavigation().stop();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (action == BREATH && timer < 35 && target != null) {
                Vec3 at = target.getEyePosition().subtract(0, 0.4, 0);
                breathe(level, at, at.subtract(mouth()).normalize());
            }
            if (--timer <= 0) act(onGround() ? IDLE : FLY, 200);
            return;
        }

        // every wild dragon is hostile: whoever it spots is prey
        if (target == null && !isTamed() && stage() >= 2 && tickCount % 20 == 0) {
            Player p = level.getNearestPlayer(this, action == FLY ? 48 : 28);
            if (p != null && prey(p) && getSensing().hasLineOfSight(p)) { setTarget(p); roar(); return; }
        }
        if (target != null && stage() >= 3 && moveCooldown == 0 && getSensing().hasLineOfSight(target)) {
            chooseMove(target);
            if (move() != null) return;
        }
        if (species != Species.SAND && target != null && stage() >= 2 && breathCooldown == 0 && distanceTo(target) < 10 + stage() * 2 && getSensing().hasLineOfSight(target)) {
            breathCooldown = 180 - stage() * 20;
            act(BREATH, 45);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 2f, 1.3f);
            return;
        }

        if (action == FLY) { flyTick(level, target); return; }
        if (target != null && onGround() && flightCooldown == 0 && stage() >= 3 && distanceTo(target) > 14) { takeOff(level); return; }
        if (action == PERCH) {
            getNavigation().stop();
            if (--timer <= 0 || target != null) act(IDLE, 0);
            return;
        }
        if (isTamed()) {
            if (command == SIT) { getNavigation().stop(); act(SLEEP, 600); return; }
            Player owner = level.getNearestPlayer(this, 64);
            if (command == FOLLOW && owner != null && isOwner(owner)) {
                if (distanceTo(owner) > 5 + stage()) getNavigation().moveTo(owner, 1.3);
                LivingEntity threat = owner.getLastHurtByMob();
                if (threat != null && threat != this && threat.isAlive()) setTarget(threat);
            }
            return;
        }
        if (home != null && target == null && distanceToSqr(Vec3.atCenterOf(home)) > 400 && getNavigation().isDone()) {
            if (flightCooldown == 0 && stage() >= 3) takeOff(level);
            else getNavigation().moveTo(home.getX(), home.getY(), home.getZ(), 1.0);
        }
        else if (onGround() && flightCooldown == 0 && stage() >= 3 && getRandom().nextInt(600) == 0) takeOff(level);
        else if (target == null && onGround() && getNavigation().isDone()) {
            int roll = getRandom().nextInt(800);
            if (roll < 3) act(SLEEP, 900);
            else if (roll == 3) act(PERCH, 200);
            else if (roll == 4) roar();
        }
    }

    private void roar() {
        act(ROAR, 40);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 1f + stage() * 0.5f, 1.9f - stage() * 0.2f);
        dust(30);
    }

    private void takeOff(ServerLevel level) {
        if (species == Species.SAND) return; // the earth dragon is a walking fortress
        act(FLY, 400);
        setNoGravity(true);
        waypoint = null;
        setDeltaMovement(0, 0.8, 0);
        playSound(SoundEvents.ENDER_DRAGON_FLAP, 3f, 0.8f);
        dust(50);
    }

    private void flyTick(ServerLevel level, LivingEntity target) {
        getNavigation().stop();
        boolean landing = --timer <= 0 && target == null;
        if (waypoint == null || position().distanceToSqr(waypoint) < 16 || tickCount % 120 == 0) {
            boolean homing = home != null && timer < 120;
            double x = homing ? home.getX() : getX() + getRandom().nextInt(65) - 32, z = homing ? home.getZ() : getZ() + getRandom().nextInt(65) - 32;
            waypoint = new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z) + (homing ? 2 : 14), z);
        }
        // attack runs: swoop for 3 seconds, climb away for 2
        boolean swoop = target != null && tickCount % 100 < 60;
        Vec3 goal = target == null ? waypoint : swoop ? target.position().add(0, 0.5, 0) : target.position().add(0, 10, 0);
        Vec3 dir = goal.subtract(position()).normalize().scale(species.speed * (swoop ? 2.4 : 1.7));
        if (landing) dir = new Vec3(dir.x * 0.4, -0.25, dir.z * 0.4);
        setDeltaMovement(getDeltaMovement().scale(0.88).add(dir.scale(0.12)));
        float want = (float) Math.toDegrees(Math.atan2(-getDeltaMovement().x, getDeltaMovement().z));
        setYRot(Mth.approachDegrees(getYRot(), want, 6));
        yBodyRot = yHeadRot = getYRot();
        if (swoop && biteCooldown == 0 && distanceTo(target) < getBbWidth() + 2.5) doHurtTarget(level, target);
        if (landing && (onGround() || isInWater())) {
            setNoGravity(false);
            flightCooldown = 300;
            act(IDLE, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.6f);
            dust(80);
        }
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (stage() >= 3 || biteCooldown > 0) return false;
        biteCooldown = 20;
        entityData.set(BITES, entityData.get(BITES) + 1);
        return super.doHurtTarget(level, target);
    }

    /** Lays a nest the dragon defends and returns to. Only fills air or replaceable plants. */
    private void buildNest(ServerLevel level) {
        nestBuilt = true;
        home = blockPosition();
        setPersistenceRequired();
        int r = stage();
        float chance = r == 4 ? 0.14f : r == 5 ? 0.19f : 0;
        if (getRandom().nextFloat() < chance && getType().create(level, EntitySpawnReason.EVENT) instanceof DragonEntity baby) {
            baby.setPos(home.getX() + 2.5, home.getY() + 0.1, home.getZ() + 0.5);
            baby.setDays(0); baby.setHealth(baby.getMaxHealth());
            baby.nestBuilt = true; baby.home = home; baby.setPersistenceRequired();
            level.addFreshEntity(baby);
        }
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > r + 0.3 || d < 1) continue;
            BlockPos p = home.offset(x, 0, z);
            if (!level.getBlockState(p).canBeReplaced() || level.getBlockState(p.below()).canBeReplaced()) continue;
            if (d > r - 0.7) level.setBlock(p, Content.block("dragonbone_block"), 3);
            else if (getRandom().nextInt(14) == 0) level.setBlock(p, Content.block("treasure_pile"), 3);
            else if (getRandom().nextInt(9) == 0) level.setBlock(p, Content.block(species.id + "_scale_block"), 3);
        }
    }

    private void dust(int count) {
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), count / 2, getBbWidth() / 2, 0.1, getBbWidth() / 2, 0.15);
            l.sendParticles(Dragonfall.glow(species), getX(), getY() + 1, getZ(), count / 2, getBbWidth() / 2, 1, getBbWidth() / 2, 0.08);
        }
    }

    private Vec3 mouth() {
        return position().add(Vec3.directionFromRotation(0, yHeadRot).scale(getBbWidth() * 0.9 + 0.3)).add(0, getBbHeight() * 0.8, 0);
    }

    private ParticleOptions breathDebris() {
        return switch (species) {
            case EMBER -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
            case MOSS -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case SAND -> ParticleTypes.POOF;
            case TIDE -> ParticleTypes.SPLASH;
            case VOID -> ParticleTypes.PORTAL;
        };
    }

    /** A widening cone of particles; damage is applied along the same cone. */
    private void breathe(ServerLevel level, Vec3 at, Vec3 dir) {
        Vec3 from = mouth();
        dir = dir.normalize();
        SimpleParticleType glow = Dragonfall.glow(species);
        float reach = 8 + stage() * 2.5f;
        for (int i = 0; i < 6 + stage() * 2; i++) {
            Vec3 v = dir.add((getRandom().nextFloat() - 0.5) * 0.3, (getRandom().nextFloat() - 0.5) * 0.3, (getRandom().nextFloat() - 0.5) * 0.3);
            // count 0 means the offsets are used as velocity
            level.sendParticles(glow, from.x, from.y, from.z, 0, v.x, v.y, v.z, reach * 0.06 + getRandom().nextFloat() * 0.4);
        }
        level.sendParticles(breathDebris(), from.x, from.y, from.z, 4, 0.2, 0.2, 0.2, 0.05);
        if (tickCount % 5 != 0) return;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), e -> e != this)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(from);
            if (to.length() > reach || to.normalize().dot(dir) < 0.92 || e instanceof Player p && isOwner(p) || getPassengers().contains(e)) continue;
            e.hurtServer(level, damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.4f);
            switch (species) {
                case EMBER -> e.igniteForSeconds(4);
                case FROST -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
                case STORM -> e.push(dir.x * 0.5, 0.3, dir.z * 0.5);
                case MOSS -> e.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                case SAND -> e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                case TIDE -> { e.clearFire(); e.push(dir.x, 0.15, dir.z); }
                case VOID -> e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
            }
            e.syncVelocity = true;
        }
    }

    // ---------------------------------------------------------------- riding

    @Override public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p && isOwner(p) ? p : super.getControllingPassenger();
    }

    @Override protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        // turn toward where the rider looks, faster for big errors but never snapping
        float diff = Mth.wrapDegrees(rider.getYRot() - getYRot());
        float yaw = getYRot() + Math.clamp(diff * 0.15f, -7f, 7f);
        setRot(yaw, rider.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = yaw;
    }

    @Override protected Vec3 getRiddenInput(Player rider, Vec3 selfInput) {
        return new Vec3(rider.xxa * 0.5f, 0, rider.zza > 0 ? rider.zza : rider.zza * 0.35f);
    }

    @Override protected float getRiddenSpeed(Player rider) { return (float) getAttributeValue(Attributes.MOVEMENT_SPEED); }

    /**
     * Flight runs on the rider's own client, so there is no server lag or rubber banding.
     * Momentum based: look down to dive and gain speed, look up to climb, jump to rise, let go to hover.
     */
    @Override public void travel(Vec3 input) {
        if (species == Species.SAND || !(getControllingPassenger() instanceof Player rider) || stage() < DragonStage.RIDE_STAGE || onGround() && !rider.isJumping()) {
            super.travel(input);
            return;
        }
        Vec3 look = rider.getLookAngle();
        double cruise = species.speed * (rider.isSprinting() ? 4.2 : 2.8);
        Vec3 flat = Vec3.directionFromRotation(0, getYRot()), side = Vec3.directionFromRotation(0, getYRot() - 90);
        double level = Math.sqrt(Math.max(0, 1 - look.y * look.y));
        Vec3 want = flat.scale(input.z * cruise * level).add(side.scale(input.x * cruise * 0.5));
        double climb = input.z > 0 ? look.y * cruise : 0;
        if (rider.isJumping()) climb += 0.45;
        if (input.z > 0 && look.y < -0.3) want = want.scale(1 - look.y * 0.5); // dive boost
        want = want.add(0, climb, 0);
        Vec3 v = getDeltaMovement().lerp(want, 0.08); // one smooth blend, no per-axis jumps
        if (onGround() && rider.isJumping()) v = new Vec3(v.x, 0.8, v.z);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        calculateEntityAnimation(false);
    }

    // ---------------------------------------------------------------- client animation

    public float bite(float partial) { return biteClient <= 0 ? 0 : Math.clamp(1 - (biteClient - partial) / BITE_TICKS, 0f, 1f); }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide()) return;
        int now = entityData.get(MOVE);
        if (now != clientMove) { clientMove = now; clientMoveTick = 0; } else clientMoveTick++;
        if (!isCorpse()) moveFx();
        if (isCorpse()) {
            corpseTicks++;
            fly = flyO = step(fly, false); sleep = sleepO = 0; open = openO = 0; glide = glideO = 0; bank = bankO = 0; pitch = pitchO = 0;
            if (corpseTicks < 30) level().addParticle(Dragonfall.glow(species), getRandomX(1), getY() + 0.5, getRandomZ(1), 0, 0.08, 0);
            return;
        }
        int a = action();
        Player viewer = level().getNearestPlayer(this, 20);
        if (viewer != null && a != lastAction && stage() >= 3 && (a == ROAR || lastAction == FLY && a == IDLE)) Dragonfall.shake.accept(3f);
        lastAction = a;
        if (entityData.get(BITES) != lastBites) { lastBites = entityData.get(BITES); biteClient = BITE_TICKS; }
        else if (biteClient > 0) biteClient--;

        flyO = fly; sleepO = sleep; perchO = perch; openO = open; glideO = glide; bankO = bank; pitchO = pitch; phaseO = phase;
        boolean air = a == FLY || !onGround() && (isVehicle() || getDeltaMovement().y < -0.5);
        fly = step(fly, air);
        sleep = step(sleep, a == SLEEP);
        perch = step(perch, a == PERCH);
        open = step(open, a == ROAR || a == BREATH);

        double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo, flat = Math.sqrt(dx * dx + dz * dz);
        float turn = Mth.wrapDegrees(getYRot() - yRotO);
        bank += ((air ? Math.clamp(turn * 0.11f, -0.7f, 0.7f) : 0) - bank) * 0.12f;
        pitch += ((air && flat + Math.abs(dy) > 0.05 ? Math.clamp((float) -Math.atan2(dy, flat + 0.15), -0.7f, 0.8f) : 0) - pitch) * 0.12f;
        boolean gliding = air && (dy < -0.12 || flat > 0.7 && dy < 0.05);
        glide += ((gliding ? 1f : 0f) - glide) * 0.08f;
        // the wingbeat phase is accumulated, so changing flap speed never makes the wings jump
        flapSpeed += ((dy > 0.12 ? 0.42f : flat < 0.15 ? 0.34f : 0.27f) - flapSpeed) * 0.1f;
        float before = phase;
        phase += flapSpeed * (1 - glide * 0.85f);
        if (air && glide < 0.5f && Mth.floor(before / Mth.TWO_PI) != Mth.floor(phase / Mth.TWO_PI))
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, getSoundSource(), 0.4f + stage() * 0.25f, 1.4f - stage() * 0.12f, false);

        double w = getBbWidth();
        if (getRandom().nextInt(a == SLEEP ? 20 : 6) == 0) // ambient motes
            level().addParticle(Dragonfall.glow(species), getRandomX(1.2), getY() + getRandom().nextDouble() * getBbHeight(), getRandomZ(1.2), 0, 0.02, 0);
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Math.sin(yaw) * w, fz = Math.cos(yaw) * w;
        if (a != SLEEP && tickCount % 4 == 0)
            level().addParticle(species == Species.EMBER ? ParticleTypes.SMOKE : breathDebris(),
                    getX() + fx * 0.8, getY() + getBbHeight() * 0.8, getZ() + fz * 0.8, fx * 0.01, 0.01, fz * 0.01);
        if (a == SLEEP && tickCount % 40 == 0) // nostril smoke while dozing
            level().addParticle(ParticleTypes.SMOKE, getX() + fx * 0.8, getY() + 0.5, getZ() + fz * 0.8, 0, 0.03, 0);
    }

    /** Client only: energy gathers in the mouth during the wind up, then a shockwave on the blow. */
    private void moveFx() {
        Moves.Move m = move();
        if (m == null) return;
        Vec3 mouth = mouth();
        if (clientMoveTick < m.warn() - 3)
            for (int i = 0; i < 5; i++) {
                Vec3 off = new Vec3(getRandom().nextDouble() - 0.5, getRandom().nextDouble() - 0.5, getRandom().nextDouble() - 0.5).scale(3);
                level().addParticle(Dragonfall.glow(species), mouth.x + off.x, mouth.y + off.y, mouth.z + off.z, -off.x * 0.09, -off.y * 0.09, -off.z * 0.09);
            }
        if (clientMoveTick != m.warn()) return;
        double speed = Math.min(m.reach(), 14) * 0.07;
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36, x = Math.cos(a), z = Math.sin(a);
            level().addParticle(Dragonfall.glow(species), getX() + x, getY() + 0.25, getZ() + z, x * speed, 0.02, z * speed);
            if (i % 3 == 0) level().addParticle(breathDebris(), getX() + x * 2, getY() + 0.2, getZ() + z * 2, x * 0.2, 0.25, z * 0.2);
        }
        if (stage() >= 3 && level().getNearestPlayer(this, 24) != null) Dragonfall.shake.accept(2.5f);
    }

    private static float step(float value, boolean on) { return Math.clamp(value + (on ? 0.06f : -0.06f), 0f, 1f); }

    // ---------------------------------------------------------------- interaction, death, saving

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isCorpse()) {
            if (isSkeleton() || blood <= 0 || !stack.is(Items.GLASS_BOTTLE)) return InteractionResult.PASS;
            if (level() instanceof ServerLevel l) {
                blood--;
                stack.consume(1, player);
                ItemStack filled = new ItemStack(Content.item("dragon_blood"));
                if (!player.getInventory().add(filled)) spawnAtLocation(l, filled);
                playSound(SoundEvents.BOTTLE_FILL, 1f, 0.7f);
            }
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND || !isOwner(player)) return super.mobInteract(player, hand);
        boolean server = level() instanceof ServerLevel;
        if (stack.is(Content.DRAGON_MEAL) || stack.is(ItemTags.MEAT)) {
            if (server) {
                if (stack.is(Content.DRAGON_MEAL)) setDays(days() + 1); // Ice and Fire: one meal, one day of growth
                stack.consume(1, player); heal(20); hunger = Math.min(100, hunger + 20);
                ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 6, 0.6, 0.4, 0.6, 0);
                playSound(SoundEvents.GENERIC_EAT.value(), 1.5f, 0.6f);
            }
        } else if (stack.is(Content.DRAGON_STAFF)) {
            if (server) {
                command = (command + 1) % 3;
                act(command == SIT ? SLEEP : IDLE, 600);
                player.sendSystemMessage(Component.translatable("dragonfall.command." + command));
            }
        } else if (stack.isEmpty() && player.isShiftKeyDown()) {
            if (server) {
                player.sendSystemMessage(Component.translatable("dragonfall.info", stage(), days(), (int) getHealth(), (int) getMaxHealth(), hunger));
                ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 3, 0.5, 0.2, 0.5, 0);
                playSound(SoundEvents.SNIFFER_HAPPY, 2f, 0.5f);
            }
        } else if (stack.isEmpty()) {
            if (server) {
                if (stage() < DragonStage.RIDE_STAGE) player.sendSystemMessage(Component.translatable("dragonfall.too_young"));
                else { command = WANDER; act(IDLE, 0); setTarget(null); player.startRiding(this); }
            }
        } else return super.mobInteract(player, hand);
        return InteractionResult.SUCCESS;
    }

    @Override public void die(DamageSource source) {
        if (!(level() instanceof ServerLevel l) || looted) { super.die(source); return; }
        // the body stays in the world so it can be harvested
        setHealth(1);
        entityData.set(CORPSE, 1);
        entityData.set(MOVE, 0); entityData.set(GLOW, 0); sky = null;
        entityData.set(ACTION, IDLE);
        setTarget(null); getNavigation().stop(); setPersistenceRequired();
        blood = stage() * 2;
        playSound(SoundEvents.ENDER_DRAGON_DEATH, 1.5f, 1.2f);
        ExperienceOrb.award(l, position(), stage() * 40);
        looted = true;
        ejectPassengers();
        setNoGravity(false);
        int stage = stage();
        drop(l, species.id + "_scale", stage * 4 + getRandom().nextInt(stage * 2 + 1));
        drop(l, "dragon_flesh", stage * 2);
        if (stage >= 3) drop(l, species.id + "_heart", 1);
        if (stage >= 4) drop(l, "dragon_skull", 1);
        if (stage >= DragonStage.EGG_STAGE && wild) drop(l, species.id + "_dragon_egg", 1);
    }

    private void drop(ServerLevel l, String item, int count) {
        if (count > 0) spawnAtLocation(l, new ItemStack(Content.item(item), count));
    }

    @Override protected void tickDeath() {
        if (++deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved()) remove(Entity.RemovalReason.KILLED);
        if (level().isClientSide() && deathTime % 4 == 0)
            level().addParticle(Dragonfall.glow(species), getRandomX(1), getY() + 0.5, getRandomZ(1), 0, 0.08, 0);
    }

    @Override public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return !isTamed() && !nestBuilt; }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Corpse", entityData.get(CORPSE)); out.putInt("Blood", blood);
        out.putString("DragonOwner", entityData.get(OWNER)); out.putInt("Days", days()); out.putInt("AgeTicks", ageTicks);
        out.putInt("Command", command); out.putInt("Hunger", hunger); out.putBoolean("NestBuilt", nestBuilt); out.putBoolean("Wild", wild);
        if (home != null) { out.putBoolean("HasHome", true); out.putInt("HomeX", home.getX()); out.putInt("HomeY", home.getY()); out.putInt("HomeZ", home.getZ()); }
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        entityData.set(OWNER, in.getStringOr("DragonOwner", ""));
        entityData.set(CORPSE, in.getIntOr("Corpse", 0)); blood = in.getIntOr("Blood", 0);
        float health = getHealth();
        setDays(in.getIntOr("Days", 75));
        setHealth(Math.min(health, getMaxHealth()));
        ageTicks = in.getIntOr("AgeTicks", 0); command = in.getIntOr("Command", WANDER); hunger = in.getIntOr("Hunger", 100);
        nestBuilt = in.getBooleanOr("NestBuilt", false); wild = in.getBooleanOr("Wild", !isTamed());
        if (in.getBooleanOr("HasHome", false)) home = new BlockPos(in.getIntOr("HomeX", 0), in.getIntOr("HomeY", 64), in.getIntOr("HomeZ", 0));
        if (command == SIT) act(SLEEP, 600);
        setNoGravity(false);
    }
}
