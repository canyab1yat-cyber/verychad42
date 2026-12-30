package com.example.orbital.server;

import com.example.orbital.Weapon;
import com.example.orbital.net.Packets;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;

public final class StrikeManager {

    private static final class Strike {
        final int id;
        final UUID owner;
        final RegistryKey<World> world;
        final Vec3d target;
        final Weapon weapon;
        int age;

        Strike(int id, UUID owner, RegistryKey<World> world, Vec3d target, Weapon weapon) {
            this.weapon = weapon;
            this.id = id;
            this.owner = owner;
            this.world = world;
            this.target = target;
        }
    }

    private static final List<Strike> STRIKES = new ArrayList<>();
    private static final List<Job> JOBS = new ArrayList<>();
    private static final Map<UUID, Integer> GRACE = new HashMap<>();
    private static int nextId = 1;

    public static boolean start(ServerPlayerEntity player, Vec3d target, Weapon weapon) {
        UUID uuid = player.getUuid();
        if (STRIKES.stream().anyMatch(s -> s.owner.equals(uuid))
                || JOBS.stream().anyMatch(j -> j.owner().equals(uuid))) {
            return false;
        }
        ServerWorld world = player.getServerWorld();
        Strike strike = new Strike(nextId++, uuid, world.getRegistryKey(), target, weapon);
        STRIKES.add(strike);

        Packets.StrikeStart packet = new Packets.StrikeStart(strike.id, uuid, target, player.getEyePos(), weapon);
        for (ServerPlayerEntity viewer : world.getPlayers()) {
            if (viewer == player || viewer.getPos().squaredDistanceTo(target) < 512 * 512) {
                ServerPlayNetworking.send(viewer, packet);
            }
        }
        return true;
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StrikeManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STRIKES.clear();
            JOBS.clear();
            GRACE.clear();
        });

        // Неуязвимость без изменения флагов игрока: после сбоя или выхода ничего не "залипнет".
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof PlayerEntity)) return true;
            if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            return !isProtected(entity.getUuid());
        });

        ServerPlayNetworking.registerGlobalReceiver(Packets.CutsceneEnd.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            boolean real = STRIKES.stream().anyMatch(s ->
                    s.id == payload.strikeId() && s.owner.equals(player.getUuid()));
            if (real) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 20 * 30));
            }
        });
    }

    private static boolean isProtected(UUID uuid) {
        return GRACE.containsKey(uuid)
                || STRIKES.stream().anyMatch(s -> s.owner.equals(uuid))
                || JOBS.stream().anyMatch(j -> j.owner().equals(uuid));
    }

    private static void tick(MinecraftServer server) {
        GRACE.replaceAll((k, v) -> v - 1);
        GRACE.values().removeIf(v -> v <= 0);

        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            ServerWorld world = server.getWorld(s.world);
            if (world == null) {
                it.remove();
                continue;
            }
            s.age++;
            if (s.age == s.weapon.impact) {
                killEverything(world, s);
                BlockPos at = BlockPos.ofFloored(s.target);
                JOBS.add(s.weapon == Weapon.ZEUS
                        ? new ZeusCraterJob(world, at, s.owner)
                        : new BlastJob(world, at, s.owner));
            }
            if (s.age >= s.weapon.end) {
                GRACE.put(s.owner, 200);
                it.remove();
            }
        }

        // Одновременно обрабатывается один взрыв, чтобы бюджет тика не умножался.
        if (!JOBS.isEmpty() && JOBS.get(0).tick()) {
            Job done = JOBS.remove(0);
            GRACE.put(done.owner(), 200);
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(done.owner());
            if (owner != null) {
                owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200));
            }
        }
    }

    private static void killEverything(ServerWorld world, Strike s) {
        double r = BlastJob.RADIUS;
        Box box = new Box(s.target, s.target).expand(r);
        List<LivingEntity> victims = world.getEntitiesByClass(LivingEntity.class, box, e ->
                e.isAlive() && !e.getUuid().equals(s.owner)
                        && e.getPos().squaredDistanceTo(s.target) <= r * r);
        for (LivingEntity victim : victims) {
            if (victim instanceof MobEntity) {
                victim.kill();
            } else if (victim instanceof PlayerEntity) {
                // Другие игроки: обычный урон взрывом (креатив остаётся неуязвим).
                victim.damage(world.getDamageSources().explosion(null, null), 1000.0f);
            }
        }
    }

    private StrikeManager() {}
}
