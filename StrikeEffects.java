package com.example.orbital.client;

import com.example.orbital.OrbitalMod;
import com.example.orbital.Timeline;
import com.example.orbital.Weapon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Звуки и частицы по временной шкале. */
final class StrikeEffects {
    private static final Random RANDOM = Random.create();

    static void tick(MinecraftClient client, ClientStrike s) {
        ClientWorld world = client.world;
        int t = s.age;
        boolean own = s.owner.equals(client.player.getUuid());
        // Стрелок слышит всё на полной громкости, остальные — по расстоянию.
        float volume = own ? 1.0f
                : (float) Math.max(0, 1 - Math.sqrt(client.player.squaredDistanceTo(s.target)) / 400);

        if (s.weapon == Weapon.ZEUS) {
            zeus(client, s, own, volume);
            return;
        }
        if (t == 1) play(client, OrbitalMod.UFO_ARRIVE, 1.0f, volume);
        if (t >= Timeline.COCKPIT_IN && t < Timeline.PRESS && t % 6 == 0) {
            play(client, OrbitalMod.CONSOLE_BEEP, t % 12 == 0 ? 1.4f : 1.0f, volume * 0.6f);
        }
        if (t == Timeline.PRESS) play(client, OrbitalMod.BUTTON_PRESS, 1.0f, volume);
        if (t > Timeline.PRESS && t < Timeline.PULL_OUT && t % 6 == 0) {
            play(client, OrbitalMod.ALARM, t % 12 == 0 ? 1.0f : 0.75f, volume);
        }
        if (t >= Timeline.PULL_OUT && t < Timeline.BEAM && t % 5 == 0) {
            // Нарастающий гул: тон растёт.
            play(client, OrbitalMod.LASER_CHARGE, 0.5f + (t - Timeline.PULL_OUT) / 30.0f, volume);
        }
        if (t == Timeline.BEAM) play(client, OrbitalMod.LASER_FIRE, 1.0f, volume);
        if (t == Timeline.IMPACT) play(client, OrbitalMod.BLAST, 1.0f, volume);
        if (t == Timeline.IMPACT + 12) play(client, OrbitalMod.BLAST, 0.7f, volume * 0.8f);

        // Портальные частицы при прилёте.
        if (t < 30) {
            Vec3d p = s.ufo.add(s.arrivalOffset(t));
            for (int i = 0; i < 40; i++) {
                spawn(world, ParticleTypes.END_ROD, p.add(spread(14), spread(3), spread(14)),
                        new Vec3d(spread(0.3), spread(0.1), spread(0.3)));
                spawn(world, ParticleTypes.REVERSE_PORTAL, p.add(spread(10), spread(4), spread(10)), Vec3d.ZERO);
            }
        }
        // Энергия стягивается к излучателю.
        if (t >= Timeline.PULL_OUT && t < Timeline.BEAM) {
            Vec3d center = s.ufo.add(0, -3.7, 0);
            for (int i = 0; i < 20; i++) {
                Vec3d off = new Vec3d(spread(2), spread(2), spread(2)).normalize().multiply(14);
                spawn(world, ParticleTypes.END_ROD, center.add(off), off.multiply(-0.085));
            }
        }
        if (t == Timeline.IMPACT) {
            for (int i = 0; i < 80; i++) {
                spawn(world, ParticleTypes.EXPLOSION_EMITTER, s.target.add(spread(45), spread(8), spread(45)), Vec3d.ZERO);
            }
        }
        // Облако дыма и огня: столб и "шляпка гриба".
        if (t >= Timeline.IMPACT && t < Timeline.IMPACT + 180) {
            double age = t - Timeline.IMPACT;
            double capY = Math.min(70, age * 0.8);
            for (int i = 0; i < 25; i++) {
                spawn(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                        s.target.add(spread(6), RANDOM.nextDouble() * capY, spread(6)), new Vec3d(0, 0.08, 0));
                double a = RANDOM.nextDouble() * Math.PI * 2;
                double r = RANDOM.nextDouble() * Math.min(30, 8 + age * 0.3);
                spawn(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                        s.target.add(Math.cos(a) * r, capY + spread(6), Math.sin(a) * r),
                        new Vec3d(Math.cos(a) * 0.05, 0.02, Math.sin(a) * 0.05));
            }
            for (int i = 0; i < 30; i++) {
                spawn(world, ParticleTypes.FLAME, s.target.add(spread(30), spread(10), spread(30)),
                        new Vec3d(spread(0.4), RANDOM.nextDouble() * 0.6, spread(0.4)));
                spawn(world, ParticleTypes.LARGE_SMOKE, s.target.add(spread(50), spread(12), spread(50)),
                        new Vec3d(0, 0.1, 0));
            }
        }
    }

