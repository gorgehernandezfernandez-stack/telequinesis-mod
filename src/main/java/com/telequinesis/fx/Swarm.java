package com.telequinesis.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Las cuchillas que flotan alrededor de alguien: salen del suelo, se acomodan en arco, y unas cuantas bailan entre sus manos. */
public final class Swarm {
    /** Desde dónde mira y qué tiene en las manos el dueño, en un instante. */
    public static final class Frame {
        public V3 feet = V3.ZERO, eye = V3.ZERO, look = new V3(0, 0, 1), right = new V3(1, 0, 0), up = V3.UP, handR = V3.ZERO, handL = V3.ZERO;
        /** Se ve con sus propios ojos. */
        public boolean first;
        public float time;
    }

    private static final class Bit {
        int id, tint, shape, variant, how;
        float size, seed;
        V3 from, p, o, v = V3.ZERO, d = V3.UP, od = V3.UP;
        int age;
        double floor;
    }

    private static final int HANDS = 6, OUT = 8;

    private final List<Bit> bits = new ArrayList<>();
    private final Random rnd = new Random();
    private V3 last;

    public int size() {
        return bits.size();
    }

    /** @param how 0 = sale del suelo, 1 = se desprende de otra cosa, 2 = ya estaba flotando */
    public void rise(int id, int tint, int shape, float size, V3 from, int how) {
        for (Bit b : bits) if (b.id == id) return;
        Bit b = new Bit();
        b.id = id;
        b.tint = tint;
        b.shape = shape;
        b.size = size;
        b.how = how;
        b.from = from;
        b.floor = from.y;
        b.seed = rnd.nextFloat() * 6.28f;
        b.variant = rnd.nextInt(64);
        b.p = b.o = how == 0 ? from.add(0, -0.6 * size, 0) : from;
        if (how == 1) {
            b.v = new V3(rnd.nextDouble() - 0.5, 0.35 + rnd.nextDouble() * 0.4, rnd.nextDouble() - 0.5).mul(0.42);
            b.d = b.od = new V3(rnd.nextDouble() - 0.5, rnd.nextDouble(), rnd.nextDouble() - 0.5).norm();
        }
        if (how == 2) b.age = 100;
        bits.add(b);
    }

    /** La saca del grupo y dice dónde se estaba viendo; null si no estaba. */
    public V3 take(int id) {
        for (int i = 0; i < bits.size(); i++) {
            if (bits.get(i).id != id) continue;
            return bits.remove(i).p;
        }
        return null;
    }

    public void clear() {
        bits.clear();
    }

    /** Todo se cae. */
    public void drop(FxWorld w) {
        for (Bit b : bits) w.add(new MetalFx.Loose(b.shape, b.variant, b.tint, b.size, b.p, b.v.add((rnd.nextDouble() - 0.5) * 0.12, 0.04, (rnd.nextDouble() - 0.5) * 0.12), b.d, w));
        bits.clear();
    }

    static Mesh mesh(int shape, int variant) {
        return shape == MetalPath.SPIKE ? Metal.SPIKE[variant % Metal.SPIKE.length] : Metal.BLADE[variant % Metal.BLADE.length];
    }

    // ------------------------------------------------------------------ dónde va cada una

    private static boolean juggled(int i, int n) {
        return n >= HANDS + 2 && i < HANDS;
    }

    private static V3 slot(Frame f, int i, int n, float t) {
        if (juggled(i, n)) {
            // tres por mano, en círculo, al mismo paso que la mano
            boolean r = (i & 1) == 0;
            double a = t * 0.42 * (r ? 1 : -1) + (i >> 1) * 2.0944;
            V3 h = r ? f.handR : f.handL;
            double k = f.first ? 0.46 : 1;
            return h.mad(f.right, Math.cos(a) * 0.30 * k).add(0, (0.34 + Math.sin(a) * 0.30) * k, 0).mad(f.look, 0.16 * k);
        }
        int j = n >= HANDS + 2 ? i - HANDS : i, m = n >= HANDS + 2 ? n - HANDS : n;
        // un arco a su alrededor que deja libre lo que tiene enfrente
        double u = (j + 0.5) / m, a = Math.toRadians(-36 + 252 * u) + 0.09 * Math.sin(t * 0.045 + j * 0.7);
        double q = 1.42 + 0.30 * (j % 3) + 0.07 * Math.sin(t * 0.09 + j * 1.9), deep = (f.first ? 2.0 : 0.9) + 0.42 * (j * 2 % 3) + 0.05 * Math.sin(t * 0.07 + j);
        V3 p = f.eye.mad(f.look, deep).mad(f.right, Math.cos(a) * q * 1.18).mad(f.up, Math.sin(a) * q + 0.12);
        return p.y < f.feet.y + 0.28 ? new V3(p.x, f.feet.y + 0.28, p.z) : p;
    }

