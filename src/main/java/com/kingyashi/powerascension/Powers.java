package com.kingyashi.powerascension;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Powers {
    enum Move { DASH, BLINK, GUARD, PRISON, PULL, LIFT, FLY, REWIND, DECOY }

    record Power(String name, int c1, int c2, Holder<MobEffect> effect, Move move, String s1, String s2, String s3) {
        String skill(int i) { return i == 0 ? s1 : i == 1 ? s2 : s3; }
    }

    static final Power[] ALL = {
        new Power("Inferno", 0xC01010, 0x101010, null, Move.DASH, "Flame Burst", "Inferno Dash", "Solar Cataclysm"),
        new Power("Frostbite", 0x9FD8FF, 0xFFFFFF, MobEffects.SLOWNESS, Move.PRISON, "Ice Shard", "Frozen Prison", "Absolute Zero"),
        new Power("Thunder", 0x20A0FF, 0xFFE020, MobEffects.GLOWING, Move.DASH, "Lightning Bolt", "Thunder Step", "Storm Emperor"),
        new Power("Tempest", 0x20D080, 0xFFFFFF, MobEffects.LEVITATION, Move.LIFT, "Wind Cutter", "Cyclone", "Sky Dominion"),
        new Power("Terraform", 0x5A3A1A, 0x40E040, MobEffects.SLOWNESS, Move.GUARD, "Rock Fist", "Earth Wall", "Worldbreaker"),
        new Power("Shadow", 0x101010, 0x8020C0, MobEffects.DARKNESS, Move.BLINK, "Shadow Bolt", "Shadow Shift", "Eclipse Domain"),
        new Power("Celestial", 0xFFFFFF, 0xFFD040, MobEffects.GLOWING, Move.FLY, "Star Ray", "Solar Wings", "Heaven's Judgment"),
        new Power("Void", 0x080008, 0x401060, MobEffects.BLINDNESS, Move.BLINK, "Void Orb", "Rift Gate", "Dimension Collapse"),
        new Power("Chronos", 0x3060E0, 0xE0B030, MobEffects.SLOWNESS, Move.REWIND, "Time Pulse", "Rewind", "Time Lock"),
        new Power("Gravity", 0x7030B0, 0x101010, MobEffects.LEVITATION, Move.PULL, "Gravity Pull", "Zero Gravity", "Singularity"),
        new Power("Nature", 0x30A030, 0xD0C040, MobEffects.POISON, Move.GUARD, "Vine Whip", "Forest Guardian", "Ancient Forest"),
        new Power("Blood", 0x900018, 0x101010, MobEffects.WITHER, Move.PRISON, "Crimson Slash", "Blood Mark", "Blood Dominion"),
        new Power("Crystal", 0x6060FF, 0xC0C0D0, MobEffects.WEAKNESS, Move.GUARD, "Crystal Spike", "Crystal Armor", "Crystal Cataclysm"),
        new Power("Tidal", 0x1040C0, 0x30D0C0, MobEffects.SLOWNESS, Move.PULL, "Water Spear", "Tsunami Wall", "Ocean Wrath"),
        new Power("Soul", 0x30E0E0, 0xFFFFFF, MobEffects.WITHER, Move.GUARD, "Soul Bolt", "Spirit Guardian", "Soul Awakening"),
        new Power("Metal", 0xB0B0B8, 0x405070, MobEffects.WEAKNESS, Move.GUARD, "Steel Shard", "Iron Fortress", "Metal Overlord"),
        new Power("Illusion", 0xA040E0, 0xFF40C0, MobEffects.NAUSEA, Move.DECOY, "Phantom Image", "Mirror Realm", "Reality Mirage"),
        new Power("Dragon", 0x900018, 0xE0B030, MobEffects.WEAKNESS, Move.GUARD, "Dragon Breath", "Dragon Form", "Dragon Sovereign"),
        new Power("Sonic", 0x20E0FF, 0x2060FF, MobEffects.NAUSEA, Move.LIFT, "Sound Burst", "Resonance", "Sonic Rupture"),
        new Power("Chaos", 0xC01040, 0x8020C0, null, Move.BLINK, "Chaos Orb", "Chaos Rift", "Absolute Chaos")
    };

    /** Vanilla particle and sound that give each power its look. Same order as ALL. */
    private static final SimpleParticleType[] PARTICLE = {
        ParticleTypes.FLAME,
        ParticleTypes.SNOWFLAKE,
        ParticleTypes.ELECTRIC_SPARK,
        ParticleTypes.CLOUD,
        ParticleTypes.CRIT,
        ParticleTypes.LARGE_SMOKE,
        ParticleTypes.END_ROD,
        ParticleTypes.REVERSE_PORTAL,
        ParticleTypes.ENCHANT,
        ParticleTypes.PORTAL,
        ParticleTypes.HAPPY_VILLAGER,
        ParticleTypes.DAMAGE_INDICATOR,
        ParticleTypes.END_ROD,
        ParticleTypes.SPLASH,
        ParticleTypes.SOUL_FIRE_FLAME,
        ParticleTypes.CRIT,
        ParticleTypes.WITCH,
        ParticleTypes.FLAME,
        ParticleTypes.SONIC_BOOM,
        ParticleTypes.WITCH
    };
    private static final net.minecraft.sounds.SoundEvent[] SOUND = {
        SoundEvents.BLAZE_SHOOT,
        SoundEvents.GLASS_BREAK,
        SoundEvents.LIGHTNING_BOLT_THUNDER,
        SoundEvents.BREEZE_SHOOT,
        SoundEvents.STONE_BREAK,
        SoundEvents.ENDERMAN_TELEPORT,
        SoundEvents.BEACON_ACTIVATE,
        SoundEvents.PORTAL_TRIGGER,
        SoundEvents.BELL_RESONATE,
        SoundEvents.RESPAWN_ANCHOR_CHARGE,
        SoundEvents.GRASS_BREAK,
        SoundEvents.WITHER_SHOOT,
        SoundEvents.AMETHYST_BLOCK_CHIME,
        SoundEvents.PLAYER_SPLASH_HIGH_SPEED,
        SoundEvents.EVOKER_CAST_SPELL,
        SoundEvents.ANVIL_LAND,
        SoundEvents.ILLUSIONER_CAST_SPELL,
        SoundEvents.ENDER_DRAGON_GROWL,
        SoundEvents.WARDEN_SONIC_BOOM,
        SoundEvents.WITHER_SHOOT
    };

    private static final int[] COOLDOWN = { 100, 240, 1200 };
    private static final Map<UUID, long[]> READY = new HashMap<>();
    private static final Map<UUID, Deque<Spot>> HISTORY = new HashMap<>();
    private record Spot(ServerLevel level, Vec3 pos) {}

    static void cast(ServerPlayer p, int slot) {
        int id = Progress.power(p);
        if (id < 0 || slot < 0 || slot > 2 || !p.isAlive() || p.isSpectator()) return;
        if (Progress.get(p).done() < slot * 20) { bar(p, "§7Unlocks at Stage " + (slot + 1)); return; }
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getServer().getTickCount();
        long[] ready = READY.computeIfAbsent(p.getUUID(), k -> new long[3]);
        if (now < ready[slot]) { bar(p, "§7Cooldown " + ((ready[slot] - now) / 20 + 1) + "s"); return; }
        ready[slot] = now + COOLDOWN[slot];
        Power power = ALL[id];
        bar(p, "§l" + power.skill(slot));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SOUND[id], SoundSource.PLAYERS, 1.5f, 1.4f - slot * 0.4f);
        if (Custom.cast(p, level, id, slot)) return;
        if (slot == 0) bolt(p, level, power);
        else if (slot == 1) move(p, level, power);
        else {
            for (int r = 2; r <= 10; r += 2) ring(level, power, p.position(), r);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 2, p.getZ(), 1, 0, 0, 0, 0);
            hit(p, level, power, p.position(), 10, 26);
        }
    }

    private static void bar(ServerPlayer p, String text) { p.displayClientMessage(Component.literal(text), true); }

    static void dust(ServerLevel level, int color, Vec3 at, int count, double spread) {
        level.sendParticles(new DustParticleOptions(color, 1.4f), at.x, at.y, at.z, count, spread, spread, spread, 0);
    }

    private static SimpleParticleType particle(Power power) {
        return PARTICLE[Arrays.asList(ALL).indexOf(power)];
    }

    static void ring(ServerLevel level, Power power, Vec3 c, double r) {
        // sonic boom is large, so show only a few of them
        int gap = particle(power) == ParticleTypes.SONIC_BOOM ? 90 : 24;
        for (int a = 0; a < 360; a += gap) {
            double x = c.x + Math.cos(Math.toRadians(a)) * r, z = c.z + Math.sin(Math.toRadians(a)) * r;
            level.sendParticles(particle(power), x, c.y + 0.8, z, 1, 0.1, 0.3, 0.1, 0.02);
        }
        for (int a = 0; a < 360; a += 12)
            dust(level, a % 24 == 0 ? power.c1() : power.c2(),
                    c.add(Math.cos(Math.toRadians(a)) * r, 0.4, Math.sin(Math.toRadians(a)) * r), 2, 0.15);
    }

    private static void bolt(ServerPlayer p, ServerLevel level, Power power) {
        Vec3 pos = p.getEyePosition(), look = p.getLookAngle();
        for (int i = 0; i < 48; i++) {
            pos = pos.add(look.scale(0.5));
            dust(level, i % 2 == 0 ? power.c1() : power.c2(), pos, 4, 0.12);
            if (i % 4 == 0) level.sendParticles(particle(power), pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.01);
            if (i > 2 && (!level.getBlockState(BlockPos.containing(pos)).isAir() || !targets(p, level, pos, 1).isEmpty())) break;
        }
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 2, 0.4, 0.4, 0.4, 0);
        hit(p, level, power, pos, 3, 10);
    }

    private static void move(ServerPlayer p, ServerLevel level, Power power) {
        Vec3 look = p.getLookAngle();
        ring(level, power, p.position(), 2);
        switch (power.move()) {
            case DASH -> { p.setDeltaMovement(look.x * 2, 0.4, look.z * 2); p.hurtMarked = true; }
            case BLINK -> {
                Vec3 step = Vec3.ZERO;
                for (double d = 0.5; d <= 10; d += 0.5) {
                    if (!level.noCollision(p, p.getBoundingBox().move(look.scale(d)))) break;
                    step = look.scale(d);
                }
                Vec3 to = p.position().add(step);
                p.teleportTo(to.x, to.y, to.z);
            }
            case GUARD -> { self(p, MobEffects.RESISTANCE, 160, 2); self(p, MobEffects.REGENERATION, 100, 1); }
            case FLY -> { self(p, MobEffects.LEVITATION, 30, 4); self(p, MobEffects.SLOW_FALLING, 200, 0); }
            case DECOY -> { self(p, MobEffects.INVISIBILITY, 120, 0); self(p, MobEffects.SPEED, 120, 1); }
            case REWIND -> {
                Deque<Spot> past = HISTORY.get(p.getUUID());
                Spot old = past == null ? null : past.peekFirst();
                if (old != null && old.level() == level) p.teleportTo(old.pos().x, old.pos().y, old.pos().z);
            }
            case PRISON -> {
                for (LivingEntity e : targets(p, level, p.position().add(look.scale(6)), 4))
                    if (e.hurtServer(level, level.damageSources().playerAttack(p), 4)) {
                        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 5), p);
                        ring(level, power, e.position(), 1);
                    }
            }
            case PULL, LIFT -> {
                for (LivingEntity e : targets(p, level, p.position(), 8))
                    if (e.hurtServer(level, level.damageSources().playerAttack(p), 2)) {
                        Vec3 v = power.move() == Move.LIFT ? new Vec3(0, 1.1, 0)
                                : p.position().subtract(e.position()).normalize().scale(1.2);
                        e.setDeltaMovement(v);
                        e.hurtMarked = true;
                    }
            }
        }
    }

    private static void self(ServerPlayer p, Holder<MobEffect> effect, int ticks, int amp) {
        p.addEffect(new MobEffectInstance(effect, ticks, amp));
    }

    static List<LivingEntity> targets(ServerPlayer p, ServerLevel level, Vec3 at, double r) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e != p && e.isAlive());
    }

    static void hit(ServerPlayer p, ServerLevel level, Power power, Vec3 at, double r, float damage) {
        for (LivingEntity e : targets(p, level, at, r))
            if (e.hurtServer(level, level.damageSources().playerAttack(p), damage)) {
                if (power.effect() != null) e.addEffect(new MobEffectInstance(power.effect(), 80, 1), p);
                else e.igniteForSeconds(4);
            }
    }

    static void aura(ServerPlayer p, int id, long tick) {
        ServerLevel level = (ServerLevel) p.level();
        double a = tick * 0.35;
        for (int side = 0; side < 2; side++)
            dust(level, ALL[id].c1(), p.position().add(Math.cos(a + side * Math.PI) * 0.7, 1.1, Math.sin(a + side * Math.PI) * 0.7), 1, 0);
        dust(level, ALL[id].c2(), p.position().add(0, 0.8, 0), 2, 0.35);
        if (tick % 16 == 0 && PARTICLE[id] != ParticleTypes.SONIC_BOOM)
            level.sendParticles(PARTICLE[id], p.getX(), p.getY() + 1, p.getZ(), 2, 0.4, 0.5, 0.4, 0.01);
        if (tick % 20 == 0) {
            Deque<Spot> past = HISTORY.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
            past.addLast(new Spot(level, p.position()));
            if (past.size() > 6) past.removeFirst();
        }
    }
}
