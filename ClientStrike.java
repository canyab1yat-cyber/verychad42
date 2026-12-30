package com.example.orbital.client;

import com.example.orbital.Timeline;
import com.example.orbital.Weapon;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** Клиентское состояние одного удара и его локальная система координат. */
public final class ClientStrike {
    public final int id;
    public final UUID owner;
    public final Vec3d target;
    public final Vec3d from;
    /** Центр НЛО в точке зависания. */
    public final Vec3d ufo;
    /** Горизонтальное направление "вперёд" корабля (в сторону стрелка). */
    public final Vec3d front;
    public final Vec3d side;
    public final float yaw;
    public final Weapon weapon;
    public int age;
    public boolean skipped;

    public ClientStrike(int id, UUID owner, Vec3d target, Vec3d from, Weapon weapon) {
        this.weapon = weapon;
        this.id = id;
        this.owner = owner;
        this.target = target;
        this.from = from;
        this.ufo = target.add(0, Timeline.UFO_HEIGHT, 0);
        Vec3d flat = new Vec3d(from.x - target.x, 0, from.z - target.z);
        this.front = flat.lengthSquared() < 1 ? new Vec3d(0, 0, 1) : flat.normalize();
        this.side = new Vec3d(front.z, 0, -front.x);
        this.yaw = (float) Math.atan2(front.x, front.z);
    }

    /** Локальные координаты корабля (+Z = front) в мировые. */
    public Vec3d local(double x, double y, double z) {
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        return ufo.add(x * cos + z * sin, y, -x * sin + z * cos);
    }

    /** Положение корабля во время прилёта (смещение от точки зависания). */
    public Vec3d arrivalOffset(float time) {
        double left = Math.pow(1 - MathHelper.clamp(time / 40.0, 0, 1), 3);
        return side.multiply(70 * left).add(front.multiply(-90 * left)).add(0, 35 * left, 0);
    }

    /** Высота нижнего конца луча. */
    public double beamTipY(float time) {
        double p = MathHelper.clamp((time - Timeline.BEAM) / (double) (Timeline.IMPACT - Timeline.BEAM), 0, 1);
        return MathHelper.lerp(p * p, ufo.y - 2.2, target.y);
    }
}
