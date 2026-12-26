package dev.dragonfall;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Weapon extends Item {
    public enum Ability {
        DASH(80, 6), FIRE_RING(160, 8), FROST_LANCE(120, 9), CHAIN(140, 7), QUAKE(200, 12), CLEAVE(100, 10), SANDSTORM(160, 7), TIDAL_WAVE(140, 9), VOID_PULL(180, 11);
        final int cooldown; final float damage;
        Ability(int cooldown, float damage) { this.cooldown = cooldown; this.damage = damage; }
    }
    private final Ability ability;
    public Weapon(Properties p, Ability ability) { super(p); this.ability = ability; }

    private ParticleOptions fx() {
        return switch (ability) {
            case FIRE_RING -> Dragonfall.glow(Species.EMBER);
            case FROST_LANCE -> Dragonfall.glow(Species.FROST);
            case CHAIN -> Dragonfall.glow(Species.STORM);
            case QUAKE -> Dragonfall.glow(Species.MOSS);
            case SANDSTORM -> Dragonfall.glow(Species.SAND);
            case TIDAL_WAVE -> Dragonfall.glow(Species.TIDE);
            case VOID_PULL -> Dragonfall.glow(Species.VOID);
            default -> ParticleTypes.END_ROD;
        };
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
        player.getCooldowns().addCooldown(stack, ability.cooldown);
        player.swing(hand, SwingAnimation.DEFAULT, true);
        if (level.isClientSide()) Dragonfall.shake.accept(ability == Ability.QUAKE ? 5f : 2.5f);
        if (level instanceof ServerLevel l) cast(l, player);
        return InteractionResult.SUCCESS;
    }

    private void cast(ServerLevel l, Player p) {
        Vec3 look = p.getLookAngle(), at = p.position().add(0, 1, 0);
        switch (ability) {
            case DASH -> { launch(p, look.x * 1.7, 0.3, look.z * 1.7); ring(l, at, 24, 0.3); area(l, p, at.add(look.scale(2)), 3, null); }
            case FIRE_RING -> { ring(l, p.position().add(0, 0.3, 0), 64, 0.7); ring(l, at, 32, 0.4); area(l, p, at, 5, e -> e.igniteForSeconds(5)); }
            case FROST_LANCE -> {
                for (double d = 1; d < 14; d += 0.5) {
                    Vec3 c = p.getEyePosition().add(look.scale(d));
                    l.sendParticles(fx(), c.x, c.y - 0.2, c.z, 5, 0.15, 0.15, 0.15, 0.02);
                    if (d % 2 == 0) area(l, p, c, 1.5, e -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3)));
                }
            }
            case CHAIN -> {
                Vec3 from = at; int hits = 0;
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(10), e -> foe(p, e) && p.hasLineOfSight(e))) {
                    Vec3 to = e.getBoundingBox().getCenter();
                    for (int i = 0; i <= 12; i++) {
                        Vec3 c = from.lerp(to, i / 12.0);
                        l.sendParticles(fx(), c.x, c.y, c.z, 2, 0.12, 0.12, 0.12, 0);
                    }
                    e.hurtServer(l, l.damageSources().playerAttack(p), ability.damage);
                    l.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 12, 0.3, 0.4, 0.3, 0.4);
                    from = to;
                    if (++hits == 5) break;
                }
            }
            case QUAKE -> {
                for (int r = 1; r <= 3; r++) ring(l, p.position().add(0, 0.2, 0), 20 * r, 0.2 * r);
                l.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.5, p.getZ(), 6, 2, 0.2, 2, 0);
                area(l, p, at, 6, e -> { e.push(0, 0.8, 0); e.syncVelocity = true; });
            }
            case SANDSTORM -> {
                for (int i = 0; i < 3; i++) ring(l, p.position().add(0, 0.3 + i * 0.7, 0), 40, 0.5 - i * 0.1);
                area(l, p, at, 6, e -> e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0)));
            }
            case TIDAL_WAVE -> {
                Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
                for (int d = 2; d <= 10; d += 2) {
                    Vec3 c = p.position().add(flat.scale(d)).add(0, 0.6, 0);
                    ring(l, c, 24, 0.25);
                    l.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, 40, 1.2, 0.4, 1.2, 0.2);
                    area(l, p, c, 2, e -> { e.clearFire(); e.push(flat.x * 1.2, 0.4, flat.z * 1.2); e.syncVelocity = true; });
                }
            }
            case VOID_PULL -> {
                Vec3 c = at.add(look.scale(6));
                ring(l, c, 48, 0.3); l.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 120, 0.5, 0.5, 0.5, 1.2);
                area(l, p, c, 7, e -> {
                    Vec3 pull = c.subtract(e.position()).normalize().scale(1.1);
                    e.push(pull.x, pull.y + 0.2, pull.z); e.syncVelocity = true;
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                });
            }
            case CLEAVE -> {
                for (int i = -6; i <= 6; i++) {
                    Vec3 c = at.add(look.yRot(i * 0.18f).scale(3));
                    l.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                    l.sendParticles(fx(), c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0.05);
                }
                area(l, p, at.add(look.scale(2)), 3.5, e -> e.knockback(1.2, -look.x, -look.z, l.damageSources().playerAttack(p), 0.0f));
            }
        }
        l.playSound(null, p.getX(), p.getY(), p.getZ(), switch (ability) {
            case FIRE_RING -> SoundEvents.BLAZE_SHOOT; case FROST_LANCE -> SoundEvents.GLASS_BREAK;
            case CHAIN -> SoundEvents.TRIDENT_THUNDER.value(); case QUAKE -> SoundEvents.GENERIC_EXPLODE.value();
            default -> SoundEvents.PLAYER_ATTACK_SWEEP;
        }, SoundSource.PLAYERS, 1.2f, 0.85f);
    }

    static boolean foe(Player p, LivingEntity e) {
        return e != p && !(e instanceof DragonEntity d && d.isOwner(p)) && !(e instanceof Creature c && c.isOwner(p))
                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    static void launch(Player p, double x, double y, double z) { p.setDeltaMovement(x, y, z); p.syncVelocity = true; }

    private void ring(ServerLevel l, Vec3 c, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            l.sendParticles(fx(), c.x, c.y, c.z, 0, Math.cos(a), 0.04, Math.sin(a), speed);
        }
    }

    private void area(ServerLevel l, Player p, Vec3 c, double r, java.util.function.Consumer<LivingEntity> extra) {
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(r), e -> foe(p, e))) {
            e.hurtServer(l, l.damageSources().playerAttack(p), ability.damage);
            if (extra != null) extra.accept(e);
        }
    }

    @Override public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (target.level() instanceof ServerLevel l) {
            l.sendParticles(fx(), target.getX(), target.getY(0.6), target.getZ(), 16, 0.3, 0.3, 0.3, 0.2);
            l.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 8, 0.2, 0.2, 0.2, 0.4);
            if (ability == Ability.FIRE_RING) target.igniteForSeconds(3);
            if (ability == Ability.FROST_LANCE) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
        }
        super.hurtEnemy(stack, target, attacker);
    }
}
