package com.telequinesis.core;

import com.telequinesis.anim.Whip;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Recorrido de alguien a quien azotan contra el suelo, de un lado a otro.
 * El servidor y el cliente usan la misma cuenta: así se ve fluido sin depender de la red.
 */
public final class Flail {
    public static final int LIFT = Whip.LIFT, BEAT = Whip.BEAT, HITS = Whip.HITS, LEN = Whip.LEN;

    private Flail() {}

    public static int hitAt(int t) {
        return Whip.hitAt(t);
    }

    /** Lado hacia el que cae cada golpe: derecha, izquierda, derecha y al frente. */
    private static Vec3 side(int k, double yaw) {
        double r = Math.toRadians(yaw);
        if (k >= HITS - 1) return new Vec3(-Math.sin(r), 0, Math.cos(r));
        double s = (k & 1) == 0 ? 1 : -1;
        return new Vec3(-Math.cos(r) * s, 0, -Math.sin(r) * s);
    }

    /** Dirección horizontal del golpe en curso. */
    public static Vec3 dir(double t, double yaw) {
        return side(Whip.beat(t), yaw);
    }

    public static Vec3 at(Vec3 base, double yaw, double t, Vec3 from) {
        double r = Math.toRadians(yaw);
        Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r));
        Vec3 pivot = base.add(fwd.scale(1.3)).add(0, 0.9, 0);
        if (t < LIFT) {
            double u = Mth.clamp(t / LIFT, 0, 1);
            u = u * u * (3 - 2 * u);
            return from.lerp(pivot.add(0, 2.6, 0), u);
        }
        double a = Math.toRadians(Whip.angle(t));
        return pivot.add(dir(t, yaw).scale(2.9 * Math.cos(a))).add(0, 2.6 * Math.sin(a), 0);
    }
}
