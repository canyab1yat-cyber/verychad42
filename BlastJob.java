package com.example.orbital.server;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Arrays;
import java.util.UUID;

/**
 * Поэтапное разрушение. Взрыв разбит на вертикальные колонки, отсортированные
 * по расстоянию от центра, поэтому волна идёт наружу. Каждая колонка проходится сверху вниз.
 */
public final class BlastJob implements Job {
    public static final int RADIUS = 100;
    /** Глубина кратера относительно радиуса: 1.0 — полная сфера, 0.0 — полусфера. */
    private static final double DEPTH = 0.45;
    private static final int BURN_RING = 8;

    private static final int MAX_CHANGES = 3000;
    private static final int MAX_CHECKS = 60_000;
    private static final long TIME_BUDGET_NANOS = 20_000_000L;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;

    private static final long[] COLUMNS = buildColumns(RADIUS + BURN_RING);

    final UUID owner;
    private final ServerWorld world;
    private final BlockPos center;
    private final Random random = Random.create();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();

    private int index;
    private boolean inColumn;
    private int x, z, y, minY;
    private double horizontalSq, radius;
    private WorldChunk chunk;

    @Override
    public UUID owner() {
        return owner;
    }

    BlastJob(ServerWorld world, BlockPos center, UUID owner) {
        this.world = world;
        this.center = center;
        this.owner = owner;
    }

    /** @return true, когда взрыв полностью завершён. */
    public boolean tick() {
        long start = System.nanoTime();
        int changes = 0;
        int checks = 0;

        while (changes < MAX_CHANGES && checks < MAX_CHECKS) {
            if ((checks & 63) == 0 && System.nanoTime() - start > TIME_BUDGET_NANOS) break;
            checks++;

            if (!inColumn) {
                if (index >= COLUMNS.length) return true;
                long packed = COLUMNS[index++];
                int dx = (short) (packed >> 16);
                int dz = (short) packed;
                x = center.getX() + dx;
                z = center.getZ() + dz;
                horizontalSq = dx * (double) dx + dz * (double) dz;
                // Рваный край: радиус плавно меняется от 86% до 100%.
                radius = RADIUS * (0.86 + 0.14 * noise(x / 9.0, z / 9.0));
                chunk = world.getChunk(x >> 4, z >> 4);
                if (horizontalSq > radius * radius) {
                    if (horizontalSq < (radius + BURN_RING) * (radius + BURN_RING) && ignite()) changes++;
                    continue;
                }
                double half = Math.sqrt(radius * radius - horizontalSq);
                y = Math.min(center.getY() + (int) half, world.getTopY() - 1);
                minY = Math.max(center.getY() - (int) (half * DEPTH), world.getBottomY());
                inColumn = true;
                continue;
            }

            if (y < minY) {
                inColumn = false;
                continue;
            }
            // Пустые секции 16x16x16 пропускаются целиком.
            if (chunk.getSection(chunk.getSectionIndex(y)).isEmpty()) {
                y = (y & ~15) - 1;
                continue;
            }

            pos.set(x, y, z);
            BlockState state = chunk.getBlockState(pos);
            y--;
            // Отрицательная твёрдость: бедрок, барьер, портал Края и т. п.
            if (state.isAir() || state.getHardness(world, pos) < 0) continue;

            double dy = pos.getY() - center.getY();
            if (dy < 0) dy /= DEPTH;
            double normalized = Math.sqrt(horizontalSq + dy * dy) / radius;

            if (state.hasBlockEntity()) {
                BlockEntity be = world.getBlockEntity(pos);
                if (be instanceof Clearable clearable) clearable.clear();
            }

            if (normalized > 0.955 && state.isOpaqueFullCube(world, pos)) {
                world.setBlockState(pos, scorched(), FLAGS);
                BlockPos above = pos.up();
                if (random.nextFloat() < 0.18f && world.getBlockState(above).isAir()) {
                    world.setBlockState(above, Blocks.FIRE.getDefaultState(), FLAGS);
                }
            } else {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            }
            changes++;
        }
        return false;
    }

    private BlockState scorched() {
        float roll = random.nextFloat();
        if (roll < 0.35f) return Blocks.MAGMA_BLOCK.getDefaultState();
        if (roll < 0.60f) return Blocks.OBSIDIAN.getDefaultState();
        return Blocks.BLACK_CONCRETE.getDefaultState();
    }

    private boolean ignite() {
        if (random.nextFloat() > 0.12f) return false;
        int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        BlockPos fire = new BlockPos(x, top, z);
        BlockState state = Blocks.FIRE.getDefaultState();
        if (!world.getBlockState(fire).isAir() || !state.canPlaceAt(world, fire)) return false;
        world.setBlockState(fire, state, FLAGS);
        return true;
    }

    private static double noise(double nx, double nz) {
        int ix = MathHelper.floor(nx), iz = MathHelper.floor(nz);
        double fx = nx - ix, fz = nz - iz;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        return MathHelper.lerp(fz,
                MathHelper.lerp(fx, hash(ix, iz), hash(ix + 1, iz)),
                MathHelper.lerp(fx, hash(ix, iz + 1), hash(ix + 1, iz + 1)));
    }

    private static double hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    /** Все (dx, dz) внутри круга, по возрастанию расстояния: distSq | dx | dz в одном long. */
    static long[] buildColumns(int r) {
        long[] tmp = new long[(2 * r + 1) * (2 * r + 1)];
        int n = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int d = dx * dx + dz * dz;
                if (d <= r * r) {
                    tmp[n++] = ((long) d << 32) | ((dx & 0xFFFFL) << 16) | (dz & 0xFFFFL);
                }
            }
        }
        long[] out = Arrays.copyOf(tmp, n);
        Arrays.sort(out);
        return out;
    }
}
