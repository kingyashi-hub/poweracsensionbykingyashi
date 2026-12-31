package com.kingyashi.powerascension;

import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Hand-made skills that follow the design spec. Powers not listed here use the basic ones. */
final class Custom {
    private static final class Job {
        final ServerPlayer p; final ServerLevel level; final int length; final IntConsumer step; int age;
        Job(ServerPlayer p, ServerLevel level, int length, IntConsumer step) {
            this.p = p; this.level = level; this.length = length; this.step = step;
        }
    }
    private static final List<Job> JOBS = new ArrayList<>();

    static void tick() {
        JOBS.removeIf(j -> {
            if (!j.p.isAlive() || j.p.hasDisconnected() || j.p.level() != j.level) return true;
            j.step.accept(j.age++);
            return j.age >= j.length;
        });
    }

    private static void run(ServerPlayer p, ServerLevel level, int ticks, IntConsumer step) {
        JOBS.add(new Job(p, level, ticks, step));
    }

    private static void fx(ServerLevel l, ParticleOptions type, Vec3 at, int count, double spread, double speed) {
        l.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    private static Vec3 around(Vec3 c, double angle, double r, double y) {
        return c.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
    }

    private static void strike(ServerLevel l, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l, EntitySpawnReason.TRIGGERED);
        if (bolt == null) return;
        bolt.setPos(at);
        bolt.setVisualOnly(true);
        l.addFreshEntity(bolt);
    }

    private static void hurt(ServerPlayer p, ServerLevel l, Vec3 at, double r, float damage) {
        for (LivingEntity e : Powers.targets(p, l, at, r)) e.hurtServer(l, l.damageSources().playerAttack(p), damage);
    }

    /** First target or wall along the player's aim. */
    private static Vec3 aim(ServerPlayer p, ServerLevel l) {
        Vec3 pos = p.getEyePosition(), step = p.getLookAngle().scale(0.5);
        for (int i = 0; i < 48; i++) {
            pos = pos.add(step);
            if (i > 2 && (!l.getBlockState(net.minecraft.core.BlockPos.containing(pos)).isAir()
                    || !Powers.targets(p, l, pos, 1).isEmpty())) break;
        }
        return pos;
    }

