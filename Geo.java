package com.example.orbital.client;

import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Мини-библиотека процедурной геометрии: всё состоит из цветных квадов. Цвета в ARGB. */
public final class Geo {
    private final BufferBuilder buffer;
    public final MatrixStack matrices;
    /** true — добавить простое освещение граней. */
    private final boolean shade;

    public Geo(MatrixStack matrices, boolean shade) {
        this.matrices = matrices;
        this.shade = shade;
        this.buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
    }

    public void draw() {
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    public static int alpha(int argb, double a) {
        return (argb & 0xFFFFFF) | (MathHelper.clamp((int) (a * 255), 0, 255) << 24);
    }

    private void vertex(Matrix4f m, Vec3d p, int argb) {
        buffer.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
    }

    private int lit(int argb, Vec3d a, Vec3d b, Vec3d c, Vec3d d) {
        if (!shade) return argb;
        Vec3d n = c.subtract(a).crossProduct(d.subtract(b)).normalize();
        double k = 0.55 + 0.45 * Math.abs(n.x * 0.35 + n.y * 0.85 + n.z * 0.4);
        k = Math.min(k, 1.0);
        int r = (int) ((argb >> 16 & 255) * k);
        int g = (int) ((argb >> 8 & 255) * k);
        int bl = (int) ((argb & 255) * k);
        return (argb & 0xFF000000) | r << 16 | g << 8 | bl;
    }

    public void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int argb) {
        Matrix4f m = matrices.peek().getPositionMatrix();
        int color = lit(argb, a, b, c, d);
        vertex(m, a, color);
        vertex(m, b, color);
        vertex(m, c, color);
        vertex(m, d, color);
    }

    /** Параллелепипед по центру и полным размерам. */
    public void box(double x, double y, double z, double sx, double sy, double sz, int c) {
        double x0 = x - sx / 2, x1 = x + sx / 2, y0 = y - sy / 2, y1 = y + sy / 2, z0 = z - sz / 2, z1 = z + sz / 2;
        Vec3d a = new Vec3d(x0, y0, z0), b = new Vec3d(x1, y0, z0), cc = new Vec3d(x1, y0, z1), d = new Vec3d(x0, y0, z1);
        Vec3d e = new Vec3d(x0, y1, z0), f = new Vec3d(x1, y1, z0), g = new Vec3d(x1, y1, z1), h = new Vec3d(x0, y1, z1);
        quad(a, b, cc, d, c);
        quad(e, h, g, f, c);
        quad(a, e, f, b, c);
        quad(d, cc, g, h, c);
        quad(a, d, h, e, c);
        quad(b, f, g, cc, c);
    }

    private static Vec3d ring(double radius, double y, double angle) {
        return new Vec3d(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    /** Кольцевой сегмент между двумя окружностями (конус, цилиндр или диск). */
    public void band(double r0, double y0, double r1, double y1, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2 * i / segments, b = Math.PI * 2 * (i + 1) / segments;
            quad(ring(r0, y0, a), ring(r1, y1, a), ring(r1, y1, b), ring(r0, y0, b), color);
        }
    }

    /** Эллипсоид; vMin = 0 даёт только верхний купол, -1 — полный. */
    public void ellipsoid(Vec3d c, double rx, double ry, double rz, int seg, int stacks, double vMin, int color) {
        double start = Math.asin(vMin);
        for (int j = 0; j < stacks; j++) {
            double p0 = start + (Math.PI / 2 - start) * j / stacks;
            double p1 = start + (Math.PI / 2 - start) * (j + 1) / stacks;
            for (int i = 0; i < seg; i++) {
                double a = Math.PI * 2 * i / seg, b = Math.PI * 2 * (i + 1) / seg;
                quad(point(c, rx, ry, rz, a, p0), point(c, rx, ry, rz, a, p1),
                        point(c, rx, ry, rz, b, p1), point(c, rx, ry, rz, b, p0), color);
            }
        }
    }

    private static Vec3d point(Vec3d c, double rx, double ry, double rz, double a, double p) {
        return c.add(Math.cos(p) * Math.cos(a) * rx, Math.sin(p) * ry, Math.cos(p) * Math.sin(a) * rz);
    }

    /** Четырёхгранный стержень между двумя точками (руки, луч наведения). */
    public void rod(Vec3d from, Vec3d to, double thickness, int color) {
        Vec3d dir = to.subtract(from).normalize();
        Vec3d helper = Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d u = dir.crossProduct(helper).normalize().multiply(thickness / 2);
        Vec3d v = dir.crossProduct(u).normalize().multiply(thickness / 2);
        Vec3d[] o = {u.add(v), u.subtract(v), u.add(v).multiply(-1), v.subtract(u)};
        for (int i = 0; i < 4; i++) {
            Vec3d p = o[i], q = o[(i + 1) % 4];
            quad(from.add(p), to.add(p), to.add(q), from.add(q), color);
        }
    }
}