    private static void zeus(MinecraftClient client, ClientStrike s, boolean own, float volume) {
        ClientWorld world = client.world;
        int t = s.age;
        float scene = own && !s.skipped ? 1 : 0; // космические сцены слышит только стрелок
        if (t == 1) play(client, OrbitalMod.ZEUS_SHOT, 1.2f, volume);
        if (t >= Timeline.Z_ALARM && t < Timeline.Z_LEAVE && t % 7 == 0) {
            play(client, OrbitalMod.ZEUS_ALARM, t % 14 == 0 ? 1.2f : 0.8f, scene);
        }
        if (t == Timeline.Z_WAKE) play(client, OrbitalMod.ZEUS_WAKE, 0.7f, scene);
        if (t == Timeline.Z_LEAVE || t == Timeline.Z_FLIGHT + 6) play(client, OrbitalMod.ZEUS_FLIGHT, 0.6f, scene);
        if (t >= Timeline.Z_ORBIT && t < Timeline.Z_THROW && t % 9 == 0) {
            play(client, OrbitalMod.ZEUS_CHARGE, 0.5f + (t - Timeline.Z_ORBIT) / 60.0f, scene);
        }
        if (t == Timeline.Z_THROW) play(client, OrbitalMod.ZEUS_STRIKE, 1.2f, scene);
        if (t == Timeline.ZEUS_IMPACT) {
            play(client, OrbitalMod.ZEUS_STRIKE, 0.6f, volume);
            play(client, OrbitalMod.BLAST, 0.5f, volume);
        }
        if (t > Timeline.ZEUS_IMPACT && t < Timeline.ZEUS_IMPACT + 100 && t % 14 == 0) {
            play(client, OrbitalMod.ZEUS_STRIKE, 0.9f + RANDOM.nextFloat() * 0.4f, volume * 0.6f);
        }
        if (t >= Timeline.ZEUS_IMPACT && t < Timeline.ZEUS_IMPACT + 140) {
            for (int i = 0; i < 24; i++) {
                double a = RANDOM.nextDouble() * Math.PI * 2, r = Math.sqrt(RANDOM.nextDouble()) * 80;
                Vec3d p = s.target.add(Math.cos(a) * r, spread(8), Math.sin(a) * r);
                spawn(world, ParticleTypes.ELECTRIC_SPARK, p, new Vec3d(spread(0.5), 0.4, spread(0.5)));
                if (i < 8) spawn(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, p, new Vec3d(0, 0.07, 0));
                if (i < 6) spawn(world, ParticleTypes.FLAME, p, new Vec3d(0, 0.15, 0));
            }
        }
    }

    private static double spread(double half) {
        return (RANDOM.nextDouble() * 2 - 1) * half;
    }

    private static void spawn(ClientWorld world, ParticleEffect type, Vec3d p, Vec3d v) {
        world.addImportantParticle(type, true, p.x, p.y, p.z, v.x, v.y, v.z);
    }

    private static void play(MinecraftClient client, SoundEvent sound, float pitch, float volume) {
        if (volume > 0.01f) {
            client.getSoundManager().play(PositionedSoundInstance.master(sound, pitch, volume));
        }
    }
}