    static boolean cast(ServerPlayer p, ServerLevel l, int id, int slot) {
        Powers.Power power = Powers.ALL[id];
        Vec3 look = p.getLookAngle(), start = p.position();
        switch (id * 3 + slot) {
            case 1 -> { // Inferno Dash: burning trail
                p.setDeltaMovement(look.x * 2, 0.4, look.z * 2); p.hurtMarked = true;
                List<Vec3> trail = new ArrayList<>();
                run(p, l, 60, t -> {
                    if (t < 12) trail.add(p.position());
                    if (t % 5 == 0) for (Vec3 v : trail) { fx(l, ParticleTypes.FLAME, v.add(0, 0.2, 0), 5, 0.3, 0.02); hurt(p, l, v, 1.2, 3); }
                });
            }
            case 2 -> { // Solar Cataclysm: a sun forms overhead, then explodes
                Vec3 sun = start.add(0, 6, 0);
                run(p, l, 41, t -> {
                    if (t < 40) { fx(l, ParticleTypes.FLAME, sun, 40, 0.2 + t * 0.03, 0.01); Powers.dust(l, 0xFF9010, sun, 20, t * 0.03); return; }
                    fx(l, ParticleTypes.EXPLOSION_EMITTER, start.add(0, 1, 0), 3, 3, 0);
                    for (int r = 2; r <= 12; r += 2) Powers.ring(l, power, start, r);
                    fx(l, ParticleTypes.FLAME, sun, 600, 0.5, 0.6);
                    Powers.hit(p, l, power, start, 12, 30);
                });
            }
            case 4 -> { // Frozen Prison: ice pillars around one target
                Vec3 spot = aim(p, l);
                Powers.targets(p, l, spot, 2.5).stream().findFirst().ifPresent(e -> {
                    if (!e.hurtServer(l, l.damageSources().playerAttack(p), 4)) return;
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 9), p);
                    Vec3 c = e.position();
                    var ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
                    run(p, l, 80, t -> {
                        if (t % 4 == 0) for (int i = 0; i < 8; i++) for (double y = 0; y < 2.5; y += 0.5)
                            fx(l, ice, around(c, i * Math.PI / 4, 1.1, y), 2, 0.1, 0);
                        e.setTicksFrozen(200);
                    });
                });
            }
            case 5 -> // Absolute Zero: snowstorm field
                run(p, l, 120, t -> {
                    fx(l, ParticleTypes.SNOWFLAKE, start.add(0, 2, 0), 60, 4, 0.05);
                    if (t % 4 == 0) Powers.ring(l, power, start, 9);
                    if (t % 20 == 0) Powers.hit(p, l, power, start, 9, 5);
                });
            case 6 -> { // Lightning Bolt
                Vec3 spot = aim(p, l);
                strike(l, spot);
                Powers.hit(p, l, power, spot, 3, 12);
            }
            case 7 -> { // Thunder Step: speed with electric afterimages
                p.setDeltaMovement(look.x * 2.4, 0.35, look.z * 2.4); p.hurtMarked = true;
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 2));
                List<Vec3> images = new ArrayList<>();
                run(p, l, 30, t -> {
                    if (t % 3 == 0 && t < 18) images.add(p.position());
                    for (Vec3 v : images) fx(l, ParticleTypes.ELECTRIC_SPARK, v.add(0, 1, 0), 4, 0.35, 0);
                });
            }
            case 8 -> // Storm Emperor: strikes all around the player
                run(p, l, 100, t -> {
                    Vec3 me = p.position();
                    fx(l, ParticleTypes.ELECTRIC_SPARK, me.add(0, 1, 0), 30, 3, 0.1);
                    if (t % 10 != 0) return;
                    Vec3 spot = around(me, p.getRandom().nextDouble() * 6.28, 3 + p.getRandom().nextDouble() * 6, 0);
                    strike(l, spot);
                    for (LivingEntity e : Powers.targets(p, l, me, 9))
                        if (e.hurtServer(l, l.damageSources().playerAttack(p), 4)) strike(l, e.position());
                });
            case 9 -> { // Wind Cutter: flying crescent
                Vec3 eye = p.getEyePosition(), side = new Vec3(-look.z, 0, look.x).normalize();
                run(p, l, 20, t -> {
                    Vec3 c = eye.add(look.scale(1 + t * 1.2));
                    for (double k = -1.5; k <= 1.5; k += 0.25)
                        Powers.dust(l, power.c1(), c.add(side.scale(k)).subtract(look.scale(k * k * 0.4)), 1, 0);
                    hurt(p, l, c, 1.5, 8);
                });
            }
            case 10, 11 -> { // Cyclone travels forward; Sky Dominion stays around the player
                boolean domain = slot == 2;
                Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
                run(p, l, domain ? 120 : 60, t -> {
                    Vec3 c = domain ? start : start.add(flat.scale(2 + t * 0.2));
                    double size = domain ? 4 : 1;
                    for (int i = 0; i < 24; i++)
                        fx(l, ParticleTypes.CLOUD, around(c, t * 0.5 + i * 0.7, (0.4 + i * 0.09) * size, i * 0.2), 1, 0, 0);
                    if (domain) Powers.ring(l, power, c, 9);
                    if (t % 10 != 0) return;
                    for (LivingEntity e : Powers.targets(p, l, c, domain ? 9 : 2.5))
                        if (e.hurtServer(l, l.damageSources().playerAttack(p), domain ? 5 : 3)) {
                            e.setDeltaMovement(0, 0.8, 0); e.hurtMarked = true;
                        }
                });
            }
            default -> { return false; }
        }
        return true;
    }
}
