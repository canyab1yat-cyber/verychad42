package com.example.orbital.client;

import com.example.orbital.Timeline;
import com.example.orbital.Weapon;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Ключевые ракурсы катсцены. Интерполируются позиция и точка взгляда, а не углы. */
public final class CameraDirector {

    public record Shot(Vec3d pos, Vec3d look) {
        Shot lerp(Shot to, double t) {
            return new Shot(pos.lerp(to.pos, t), look.lerp(to.look, t));
        }

        public float yaw() {
            Vec3d d = look.subtract(pos);
            return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        }

        public float pitch() {
            Vec3d d = look.subtract(pos);
            return (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        }
    }

    private static double smooth(float time, int start, int end) {
        double x = MathHelper.clamp((time - start) / (double) (end - start), 0, 1);
        return x * x * x * (x * (x * 6 - 15) + 10); // smootherstep
    }

    /** @param eye обычная камера игрока, @param lookDir её направление. */
    public static Shot shot(ClientStrike s, float t, Vec3d eye, Vec3d lookDir) {
        if (s.weapon == Weapon.ZEUS) return zeus(s, t, eye, lookDir);
        Shot player = new Shot(eye, eye.add(lookDir.multiply(30)));
        Shot approach = new Shot(s.local(0, 9, 40), s.ufo.add(0, 1, 0));
        Shot cockpit = new Shot(s.local(2.2, 5.0, 4.0), s.local(0, 3.5, -1.2));
        Shot closeUp = new Shot(s.local(1.9, 4.7, 2.4), s.local(0.6, 3.4, -1.2));
        Shot outside = new Shot(s.local(34, -30, 46), s.ufo.add(0, -12, 0));

        if (t < Timeline.ARRIVE_END) return player.lerp(approach, smooth(t, 4, Timeline.ARRIVE_END));
        if (t < Timeline.COCKPIT_IN) return approach.lerp(cockpit, smooth(t, Timeline.ARRIVE_END, Timeline.COCKPIT_IN));
        if (t < Timeline.PULL_OUT) return cockpit.lerp(closeUp, smooth(t, Timeline.ARM_UP, Timeline.PRESS));
        if (t < Timeline.BEAM) return closeUp.lerp(outside, smooth(t, Timeline.PULL_OUT, Timeline.OUTSIDE));

        // Камера спускается вслед за концом луча.
        double tip = s.beamTipY(Math.min(t, Timeline.IMPACT));
        Vec3d pos = s.target.add(s.front.multiply(65)).add(s.side.multiply(40))
                .add(0, 38 + (tip - s.target.y) * 0.55, 0);
        Shot follow = new Shot(pos, new Vec3d(s.target.x, tip, s.target.z));

        if (t < Timeline.RETURN) return outside.lerp(follow, smooth(t, Timeline.BEAM, Timeline.BEAM + 16));
        return follow.lerp(player, smooth(t, Timeline.RETURN, Timeline.END));
    }

    /** Сила тряски в градусах. */
    private static Shot zeus(ClientStrike s, float t, Vec3d eye, Vec3d lookDir) {
        Shot player = new Shot(eye, eye.add(lookDir.multiply(30)));
        Vec3d o = ZeusRenderer.stage(s);
        if (t < Timeline.Z_ROOM) {
            Shot up = new Shot(eye.add(0, 6, 0), s.target.add(0, 120, 0));
            return player.lerp(up, smooth(t, 10, Timeline.Z_ROOM));
        }
        if (t < Timeline.Z_FLIGHT) {
            Shot wide = new Shot(o.add(14, 9, 20), o.add(0, 3, 0));
            Shot face = new Shot(o.add(5, 10, 10), o.add(0, 7.5, 0));
            Shot exit = new Shot(o.add(12, 8, 14), ZeusRenderer.body(s, t).add(0, 5, 0));
            if (t < Timeline.Z_LEAVE) return wide.lerp(face, smooth(t, Timeline.Z_ALARM, 76));
            return face.lerp(exit, smooth(t, Timeline.Z_LEAVE, Timeline.Z_FLIGHT));
        }
        if (t < Timeline.Z_ORBIT) {
            double p = smooth(t, Timeline.Z_FLIGHT, Timeline.Z_ORBIT);
            double a = 2.4 - p * 2.0;
            return new Shot(o.add(Math.sin(a) * 22, 9, -Math.cos(a) * 22), o.add(0, 4, 3));
        }
        if (t < Timeline.Z_SURFACE) {
            Shot front = new Shot(o.add(16, 8, 24), o.add(0, 7, 0));
            Shot behind = new Shot(o.add(-12, 24, -24), o.add(0, -12, 12));
            return front.lerp(behind, smooth(t, Timeline.Z_THROW - 10, Timeline.Z_THROW + 8));
        }
        Vec3d pos = s.target.add(s.front.multiply(75)).add(s.side.multiply(35)).add(0, 30, 0);
        Shot sky = new Shot(pos, s.target.add(0, 90, 0));
        Shot ground = new Shot(pos.add(0, 14, 0), s.target);
        Shot strike = sky.lerp(ground, smooth(t, Timeline.Z_SURFACE, Timeline.ZEUS_IMPACT + 8));
        return strike.lerp(player, smooth(t, Timeline.Z_RETURN, Timeline.ZEUS_END));
    }

    public static float shake(ClientStrike s, float t) {
        if (s.weapon != Weapon.ZEUS) return shake(t);
        if (t >= Timeline.Z_ORBIT + 20 && t < Timeline.Z_SURFACE) {
            return 0.2f + 1.0f * (t - Timeline.Z_ORBIT - 20) / 52;
        }
        if (t >= Timeline.ZEUS_IMPACT && t < Timeline.ZEUS_END) {
            float left = 1 - (t - Timeline.ZEUS_IMPACT) / (Timeline.ZEUS_END - Timeline.ZEUS_IMPACT);
            return 4.5f * left * left;
        }
        return 0;
    }

    private static float shake(float t) {
        if (t >= Timeline.IMPACT && t < Timeline.END) {
            float left = 1 - (t - Timeline.IMPACT) / (Timeline.END - Timeline.IMPACT);
            return 4.0f * left * left;
        }
        if (t >= Timeline.BEAM && t < Timeline.IMPACT) return 0.5f;
        return 0;
    }
}
