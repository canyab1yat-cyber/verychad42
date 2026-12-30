package com.example.orbital.client;

import com.example.orbital.Timeline;
import com.example.orbital.Weapon;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * НЛО рисуется напрямую в мире, а не сущностью: так оно не зависит от дальности
 * отслеживания сущностей и не остаётся в сохранении.
 */
public final class UfoRenderer {
    private enum Pass { SOLID, GLASS, GLOW }

    public static void render(WorldRenderContext context) {
        MatrixStack matrices = context.matrixStack();
        if (matrices == null || OrbitalClient.STRIKES.isEmpty()) return;
        Vec3d cam = context.camera().getPos();
        float delta = context.tickCounter().getTickDelta(false);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();

        for (Pass pass : Pass.values()) {
            if (pass == Pass.SOLID) {
                RenderSystem.disableBlend();
                RenderSystem.depthMask(true);
            } else {
                RenderSystem.enableBlend();
                RenderSystem.depthMask(false);
                if (pass == Pass.GLOW) {
                    // Аддитивное смешивание: src * alpha + dst.
                    RenderSystem.blendFunc(770, 1);
                } else {
                    RenderSystem.defaultBlendFunc();
                }
            }
            Geo geo = new Geo(matrices, pass == Pass.SOLID);
            for (ClientStrike strike : OrbitalClient.STRIKES.values()) {
                float t = strike.age + delta;
                // Всё считается относительно камеры: так нет дрожания вдали от нуля координат.
                if (strike.weapon == Weapon.ZEUS) {
                    boolean own = strike == OrbitalClient.cutscene();
                    ZeusRenderer.render(geo, strike, t, cam, pass == Pass.SOLID,
                            pass == Pass.GLOW, own);
                    continue;
                }
                if (pass == Pass.GLOW) effects(geo, strike, t, cam);
                if (t < Timeline.END + 60) ship(geo, strike, t, pass, cam);
            }
            geo.draw();
        }

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    private static void ship(Geo g, ClientStrike s, float t, Pass pass, Vec3d cam) {
        MatrixStack m = g.matrices;
        Vec3d p = s.ufo.add(s.arrivalOffset(t));
        // Уход в гиперпространство после удара.
        double leave = MathHelper.clamp((t - Timeline.END - 20) / 40.0, 0, 1);
        float scale = (float) (MathHelper.clamp(t / 30.0, 0.05, 1) * (1 - leave));
        if (scale <= 0.001f) return;

        m.push();
        m.translate(p.x - cam.x, p.y - cam.y + leave * leave * 150, p.z - cam.z);
        m.multiply(RotationAxis.POSITIVE_Y.rotation(s.yaw));
        m.scale(scale, scale, scale);

        switch (pass) {
            case SOLID -> {
                hull(g);
                cockpit(g, t);
            }
            case GLASS -> {
                g.ellipsoid(new Vec3d(0, 2, 0), 6.2, 6.0, 6.2, 32, 8, 0, 0x2266CCFF);
            }
            case GLOW -> glow(g, t);
        }
        m.pop();
    }

    private static void hull(Geo g) {
        // Профиль тарелки: {радиус, высота}.
        double[][] profile = {{0, -2.2}, {3, -2.1}, {9, -1.3}, {16, -0.1}, {16, 0.5}, {10, 1.5}, {6.2, 2.0}};
        int[] colors = {0xFF30353D, 0xFF565F6B, 0xFF6E7785, 0xFF2B2F36, 0xFF9AA5B5, 0xFFB4BFCE};
        for (int i = 0; i < colors.length; i++) {
            g.band(profile[i][0], profile[i][1], profile[i + 1][0], profile[i + 1][1], 48, colors[i]);
        }
        g.band(3.2, -2.1, 3.2, -2.7, 24, 0xFF20242A); // сопло излучателя
        g.band(6.2, 2.0, 6.5, 2.3, 48, 0xFF414955);   // обод купола
        g.band(0, 2.01, 6.2, 2.01, 48, 0xFF252A33);   // пол кабины
    }

    private static void cockpit(Geo g, float t) {
        // Пульт
        g.box(0, 2.45, -0.9, 3.6, 0.9, 1.0, 0xFF3A404C);
        g.box(0, 2.93, -0.9, 3.8, 0.08, 1.15, 0xFF737E90);
        for (int i = 0; i < 9; i++) {
            boolean on = ((int) (t / 5) + i * 7) % 3 == 0;
            g.box(-1.6 + i * 0.22, 3.0, -0.55, 0.12, 0.06, 0.12, on ? 0xFF33FF88 : 0xFF115533);
        }
        // Красная кнопка: опускается при нажатии.
        double down = MathHelper.clamp((t - Timeline.PRESS) / 3.0, 0, 1) * 0.17;
        m(g, 0.75, -1.0, () -> {
            g.band(0.46, 2.95, 0.46, 3.06, 20, 0xFFFFCC00);
            int red = t >= Timeline.PRESS ? 0xFFFF7755 : 0xFFDD1111;
            g.band(0.34, 3.0, 0.34, 3.25 - down, 20, red);
            g.band(0, 3.25 - down, 0.34, 3.25 - down, 20, red);
        });

        // Второй пришелец просто работает за пультом.
        double type = Math.sin(t * 0.6) * 0.06;
        alien(g, -1.35, new Vec3d(-0.9, 3.05 + type, -1.25));

        // Первый: покой -> замах -> нажатие.
        Vec3d rest = new Vec3d(0.8, 3.0, -1.55);
        Vec3d raised = new Vec3d(0.95, 4.55, -1.5);
        Vec3d pressed = new Vec3d(0.75, 3.32 - down, -1.0);
        Vec3d hand = rest.lerp(raised, ease(t, Timeline.ARM_UP, Timeline.PRESS - 6))
                .lerp(pressed, ease(t, Timeline.PRESS - 5, Timeline.PRESS));
        alien(g, 0.35, hand);
    }

    private static double ease(float t, int a, int b) {
        double x = MathHelper.clamp((t - a) / (double) (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static void m(Geo g, double x, double z, Runnable draw) {
        g.matrices.push();
        g.matrices.translate(x, 0, z);
        draw.run();
        g.matrices.pop();
    }

    /** Гуманоид с большой головой. hand — куда тянется ближняя к кнопке рука. */
    private static void alien(Geo g, double x, Vec3d hand) {
        int skin = 0xFF8FD67A, suit = 0xFF5B4B8A;
        double z = -2.1;
        g.box(x - 0.2, 2.45, z, 0.22, 0.9, 0.25, suit);
        g.box(x + 0.2, 2.45, z, 0.22, 0.9, 0.25, suit);
        g.box(x, 3.32, z, 0.65, 0.85, 0.4, suit);
        g.box(x, 3.82, z, 0.18, 0.2, 0.18, skin);
        g.ellipsoid(new Vec3d(x, 4.45, z), 0.62, 0.68, 0.55, 16, 10, -1, skin);
        g.ellipsoid(new Vec3d(x - 0.25, 4.42, z + 0.47), 0.19, 0.27, 0.12, 10, 6, -1, 0xFF050505);
        g.ellipsoid(new Vec3d(x + 0.25, 4.42, z + 0.47), 0.19, 0.27, 0.12, 10, 6, -1, 0xFF050505);

        boolean right = hand.x >= x;
        Vec3d shoulder = new Vec3d(x + (right ? 0.4 : -0.4), 3.65, z + 0.05);
        Vec3d other = new Vec3d(x + (right ? -0.4 : 0.4), 3.65, z + 0.05);
        g.rod(shoulder, hand, 0.15, skin);
        g.rod(other, other.add(right ? -0.15 : 0.15, -0.9, 0.2), 0.15, skin);
        g.ellipsoid(hand, 0.12, 0.09, 0.14, 8, 4, -1, skin);
    }

    private static void glow(Geo g, float t) {
        // Бегущие огни по ободу.
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24 + t * 0.03;
            int color = (i + (int) (t / 4)) % 3 == 0 ? 0xFF66FFEE : 0xFF2266AA;
            g.ellipsoid(new Vec3d(Math.cos(a) * 16, 0.2, Math.sin(a) * 16), 0.45, 0.45, 0.45, 8, 4, -1, color);
        }
        double charge = MathHelper.clamp((t - Timeline.PULL_OUT) / 30.0, 0, 1);
        g.band(0, -2.72, 3.0, -2.72, 32, Geo.alpha(0x44FFCC, 0.35 + charge * 0.6));
        g.band(6.5, 2.3, 6.7, 2.3, 48, 0xAA44CCFF);

        // Голограммы над пультом.
        for (int i = 0; i < 8; i++) {
            double h = 0.25 + 0.5 * Math.abs(Math.sin(t * 0.15 + i));
            g.box(-1.5 + i * 0.16, 3.25 + h / 2, -1.2, 0.09, h, 0.03, 0x8833DDFF);
        }
        for (int i = 0; i < 3; i++) {
            double r = 0.18 + i * 0.12;
            g.matrices.push();
            g.matrices.translate(-0.45, 3.75, -1.0);
            g.matrices.multiply(RotationAxis.POSITIVE_Y.rotation(t * 0.05f * (i + 1)));
            g.matrices.multiply(RotationAxis.POSITIVE_X.rotation(0.5f + i));
            g.band(r, 0, r + 0.025, 0, 24, 0xCC55FFAA);
            g.matrices.pop();
        }

        // Подсветка кнопки и тревога после нажатия.
        double pulse = 0.5 + 0.5 * Math.sin(t * 0.9);
        double a = t >= Timeline.PRESS ? 0.35 + 0.5 * pulse : 0.15;
        g.ellipsoid(new Vec3d(0.75, 3.1, -1.0), 0.55, 0.35, 0.55, 16, 6, 0, Geo.alpha(0xFF2200, a));
        if (t >= Timeline.PRESS && t < Timeline.PULL_OUT) {
            g.band(6.0, 2.05, 6.0, 3.0, 32, Geo.alpha(0xFF0000, 0.3 * pulse));
        }
    }

    /** Эффекты в мировых координатах. */
    private static void effects(Geo g, ClientStrike s, float t, Vec3d cam) {
        MatrixStack m = g.matrices;

        // Тонкий луч наведения.
        if (t < 24) {
            g.rod(s.from.add(0, -0.3, 0).subtract(cam), s.target.subtract(cam), 0.07, Geo.alpha(0xFF3333, 1 - t / 24.0));
        }
        // Вспышка выхода из гиперпространства.
        if (t < 16) {
            Vec3d p = s.ufo.add(s.arrivalOffset(t)).subtract(cam);
            double r = 3 + t * 2.2;
            g.ellipsoid(p, r, r, r, 24, 12, -1, Geo.alpha(0xAA66FF, 0.8 * (1 - t / 16.0)));
        }

        m.push();
        m.translate(s.target.x - cam.x, -cam.y, s.target.z - cam.z);
        double bottom = s.ufo.y - 2.7;

        // Сфера энергии под днищем.
        if (t >= Timeline.PULL_OUT + 5 && t < Timeline.IMPACT + 20) {
            double grow = MathHelper.clamp((t - Timeline.PULL_OUT - 5) / 25.0, 0, 1);
            double r = 0.5 + grow * 4.0 + Math.sin(t * 1.3) * 0.3;
            Vec3d c = new Vec3d(0, bottom - 1, 0);
            g.ellipsoid(c, r * 0.5, r * 0.5, r * 0.5, 20, 10, -1, 0xFFFFFFFF);
            g.ellipsoid(c, r, r, r, 24, 12, -1, 0x6644FFCC);
        }

        // Главный луч: белое ядро и цветные оболочки, диаметр около 8 блоков.
        if (t >= Timeline.BEAM && t < Timeline.IMPACT + 40) {
            double tip = s.beamTipY(t);
            double fade = 1 - MathHelper.clamp((t - Timeline.IMPACT - 20) / 20.0, 0, 1);
            double wobble = 1 + 0.06 * Math.sin(t * 2.1);
            double[] radii = {1.4, 2.0, 2.8, 4.0};
            int[] colors = {0xFFFFFF, 0xCCFFEE, 0x33FFBB, 0x1188AA};
            double[] alphas = {1.0, 0.7, 0.45, 0.3};
            for (int i = 0; i < radii.length; i++) {
                double r = radii[i] * wobble * fade;
                g.band(r, bottom, r, tip, 24, Geo.alpha(colors[i], alphas[i] * fade));
                g.band(0, tip, r, tip, 24, Geo.alpha(colors[i], alphas[i] * fade));
            }
        }

        // Огненный шар и ударная волна.
        float since = t - Timeline.IMPACT;
        if (since >= 0 && since < 80) {
            double p = since / 80.0;
            double r = 6 + 94 * (1 - Math.pow(1 - p, 3));
            Vec3d c = new Vec3d(0, s.target.y, 0);
            g.ellipsoid(c, r * 0.45, r * 0.35, r * 0.45, 32, 12, 0, Geo.alpha(0xFFDD88, 0.9 * (1 - p)));
            g.ellipsoid(c, r * 0.7, r * 0.5, r * 0.7, 32, 12, 0, Geo.alpha(0xFF5511, 0.5 * (1 - p)));
            g.band(r, s.target.y + 1, r * 0.85, s.target.y + 1, 64, Geo.alpha(0xFFFFFF, 0.7 * (1 - p)));
            g.band(r, s.target.y, r, s.target.y + 8 * (1 - p), 64, Geo.alpha(0xFFAA44, 0.6 * (1 - p)));
        }
        m.pop();
    }

    private UfoRenderer() {}
}
