package com.example.orbital.server;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.util.UUID;

/** Выжженная чаша радиусом 100: волна от центра, колонка за колонкой, сверху вниз. */
final class ZeusCraterJob implements Job {
    private static final int RADIUS = 100;
    private static final int DEPTH = 28;
    private static final int CRUST = 3;
    private static final int MAX_CHANGES = 3000;
    private static final long BUDGET_NANOS = 20_000_000L;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    private static final long[] COLUMNS = BlastJob.buildColumns(RADIUS);

    private final UUID owner;
    private final ServerWorld world;
    private final BlockPos center;
    private final Random random = Random.create();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();

    private int index, x, z, y, floor, bottom;
    private boolean inColumn, crack;

    ZeusCraterJob(ServerWorld world, BlockPos center, UUID owner) {
        this.world = world;
        this.center = center;
        this.owner = owner;
    }

    @Override
    public UUID owner() {
        return owner;
    }

    @Override
    public boolean tick() {
        long start = System.nanoTime();
        int changes = 0, steps = 0;
        while (changes < MAX_CHANGES) {
            if ((steps++ & 63) == 0 && System.nanoTime() - start > BUDGET_NANOS) break;
            if (!inColumn) {
                if (index >= COLUMNS.length) return true;
                startColumn(COLUMNS[index++]);
                continue;
            }
            if (y < bottom) {
                inColumn = false;
                continue;
            }
            pos.set(x, y, z);
            y--;
            BlockState state = world.getBlockState(pos);
            if (state.isAir() || state.getHardness(world, pos) < 0) continue;
            if (state.hasBlockEntity()) {
                BlockEntity be = world.getBlockEntity(pos);
                if (be instanceof Clearable clearable) clearable.clear();
            }
            boolean crust = pos.getY() <= floor && state.isOpaqueFullCube(world, pos);
            world.setBlockState(pos, crust ? scorched(floor - pos.getY()) : Blocks.AIR.getDefaultState(), FLAGS);
            changes++;
            if (crust && pos.getY() == floor && !crack && random.nextFloat() < 0.07f) {
                BlockPos above = pos.up();
                if (world.getBlockState(above).isAir()) {
                    world.setBlockState(above, Blocks.FIRE.getDefaultState(), FLAGS);
                }
            }
        }
        return false;
    }

    private void startColumn(long packed) {
        int dx = (short) (packed >> 16);
        int dz = (short) packed;
        x = center.getX() + dx;
        z = center.getZ() + dz;
        double dist = Math.sqrt(dx * dx + dz * dz);
        // Рваный край.
        double edge = RADIUS - 5 + 5 * Math.sin(Math.atan2(dz, dx) * 13) * Math.sin(Math.atan2(dz, dx) * 7);
        if (dist > edge) return;

        // Раскалённые трещины: 11 извилистых лучей от центра.
        double angle = Math.atan2(dz, dx) + Math.sin(dist * 0.11) * 0.16;
        double spoke = Math.PI * 2 / 11;
        double off = Math.abs(angle - Math.round(angle / spoke) * spoke) * dist;
        crack = off < 1.1;

        world.getChunk(x >> 4, z >> 4);
        double k = dist / edge;
        int bowl = center.getY() - (int) Math.round(DEPTH * (1 - k * k)) + random.nextInt(2);
        int surface = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) - 1;
        floor = Math.min(bowl, surface);
        y = surface;
        bottom = Math.max(floor - CRUST + 1, world.getBottomY());
        inColumn = true;
    }

    private BlockState scorched(int depth) {
        if (crack && depth == 0) return Blocks.MAGMA_BLOCK.getDefaultState();
        float roll = random.nextFloat();
        Block block = roll < 0.25f ? Blocks.OBSIDIAN
                : roll < 0.45f ? Blocks.BLACK_CONCRETE
                : roll < 0.65f ? Blocks.BLACKSTONE
                : roll < 0.80f ? Blocks.SMOOTH_BASALT
                : roll < 0.93f ? Blocks.TUFF
                : Blocks.MAGMA_BLOCK;
        return block.getDefaultState();
    }
}