    public void tick(FxWorld w, Frame f) {
        V3 move = last == null ? V3.ZERO : f.feet.sub(last);
        if (move.len() > 4) move = V3.ZERO;
        last = f.feet;
        int n = bits.size();
        V3 aim = f.eye.mad(f.look, 30);
        for (int i = 0; i < n; i++) {
            Bit b = bits.get(i);
            b.o = b.p;
            b.od = b.d;
            b.age++;
            if (b.how == 0 && b.age <= OUT) {
                // sale del piso a tirones, con la punta por delante
                double k = b.age / (double) OUT, up = k * k * (3 - 2 * k);
                b.p = b.from.add(Math.sin(b.age * 2.1 + b.seed) * 0.02, (-0.55 + 1.35 * up) * b.size, Math.cos(b.age * 2.3 + b.seed) * 0.02);
                b.d = V3.UP;
                if (b.age == 2) MetalFx.sprout(w, b.from);
                if (b.age == OUT) b.v = new V3(0, 0.16, 0);
                continue;
            }
            V3 goal = slot(f, i, n, f.time);
            boolean hand = juggled(i, n);
            // recién salida tarda más en acomodarse
            double fresh = Math.min(1, (b.age - (b.how == 0 ? OUT : 2)) / 16.0), pull = hand ? 0.34 : 0.05 + 0.10 * Math.max(0, fresh), damp = hand ? 0.45 : 0.74;
            if (b.how == 1 && b.age < 4) pull = 0.01;
            b.v = b.v.mul(damp).mad(goal.sub(b.p), pull);
            if (b.v.len() > 1.7) b.v = b.v.norm().mul(1.7);
            b.p = b.p.add(b.v).add(move);
            V3 want;
            if (hand) {
                double a = f.time * 0.75 + b.seed;
                want = f.right.mul(Math.cos(a)).mad(f.up, Math.sin(a)).norm();
            } else {
                want = aim.sub(b.p).norm();
            }
            b.d = b.d.lerp(want, hand ? 0.55 : 0.12 + 0.20 * Math.max(0, fresh)).norm();
        }
    }

    /** @param gather 0..1 qué tan juntas van para volverse un solo pico, centrado en {@code spear} */
    public void render(FxCanvas c, FxWorld w, Frame f, float pt, float gather, V3 spear) {
        int n = bits.size();
        float g = gather * gather * (3 - 2 * gather), t = f.time;
        V3 s = f.look.side(), q = f.look.cross(s);
        for (int i = 0; i < n; i++) {
            Bit b = bits.get(i);
            V3 p = b.o.lerp(b.p, pt), d = b.od.lerp(b.d, pt).norm();
            boolean hand = juggled(i, n);
            double size = b.size * (hand ? (f.first ? 0.17 : 0.50) : 1);
            if (g > 0f) {
                // en espiral, cada una por su turno
                double k = Math.max(0, Math.min(1, g * 1.5 - 0.5 * i / n)), e = k * k * (3 - 2 * k), a = i * 2.4 + t * 0.55, r = 0.16 + 1.5 * (1 - e);
                V3 to = spear.mad(f.look, ((i * 0.618) % 1.0 - 0.5) * 2.6).mad(s, Math.cos(a) * r * 0.5).mad(q, Math.sin(a) * r * 0.5);
                p = p.lerp(to, e);
                d = d.lerp(f.look, e).norm();
                size *= 1 - 0.25 * e;
            }
            if (g >= 0.98f) continue;
            V3 flat = p.sub(f.eye);
            V3 up = flat.sub(d.mul(flat.dot(d)));
            up = up.len() < 0.05 ? d.side() : up.norm();
            MetalFx.piece(c, mesh(b.shape, b.variant), p, d, up.rot(d, Math.sin(t * 0.06 + b.seed) * 0.35), size, b.tint, w.light(p.x, p.y + 0.3, p.z));
        }
    }
}
