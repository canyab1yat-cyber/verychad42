package com.example.orbital.client;

import com.example.orbital.Timeline;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Космические сцены строятся в "павильоне" высоко над целью: их видит только стрелок. */
public final class ZeusRenderer {
    private static final Vec3d PLANET = new Vec3d(0, -48, 30);
    private static final double PLANET_R = 30;

    public static Vec3d stage(ClientStrike s) {
        return s.target.add(0, 700, 0);
    }

    /** Где находятся ступни Зевса. */
    public static Vec3d body(ClientStrike s, float t) {
        double p = ease(t, Timeline.Z_LEAVE, Timeline.Z_FLIGHT);
        return stage(s).add(0, p * p * 6, p * p * 45);
    }

    private static double ease(float t, int a, int b) {
        double x = MathHelper.clamp((t - a) / (double) (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    static void render(Geo g, ClientStrike s, float t, Vec3d cam, boolean solid, boolean glow, boolean own) {
        MatrixStack m = g.matrices;
        if (glow) surface(g, s, t, cam);
        if (!own || t < Timeline.Z_ROOM || t >= Timeline.Z_SURFACE) return;

        // Звёздная сфера вокруг камеры закрывает небо и мир.
        if (solid) g.ellipsoid(Vec3d.ZERO, 110, 110, 110, 24, 16, -1, 0xFF04040F);
        if (glow) stars(g, t);

        Vec3d o = stage(s).subtract(cam);
        m.push();
        m.translate(o.x, o.y, o.z);
        if (t < Timeline.Z_FLIGHT) {
            if (solid) {
                room(g, t);
                m.push();
                Vec3d feet = body(s, t).subtract(stage(s));
                m.translate(feet.x, feet.y, feet.z);
                zeus(g, t);
                m.pop();
            }
            if (glow) roomGlow(g, t);
        } else {
            if (solid) zeus(g, t);
            if (glow) electricity(g, t);
            if (t >= Timeline.Z_ORBIT - 30) {
                // Планета приближается в конце полёта.
                double far = 1 - ease(t, Timeline.Z_ORBIT - 30, Timeline.Z_ORBIT);
                m.push();
                m.translate(0, -far * 10, far * 30);
                if (solid) planet(g);
                if (glow) g.ellipsoid(PLANET, PLANET_R + 1.5, PLANET_R + 1.5, PLANET_R + 1.5, 32, 16, -1, 0x333388FF);
                m.pop();
            }
        }
        m.pop();
    }

    private static void stars(Geo g, float t) {
        Random r = Random.create(77);
        boolean flying = t >= Timeline.Z_FLIGHT && t < Timeline.Z_ORBIT;
        for (int i = 0; i < 260; i++) {
            double x = r.nextDouble() * 160 - 80, y = r.nextDouble() * 120 - 60, z = r.nextDouble() * 140 - 70;
            if (x * x + y * y + z * z < 900) continue;
            if (flying) {
                z = MathHelper.floorMod(z - t * 3.0 + 70, 140.0) - 70;
                g.rod(new Vec3d(x, y, z), new Vec3d(x, y, z + 6), 0.18, 0xCCBBDDFF);
            } else {
                g.box(x, y, z, 0.35, 0.35, 0.35, i % 5 == 0 ? 0xFFFFDD99 : 0xFFDDEEFF);
            }
        }
        // Туманности: мягкие полупрозрачные облака.
        int[] colors = {0x14AA44FF, 0x142288FF, 0x14FF5599};
        for (int i = 0; i < 9; i++) {
            Vec3d c = new Vec3d(r.nextDouble() * 140 - 70, r.nextDouble() * 60 - 10, 55 + r.nextDouble() * 20);
            double size = 8 + r.nextDouble() * 10;
            for (int k = 1; k <= 3; k++) {
                g.ellipsoid(c, size * k / 3, size * k / 5, size * k / 4, 16, 8, -1, colors[i % 3]);
            }
        }
    }

    private static void room(Geo g, float t) {
        g.box(0, -0.25, 0, 22, 0.5, 18, 0xFFDAD3C3);
        g.box(0, 5, -9, 22, 10, 0.5, 0xFF8D86A8);
        g.box(-11, 5, 0, 0.5, 10, 18, 0xFF77718F);
        for (int x = -9; x <= 9; x += 6) {
            g.box(x, 5, -8, 1.2, 10, 1.2, 0xFFEDE8DA);
            g.box(x, 9.8, -8, 1.8, 0.5, 1.8, 0xFFE8BC46);
        }
        // Ложе с подушкой.
        g.box(0, 1.0, -3, 13, 1.6, 4.5, 0xFF6B2D8C);
        g.box(-5.2, 2.2, -3, 2.0, 0.8, 3.5, 0xFFF4F0E8);
        g.box(0, 0.2, -3, 13.6, 0.4, 5, 0xFFE8BC46);
    }

    private static void roomGlow(Geo g, float t) {
        if (t >= Timeline.Z_ALARM) {
            boolean red = (int) (t / 7) % 2 == 0;
            int color = red ? 0xFFFF2200 : 0xFFFFC020;
            for (int x = -6; x <= 6; x += 6) {
                g.ellipsoid(new Vec3d(x, 8.6, -8.3), 0.7, 0.7, 0.7, 12, 8, -1, color);
                g.ellipsoid(new Vec3d(x, 8.6, -8.3), 2.2, 2.2, 1.2, 16, 8, -1, Geo.alpha(color, 0.25));
            }
            g.box(0, 0.03, 0, 21, 0.02, 17, Geo.alpha(color, 0.12));
        } else {
            // Спящий: поднимающиеся буквы Z из палочек.
            for (int i = 0; i < 3; i++) {
                double p = (t / 24 + i / 3.0) % 1;
                double x = -4.5 + p * 2, y = 5 + p * 3, w = 0.25 + p * 0.4;
                g.rod(new Vec3d(x - w, y + w, -2), new Vec3d(x + w, y + w, -2), 0.12, 0xAAFFFFFF);
                g.rod(new Vec3d(x + w, y + w, -2), new Vec3d(x - w, y - w, -2), 0.12, 0xAAFFFFFF);
                g.rod(new Vec3d(x - w, y - w, -2), new Vec3d(x + w, y - w, -2), 0.12, 0xAAFFFFFF);
            }
        }
    }

    /** Оригинальная модель бога грома ростом около 10 блоков; начало координат у ступней. */
    private static void zeus(Geo g, float t) {
        MatrixStack m = g.matrices;
        int skin = 0xFFE3B088, toga = 0xFFF2EFE6, gold = 0xFFE8BC46, hair = 0xFFECEEF5;
        m.push();
        if (t < Timeline.Z_LEAVE) {
            // Лежит на ложе головой к подушке (-X) -> встаёт перед ним.
            double up = ease(t, Timeline.Z_WAKE, Timeline.Z_LEAVE);
            m.translate(0, MathHelper.lerp(up, 2.9, 4.0), -3 * (1 - up));
            m.multiply(RotationAxis.POSITIVE_Z.rotation((float) ((1 - up) * Math.PI / 2)));
            m.translate(0, -4, 0);
        } else if (t < Timeline.Z_ORBIT) {
            // Летит головой вперёд.
            m.translate(0, 4 + Math.sin(t * 0.3) * 0.2, 0);
            m.multiply(RotationAxis.POSITIVE_X.rotation(1.35f));
            m.translate(0, -4, 0);
        } else {
            m.translate(0, Math.sin(t * 0.12) * 0.25, 0);
        }

        g.box(-0.65, 2, 0, 0.95, 4, 1.0, skin);
        g.box(0.65, 2, 0, 0.95, 4, 1.0, skin);
        g.band(1.9, 2.3, 1.25, 4.4, 14, toga);
        g.box(0, 5.7, 0, 2.7, 2.8, 1.4, skin);
        g.rod(new Vec3d(-1.3, 7.0, 0.75), new Vec3d(1.0, 4.4, 0.75), 0.75, toga);
        g.band(1.45, 4.25, 1.45, 4.7, 14, gold);
        g.ellipsoid(new Vec3d(0, 8.4, 0), 1.05, 1.15, 1.0, 16, 10, -1, skin);
        g.ellipsoid(new Vec3d(0, 8.65, -0.3), 1.3, 1.25, 1.15, 16, 10, -1, hair);
        for (int i = -2; i <= 2; i++) { // борода
            g.ellipsoid(new Vec3d(i * 0.3, 7.55 - (2 - Math.abs(i)) * 0.25, 0.8), 0.33, 0.75, 0.35, 8, 6, -1, hair);
        }
        for (int i = 0; i < 9; i++) { // золотой венок
            double a = Math.PI * (i / 8.0);
            g.box(Math.cos(a) * 1.12, 9.2, Math.sin(a) * 0.95, 0.28, 0.4, 0.28, gold);
        }
        // Глаза открываются, брови хмурятся.
        double open = ease(t, Timeline.Z_WAKE - 2, Timeline.Z_WAKE + 3);
        double frown = ease(t, Timeline.Z_WAKE + 8, Timeline.Z_WAKE + 16);
        for (int side = -1; side <= 1; side += 2) {
            g.box(side * 0.38, 8.55, 1.0, 0.34, 0.05 + 0.2 * open, 0.08, open > 0.5 ? 0xFF55CCFF : 0xFF6A4632);
            g.rod(new Vec3d(side * 0.14, 8.92 - 0.2 * frown, 1.06),
                    new Vec3d(side * 0.66, 8.92 + 0.1 * frown, 0.96), 0.16, hair);
        }

        for (int side = -1; side <= 1; side += 2) {
            Vec3d shoulder = new Vec3d(side * 1.6, 6.7, 0);
            Vec3d rest = new Vec3d(side * 2.1, 3.8, 0.3);
            Vec3d hand = rest;
            if (t >= Timeline.Z_LEAVE && t < Timeline.Z_ORBIT) {
                hand = new Vec3d(side * 1.0, side > 0 ? 11 : 4, 0.2);
            } else if (t >= Timeline.Z_ORBIT) {
                hand = hands(t, side);
            }
            Vec3d elbow = shoulder.lerp(hand, 0.5).add(side * 0.6, -0.3, -0.3);
            g.rod(shoulder, elbow, 0.85, skin);
            g.rod(elbow, hand, 0.7, skin);
            g.ellipsoid(hand, 0.5, 0.5, 0.5, 10, 6, -1, skin);
            g.ellipsoid(shoulder, 0.6, 0.6, 0.6, 10, 6, -1, skin);
            g.rod(elbow.lerp(hand, 0.55), elbow.lerp(hand, 0.85), 0.85, gold);
        }
        m.pop();
    }

    private static Vec3d hands(float t, int side) {
        Vec3d rest = new Vec3d(side * 2.1, 3.8, 0.3);
        Vec3d raised = new Vec3d(side * 3.4, 10.8, 0.5);
        Vec3d thrown = new Vec3d(side * 0.9, 3.0, 3.4);
        return rest.lerp(raised, ease(t, Timeline.Z_ORBIT, Timeline.Z_ORBIT + 28))
                .lerp(thrown, ease(t, Timeline.Z_THROW - 4, Timeline.Z_THROW + 3));
    }

    private static void electricity(Geo g, float t) {
        if (t < Timeline.Z_ORBIT) return;
        double charge = ease(t, Timeline.Z_ORBIT, Timeline.Z_THROW);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d hand = hands(t, side).add(0, Math.sin(t * 0.12) * 0.25, 0);
            double r = 0.4 + charge * 1.2;
            g.ellipsoid(hand, r * 0.6, r * 0.6, r * 0.6, 12, 8, -1, 0xFFEEFFFF);
            g.ellipsoid(hand, r * 1.4, r * 1.4, r * 1.4, 16, 8, -1, 0x5533AAFF);
            Random random = Random.create((long) (t / 2) * 31 + side);
            for (int i = 0; i < 3 + charge * 6; i++) {
                Vec3d from = hand.add(random.nextDouble() * 24 - 12, random.nextDouble() * 20 - 8,
                        random.nextDouble() * 20 - 10);
                bolt(g, from, hand, 0.18, random.nextLong(), i % 3 == 0 ? 0xCCFFD050 : 0xCC55BBFF);
            }
        }
        if (t >= Timeline.Z_THROW) {
            Vec3d from = new Vec3d(0, 3, 3.5);
            Vec3d to = PLANET.add(0, PLANET_R, -4);
            Vec3d tip = from.lerp(to, ease(t, Timeline.Z_THROW, Timeline.Z_THROW + 10));
            for (int i = 0; i < 5; i++) {
                bolt(g, from, tip, i == 0 ? 1.6 : 0.5, (long) t * 13 + i, i == 0 ? 0xFFEEFFFF : 0xBB3399FF);
            }
        }
    }

    private static void planet(Geo g) {
        int lat = 28, lon = 44;
        for (int j = 0; j < lat; j++) {
            for (int i = 0; i < lon; i++) {
                double p0 = Math.PI * j / lat - Math.PI / 2, p1 = Math.PI * (j + 1) / lat - Math.PI / 2;
                double a = Math.PI * 2 * i / lon, b = Math.PI * 2 * (i + 1) / lon;
                double land = Math.sin(a * 3 + p0 * 4) + Math.sin(a * 5 - p0 * 7) * 0.7 + Math.cos(p0 * 9 + a * 2) * 0.5;
                int color = Math.abs(p0) > 1.25 ? 0xFFEFF6FF : land > 0.55 ? 0xFF4C8F45
                        : land > 0.3 ? 0xFFC2AC72 : 0xFF2158A8;
                g.quad(globe(a, p0), globe(a, p1), globe(b, p1), globe(b, p0), color);
            }
        }
    }

    private static Vec3d globe(double a, double p) {
        return PLANET.add(Math.cos(p) * Math.cos(a) * PLANET_R, Math.sin(p) * PLANET_R,
                Math.cos(p) * Math.sin(a) * PLANET_R);
    }

    /** Ломаная молния: отклонения максимальны в середине. */
    private static void bolt(Geo g, Vec3d from, Vec3d to, double width, long seed, int color) {
        Random random = Random.create(seed);
        double jitter = from.distanceTo(to) * 0.07;
        Vec3d previous = from;
        for (int i = 1; i <= 10; i++) {
            double p = i / 10.0;
            double k = jitter * Math.sin(Math.PI * p);
            Vec3d next = from.lerp(to, p).add((random.nextDouble() - 0.5) * 2 * k,
                    (random.nextDouble() - 0.5) * k, (random.nextDouble() - 0.5) * 2 * k);
            g.rod(previous, next, width, color);
            previous = next;
        }
    }

    /** Удар по земле, виден всем. */
    private static void surface(Geo g, ClientStrike s, float t, Vec3d cam) {
        Vec3d target = s.target.subtract(cam);
        if (t < 16) {
            g.rod(s.from.add(0, -0.3, 0).subtract(cam), target, 0.12, Geo.alpha(0x66CCFF, 1 - t / 16.0));
        }
        float since = t - Timeline.ZEUS_IMPACT;
        if (t < Timeline.Z_SURFACE + 4) return;
        Vec3d sky = target.add(0, 220, 0);
        if (t < Timeline.ZEUS_IMPACT + 30) {
            Vec3d tip = sky.lerp(target, ease(t, Timeline.Z_SURFACE + 4, Timeline.ZEUS_IMPACT));
            double fade = 1 - MathHelper.clamp((since - 14) / 16.0, 0, 1);
            long seed = (long) (t / 2);
            for (int i = 0; i < 7; i++) {
                bolt(g, sky, tip, i == 0 ? 7 : 2, seed * 17 + i, Geo.alpha(i % 3 == 1 ? 0xFFD050 : 0x55AAFF, 0.7 * fade));
            }
            bolt(g, sky, tip, 2.5, seed * 17, Geo.alpha(0xFFFFFF, fade));
        }
        if (since < 0) return;
        if (since < 50) {
            double p = since / 50.0, r = 5 + 95 * (1 - (1 - p) * (1 - p));
            g.matrices.push();
            g.matrices.translate(target.x, target.y, target.z);
            g.band(r, 1, r * 0.85, 1, 64, Geo.alpha(0xAADDFF, 1 - p));
            g.ellipsoid(Vec3d.ZERO, r * 0.4, r * 0.3, r * 0.4, 32, 10, 0, Geo.alpha(0x88CCFF, 0.7 * (1 - p)));
            g.matrices.pop();
        }
        // Остаточные разряды несколько секунд после удара.
        if (since < 120) {
            Random random = Random.create(s.id * 1000L + (long) (since / 6));
            for (int i = 0; i < 4; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 90;
                Vec3d hit = target.add(Math.cos(a) * r, -8, Math.sin(a) * r);
                bolt(g, hit.add(random.nextDouble() * 20 - 10, 120, random.nextDouble() * 20 - 10),
                        hit, 0.9, random.nextLong(), 0xCCAADDFF);
            }
        }
    }

    private ZeusRenderer() {}
}
