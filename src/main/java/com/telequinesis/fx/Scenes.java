package com.telequinesis.fx;

import java.util.Random;

/** Composición de cada efecto: qué piezas salen, cuántas y con qué ritmo. */
public final class Scenes {
    /** Escala de los destellos; se baja cuando ocurren pegados a la cámara. */
    public static float near = 1f;

    private Scenes() {}

    private static Shapes.Flash flash(float life, V3 p, int cell, float size, int rgb, float alpha, float rot) {
        return new Shapes.Flash(life, p, cell, size * near, rgb, alpha * (0.4f + 0.6f * near), rot);
    }

    private static V3 dir(Random r) {
        double y = r.nextDouble() * 2 - 1, a = r.nextDouble() * Math.PI * 2, k = Math.sqrt(1 - y * y);
        return new V3(Math.cos(a) * k, y, Math.sin(a) * k);
    }

    private static float rnd(Random r, double a, double b) {
        return (float) (a + r.nextDouble() * (b - a));
    }

    private static void sparks(FxWorld w, V3 p, int n, double speed, Palette pal, float size, float life) {
        Random r = w.random();
        for (int i = 0; i < n; i++) {
            V3 v = dir(r).mul(speed * rnd(r, 0.3, 1));
            w.add(new Shapes.Mote(life * rnd(r, 0.6, 1.3), p, v, FxCanvas.STREAK, size, size * 0.2f, pal.core, (i & 1) == 0 ? pal.main : pal.alt, 1f).drag(0.87f).stretch(1.7f).gravity(0.004f));
        }
    }

    private static void dustRing(FxWorld w, V3 g, int n, double speed, double r0, float size, int rgb) {
        Random r = w.random();
        float l = w.light(g.x, g.y + 0.5, g.z);
        int c = Palette.mix(0x000000, rgb, 0.35f + 0.65f * l);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + r.nextDouble() * 0.3;
            V3 d = new V3(Math.cos(a), 0, Math.sin(a));
            V3 p = g.mad(d, r0).add(0, 0.15, 0);
            w.add(new Shapes.Puff(rnd(r, 18, 34), p, d.mul(speed * rnd(r, 0.6, 1.2)).add(0, 0.02, 0), size * 0.5f, size * rnd(r, 1.4, 2.4), c, 0.50f, rnd(r, 0, 6.28), 0.003f, (i & 1) == 0));
        }
    }

    private static void chunks(FxWorld w, V3 g, int n, double spread, double up, double out, float size, float life) {
        Random r = w.random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = Math.sqrt(r.nextDouble()) * spread;
            double x = g.x + Math.cos(a) * q, z = g.z + Math.sin(a) * q;
            int m = w.groundMaterial(x, g.y + 0.5, z);
            if (m < 0) continue;
            double fy = w.groundY(x, g.y + 0.5, z);
            V3 v = new V3(Math.cos(a) * out * rnd(r, 0.4, 1.2), up * rnd(r, 0.5, 1.2), Math.sin(a) * out * rnd(r, 0.4, 1.2));
            w.add(new Shapes.Chunk(life * rnd(r, 0.7, 1.2), new V3(x, fy + 0.1, z), v, size * rnd(r, 0.4, 1.3), m, w.light(x, fy + 0.6, z), fy, r));
        }
    }

    // ------------------------------------------------------------------

    /** Encender el poder: primero se junta la energía y luego estalla. */
    public static void gather(FxWorld w, V3 feet, Palette pal) {
        Random r = w.random();
        V3 c = feet.add(0, 1.1, 0);
        for (int i = 0; i < 46; i++) {
            V3 d = dir(r);
            V3 p = c.mad(d, rnd(r, 2.2, 4.2));
            w.add(new Shapes.Mote(rnd(r, 11, 15), p, d.cross(V3.UP).mul(0.16), FxCanvas.STREAK, 0.035f, 0.05f, pal.main, pal.core, 1f).drag(0.90f).stretch(1.4f).pull(c, 0.075f, 0.03f));
        }
        w.add(new Shapes.Decal(46, feet.add(0, 0.03, 0), FxCanvas.SIGIL, 2.3f, pal.core, pal.main, 0.85f, 0, 0.035f, 12));
    }

    public static void awaken(FxWorld w, V3 feet, Palette pal) {
        Random r = w.random();
        V3 c = feet.add(0, 1.2, 0);
        w.add(flash(9, c, FxCanvas.GLOW, 4.2f, pal.main, 1f, 0));
        w.add(flash(7, c, FxCanvas.FLARE, 3.4f, pal.core, 1f, 0.3f));
        w.add(new Shapes.Shell(17, c, 0.4f, 6.5f, pal.alt, 0.95f, 2.2f));
        w.add(new Shapes.Pillar(24, feet, 0.85f, 13f, pal, 0.95f));
        w.add(new Shapes.Ring(16, feet.add(0, 0.08, 0), V3.UP, 0.4f, 7.2f, 0.75f, pal.main, pal.main, 0.95f));
        w.add(new Shapes.Ring(22, feet.add(0, 0.12, 0), V3.UP, 0.3f, 4.6f, 0.40f, pal.alt, pal.alt, 0.85f).delay(4));
        w.add(new Shapes.Crown(15, feet.add(0, 0.02, 0), 0.6f, 4.2f, 1.7f, pal, 0.65f, r.nextFloat() * 9));
        sparks(w, c, 60, 0.75, pal, 0.045f, 20);
        dustRing(w, feet, 20, 0.34, 0.7, 0.55f, 0xB8AEA2);
        hoverChunks(w, feet, 26, 3.4, 90);
    }

    /** Piedritas del suelo que se quedan flotando alrededor. */
    public static void hoverChunks(FxWorld w, V3 feet, int n, double spread, float hover) {
        Random r = w.random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = 0.7 + Math.sqrt(r.nextDouble()) * spread;
            double x = feet.x + Math.cos(a) * q, z = feet.z + Math.sin(a) * q;
            int m = w.groundMaterial(x, feet.y + 0.5, z);
            if (m < 0) continue;
            double fy = w.groundY(x, feet.y + 0.5, z);
            float s = (float) (0.028 + 0.075 * Math.pow(r.nextDouble(), 2.2));
            w.add(new Shapes.Chunk(hover * rnd(r, 0.7, 1.1) + 26, new V3(x, fy + 0.05, z), new V3((r.nextDouble() - .5) * 0.02, rnd(r, 0.05, 0.13), (r.nextDouble() - .5) * 0.02),
                    s, m, w.light(x, fy + 0.6, z), fy, r, hover * rnd(r, 0.6, 1.0), fy + rnd(r, 0.5, 2.3)));
        }
    }

    public static void sleep(FxWorld w, V3 feet, Palette pal) {
        Random r = w.random();
        V3 c = feet.add(0, 1.1, 0);
        w.add(new Shapes.Shell(14, c, 2.2f, 0.4f, pal.main, 0.6f, 2f));
        for (int i = 0; i < 24; i++) w.add(new Shapes.Mote(rnd(r, 14, 26), c.mad(dir(r), rnd(r, 0.4, 1.0)), new V3(0, -0.02, 0), FxCanvas.HOT, 0.06f, 0.01f, pal.core, pal.main, 0.8f).gravity(0.004f));
    }

    public static void grab(FxWorld w, V3 at, double size, Palette pal) {
        Random r = w.random();
        w.add(flash(8, at, FxCanvas.GLOW, (float) size * 2.2f, pal.main, 0.9f, 0));
        w.add(new Shapes.Shell(10, at, (float) size * 1.9f, (float) size * 0.75f, pal.alt, 0.9f, 1.8f));
        for (int i = 0; i < 26; i++) {
            V3 d = dir(r);
            w.add(new Shapes.Mote(rnd(r, 8, 13), at.mad(d, size * rnd(r, 1.6, 2.4)), d.cross(V3.UP).mul(0.12), FxCanvas.STREAK, 0.03f, 0.03f, pal.core, pal.main, 1f).stretch(1.5f).pull(at, 0.07f, 0.03f));
        }
    }

    /** Destello corto en la mano al lanzar, y anillo en la dirección del tiro. */
    public static void launch(FxWorld w, V3 at, V3 d, double size, Palette pal) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(flash(7, at, FxCanvas.FLARE, (float) size * 2.0f, pal.core, 1f, r.nextFloat()));
        w.add(flash(8, at, FxCanvas.GLOW, (float) size * 2.4f, pal.main, 0.9f, 0));
        for (int k = 0; k < 3; k++) w.add(new Shapes.Ring(12, at.mad(n, k * 1.0), n, 0.3f, (float) size * (2.3f - k * 0.5f), 0.28f, pal.main, pal.alt, 0.9f).delay(k * 1.6f));
        w.add(new Shapes.Rays(10, at, n, 0.32f, 26, 6f, pal, 0.9f, r));
    }

    public static void punch(FxWorld w, V3 at, V3 d, float force, Palette pal) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(flash(6, at, FxCanvas.FLARE, 1.5f * force, pal.core, 1f, r.nextFloat() * 1.5f));
        w.add(flash(7, at, FxCanvas.GLOW, 1.7f * force, pal.main, 0.85f, 0));
        w.add(new Shapes.Ring(9, at, n, 0.15f, 1.7f * force, 0.26f, pal.main, pal.alt, 1f));
        w.add(new Shapes.Ring(12, at.mad(n, 0.45), n, 0.1f, 1.1f * force, 0.16f, pal.alt, pal.main, 0.8f).delay(2));
        w.add(new Shapes.Front(11, at.mad(n, -0.6), n, 2.6f * force, 0.7f, pal, 0.75f));
        w.add(new Shapes.Rays(8, at, n, 0.75f, 16, 2.6f * force, pal, 0.9f, r));
        sparks(w, at, 14, 0.42 * force, pal, 0.03f, 11);
    }

    public static void push(FxWorld w, V3 o, V3 d, double reach, Palette pal) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(flash(9, o, FxCanvas.GLOW, 2.8f, pal.main, 1f, 0));
        w.add(flash(7, o, FxCanvas.FLARE, 2.6f, pal.core, 1f, 0.4f));
        w.add(new Shapes.Front(19, o, n, (float) reach, 0.80f, pal, 1f));
        w.add(new Shapes.Front(25, o, n, (float) reach * 0.82f, 0.62f, pal, 0.7f));
        w.add(new Shapes.Rays(15, o, n, 0.70f, 70, (float) reach * 0.95f, pal, 0.85f, r));
        for (int k = 0; k < 4; k++) w.add(new Shapes.Ring(15, o.mad(n, 1.2 + k * 1.9), n, 0.4f, 1.6f + k * 1.25f, 0.34f, pal.main, pal.alt, 0.75f - k * 0.12f).delay(k * 1.7f));
        // el frente levanta polvo y piedras al ras del suelo
        V3 h = new V3(n.x, 0, n.z).norm();
        double gy = w.groundY(o.x, o.y, o.z);
        if (o.y - gy < 3.2 && n.y < 0.45) {
            for (int i = 0; i < 40; i++) {
                double q = rnd(r, 1.5, reach * 0.8), a = (r.nextDouble() - 0.5) * 1.35;
                V3 e = h.rot(V3.UP, a);
                double x = o.x + e.x * q, z = o.z + e.z * q, fy = w.groundY(x, o.y, z);
                float l = 0.35f + 0.65f * w.light(x, fy + 0.6, z);
                w.add(new Shapes.Puff(rnd(r, 16, 32), new V3(x, fy + 0.2, z), e.mul(rnd(r, 0.25, 0.6)).add(0, 0.05, 0), 0.3f, rnd(r, 0.8, 1.7), Palette.mix(0, 0xBBB2A6, l), 0.42f, rnd(r, 0, 6.28), 0.004f, (i & 1) == 0));
                int m = w.groundMaterial(x, o.y, z);
                if (m >= 0 && i % 2 == 0) w.add(new Shapes.Chunk(rnd(r, 26, 44), new V3(x, fy + 0.1, z), e.mul(rnd(r, 0.25, 0.65)).add(0, rnd(r, 0.12, 0.34), 0), rnd(r, 0.03, 0.10), m, w.light(x, fy + 0.6, z), fy, r));
            }
        }
    }

    public static void pull(FxWorld w, V3 o, V3 d, double reach, Palette pal) {
        Random r = w.random();
        V3 n = d.norm(), s = n.side(), u = n.cross(s);
        for (int i = 0; i < 90; i++) {
            double q = rnd(r, 3, reach), a = r.nextDouble() * Math.PI * 2, e = q * 0.55 * Math.sqrt(r.nextDouble());
            V3 p = o.mad(n, q).mad(s, Math.cos(a) * e).mad(u, Math.sin(a) * e);
            w.add(new Shapes.Mote(rnd(r, 12, 22), p, n.cross(p.sub(o)).norm().mul(0.10), FxCanvas.STREAK, 0.035f, 0.045f, (i & 1) == 0 ? pal.main : pal.alt, pal.core, 0.95f).drag(0.93f).stretch(1.6f).pull(o, 0.085f, 0.02f));
        }
        for (int k = 0; k < 5; k++) w.add(new Shapes.Ring(13, o.mad(n, 1.0 + (4 - k) * 2.0), n, 1.4f + (4 - k) * 1.1f, 0.3f, 0.30f, pal.alt, pal.main, 0.8f).delay(k * 1.8f));
        w.add(flash(12, o, FxCanvas.SWIRL, 1.7f, pal.main, 0.9f, 0));
        w.add(flash(10, o, FxCanvas.GLOW, 2.0f, pal.main, 0.8f, 0));
    }

    /** Golpe de algo contra una pared, el suelo u otra criatura. */
    public static void impact(FxWorld w, V3 p, float force, Palette pal) {
        Random r = w.random();
        float f = Math.min(2.6f, 0.6f + force);
        w.add(flash(6, p, FxCanvas.FLARE, 1.5f * f, pal.core, 1f, r.nextFloat()));
        w.add(flash(9, p, FxCanvas.GLOW, 1.9f * f, pal.main, 0.8f, 0));
        w.add(new Shapes.Shell(11, p, 0.3f, 2.1f * f, pal.alt, 0.75f, 2f));
        sparks(w, p, (int) (14 * f), 0.5 * f, pal, 0.035f, 14);
        double gy = w.groundY(p.x, p.y, p.z);
        if (p.y - gy < 1.8) {
            V3 g = new V3(p.x, gy, p.z);
            dustRing(w, g, (int) (8 * f), 0.18 * f, 0.4, 0.4f * f, 0xB8AEA2);
            chunks(w, g, (int) (9 * f), 0.8 * f, 0.30 * f, 0.16 * f, 0.075f, 34);
            w.add(new Shapes.Decal(34, g.add(0, 0.02, 0), FxCanvas.CRACKS, 1.1f * f, pal.core, pal.main, 0.85f, r.nextFloat() * 6, 0, 3));
        }
    }

    public static void slam(FxWorld w, V3 g, double radius, Palette pal) {
        Random r = w.random();
        float R = (float) radius;
        w.add(flash(10, g.add(0, 0.8, 0), FxCanvas.GLOW, 6.5f, pal.main, 1f, 0));
        w.add(flash(8, g.add(0, 0.6, 0), FxCanvas.FLARE, 5.2f, pal.core, 1f, 0.2f));
        w.add(new Shapes.Ring(20, g.add(0, 0.10, 0), V3.UP, 0.5f, R * 1.25f, 1.15f, pal.main, pal.main, 1f));
        w.add(new Shapes.Ring(27, g.add(0, 0.16, 0), V3.UP, 0.4f, R * 0.95f, 0.65f, pal.alt, pal.main, 0.95f).delay(3));
        w.add(new Shapes.Ring(18, g.add(0, 1.0, 0), V3.UP, 0.5f, R * 0.85f, 0.45f, pal.core, pal.alt, 0.55f).delay(1));
        w.add(new Shapes.Crown(19, g.add(0, 0.02, 0), 0.8f, R * 0.95f, 3.1f, pal, 0.85f, r.nextFloat() * 9));
        w.add(new Shapes.Shell(15, g.add(0, 0.4, 0), 0.5f, R * 0.95f, pal.alt, 0.7f, 2.4f));
        w.add(new Shapes.Pillar(16, g, 1.1f, 9f, pal, 0.8f));
        w.add(new Shapes.Decal(90, g.add(0, 0.025, 0), FxCanvas.CRACKS, R * 0.82f, pal.core, pal.main, 1f, r.nextFloat() * 6, 0, 5));
        w.add(new Shapes.Rays(13, g.add(0, 0.5, 0), V3.UP, 1.35f, 60, 6.5f, pal, 0.8f, r));
        dustRing(w, g, 40, 0.62, 1.0, 1.05f, 0xB8AEA2);
        dustRing(w, g, 22, 0.28, 0.6, 1.3f, 0xA79C90);
        chunks(w, g, 70, 2.6, 0.62, 0.30, 0.13f, 56);
        sparks(w, g.add(0, 0.6, 0), 60, 1.0, pal, 0.05f, 20);
        // los bloques de alrededor brincan en ola
        int k = (int) Math.ceil(radius);
        for (int i = -k; i <= k; i++) {
            for (int j = -k; j <= k; j++) {
                double d = Math.sqrt(i * i + j * j);
                if (d < 1.9 || d > radius) continue;
                double x = Math.floor(g.x) + i + 0.5, z = Math.floor(g.z) + j + 0.5;
                int m = w.groundMaterial(x, g.y + 0.5, z);
                if (m < 0) continue;
                double fy = w.groundY(x, g.y + 0.5, z);
                if (Math.abs(fy - Math.rint(fy)) > 0.01 || Math.abs(fy - g.y) > 3) continue;
                float h = (float) (0.62 * (1 - d / (radius + 1)) + 0.10);
                w.add(new Shapes.WaveBlock(new V3(x, fy - 0.5, z), (float) d * 1.25f, h, m, w.light(x, fy + 0.6, z), i / d, j / d));
            }
        }
    }

    /** Aterrizaje normal con el poder encendido. */
    public static void land(FxWorld w, V3 g, float force, Palette pal) {
        float f = Math.min(1.8f, force);
        w.add(new Shapes.Ring(13, g.add(0, 0.08, 0), V3.UP, 0.3f, 2.7f * f, 0.35f, pal.main, pal.alt, 0.8f));
        w.add(flash(8, g.add(0, 0.2, 0), FxCanvas.GLOW, 1.8f * f, pal.main, 0.6f, 0));
        dustRing(w, g, (int) (13 * f), 0.24 * f, 0.4, 0.5f, 0xB8AEA2);
        chunks(w, g, (int) (10 * f), 0.9, 0.24, 0.12, 0.06f, 30);
    }

    public static void shieldBurst(FxWorld w, V3 c, double r, Palette pal) {
        w.add(new Shapes.Shell(13, c, (float) r, (float) r * 3.1f, pal.alt, 0.95f, 1.8f));
        w.add(new Shapes.Shell(18, c, (float) r * 0.9f, (float) r * 2.3f, pal.main, 0.8f, 2.4f));
        w.add(flash(8, c, FxCanvas.GLOW, (float) r * 2.6f, pal.main, 0.8f, 0));
        sparks(w, c, 46, 0.85, pal, 0.04f, 16);
    }

    public static void shieldHit(FxWorld w, V3 p, V3 n, Palette pal) {
        w.add(flash(7, p, FxCanvas.FLARE, 0.9f, pal.core, 1f, w.random().nextFloat()));
        w.add(new Shapes.Ring(9, p, n, 0.1f, 1.1f, 0.18f, pal.alt, pal.main, 0.9f));
        sparks(w, p, 9, 0.3, pal, 0.025f, 9);
    }

    /** Arranca bloques del suelo. */
    public static void rip(FxWorld w, V3 g, Palette pal) {
        Random r = w.random();
        w.add(new Shapes.Decal(56, g.add(0, 0.025, 0), FxCanvas.CRACKS, 3.4f, pal.core, pal.main, 0.95f, r.nextFloat() * 6, 0, 8));
        w.add(new Shapes.Ring(18, g.add(0, 0.08, 0), V3.UP, 0.6f, 4.8f, 0.55f, pal.main, pal.main, 0.85f));
        w.add(new Shapes.Crown(18, g.add(0, 0.02, 0), 1.2f, 3.6f, 1.6f, pal, 0.55f, r.nextFloat() * 9));
        dustRing(w, g, 26, 0.16, 2.2, 0.9f, 0xA79C90);
        chunks(w, g, 44, 3.4, 0.36, 0.06, 0.09f, 44);
    }

    public static void levitate(FxWorld w, V3 g, double radius, Palette pal) {
        Random r = w.random();
        float R = (float) radius;
        w.add(new Shapes.Ring(24, g.add(0, 0.1, 0), V3.UP, 0.5f, R, 1.0f, pal.main, pal.main, 0.95f));
        w.add(new Shapes.Ring(32, g.add(0, 0.14, 0), V3.UP, 0.4f, R * 0.96f, 0.5f, pal.alt, pal.main, 0.8f).delay(5));
        w.add(flash(13, g.add(0, 0.5, 0), FxCanvas.GLOW, 4.4f, pal.main, 0.7f, 0));
        hoverChunks(w, g, 90, radius - 1, 120);
        for (int i = 0; i < 50; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = Math.sqrt(r.nextDouble()) * radius;
            w.add(new Shapes.Mote(rnd(r, 30, 60), g.add(Math.cos(a) * q, 0.1, Math.sin(a) * q), new V3(0, rnd(r, 0.05, 0.14), 0), FxCanvas.HOT, 0.05f, 0.09f, pal.core, pal.main, 0.8f).drag(0.985f));
        }
    }

    public static void groundThem(FxWorld w, V3 g, double radius, Palette pal) {
        float R = (float) radius;
        w.add(new Shapes.Ring(16, g.add(0, 0.1, 0), V3.UP, R, 0.8f, 0.9f, pal.main, pal.main, 0.9f));
        for (int k = 0; k < 4; k++) w.add(new Shapes.Ring(11, g.add(0, 5.0 - k * 1.3, 0), V3.UP, R * 0.9f, R * 0.98f, 0.55f, pal.alt, pal.main, 0.8f).delay(k * 1.3f));
        w.add(new Shapes.Crown(14, g.add(0, 0.02, 0), R * 0.4f, R, 1.8f, pal, 0.6f, w.random().nextFloat() * 9));
        dustRing(w, g, 34, 0.3, radius * 0.4, 1.0f, 0xB8AEA2);
    }

    public static void collapse(FxWorld w, V3 o, double r, Palette pal) {
        Random q = w.random();
        w.add(flash(15, o, FxCanvas.GLOW, (float) r * 13f, pal.main, 1f, 0));
        w.add(flash(11, o, FxCanvas.HOT, (float) r * 11f, 0xFFFFFF, 1f, 0));
        w.add(flash(13, o, FxCanvas.FLARE, (float) r * 14f, pal.core, 1f, 0.35f));
        w.add(new Shapes.Shell(22, o, 0.3f, (float) r * 13f, pal.alt, 1f, 1.7f));
        w.add(new Shapes.Shell(30, o, 0.3f, (float) r * 9f, pal.main, 0.95f, 2.4f));
        w.add(new Shapes.Ring(26, o, new V3(0.25, 1, 0.1).norm(), 0.5f, (float) r * 15f, 1.4f, pal.core, pal.main, 1f));
        w.add(new Shapes.Ring(34, o, new V3(-0.3, 1, 0.25).norm(), 0.5f, (float) r * 11f, 0.8f, pal.alt, pal.alt, 0.9f).delay(3));
        for (int k = -1; k <= 1; k += 2) w.add(new Shapes.Rays(20, o, new V3(0.12 * k, k, 0.05), 0.10f, 26, 16f, pal, 1f, q));
        w.add(new Shapes.Rays(18, o, V3.UP, 3.14f, 90, 11f, pal, 0.9f, q));
        sparks(w, o, 110, 1.5, pal, 0.06f, 26);
        double gy = w.groundY(o.x, o.y, o.z);
        if (o.y - gy < 6) {
            V3 g = new V3(o.x, gy, o.z);
            dustRing(w, g, 34, 0.6, 1.2, 1.2f, 0xA79C90);
            chunks(w, g, 60, 3.6, 0.6, 0.3, 0.12f, 60);
            w.add(new Shapes.Decal(90, g.add(0, 0.025, 0), FxCanvas.CRACKS, 6f, pal.core, pal.main, 0.95f, q.nextFloat() * 6, 0, 5));
        }
    }

    public static void sense(FxWorld w, V3 head, Palette pal) {
        double gy = w.groundY(head.x, head.y, head.z);
        w.add(flash(16, head, FxCanvas.RING_SOFT, 0.9f, pal.alt, 0.9f, 0));
        w.add(flash(14, head, FxCanvas.GLOW, 1.3f, pal.main, 0.8f, 0));
        for (int k = 0; k < 3; k++) {
            w.add(new Shapes.Shell(34, head, 0.4f, 38f, k == 1 ? pal.alt : pal.main, 0.75f, 2.6f).delay(k * 6));
            w.add(new Shapes.Ring(34, new V3(head.x, gy + 0.12, head.z), V3.UP, 0.5f, 38f, 1.3f, pal.main, pal.alt, 0.7f).delay(k * 6));
        }
    }

    public static void boost(FxWorld w, V3 o, V3 d, Palette pal) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(flash(8, o, FxCanvas.GLOW, 3.6f, pal.main, 1f, 0));
        for (int k = 0; k < 4; k++) w.add(new Shapes.Ring(17 + k * 2, o.mad(n, -k * 0.95), n, 0.3f, 4.6f - k * 0.75f, 0.60f, pal.main, pal.alt, 0.95f - k * 0.16f).delay(k * 1.3f));
        w.add(new Shapes.Shell(13, o, 0.4f, 4.2f, pal.alt, 0.7f, 1.9f));
        w.add(new Shapes.Rays(14, o, n.mul(-1), 0.42f, 44, 8f, pal, 0.95f, r));
        for (int i = 0; i < 26; i++) {
            double a = i * Math.PI * 2 / 26;
            V3 e = n.side().rot(n, a);
            w.add(new Shapes.Puff(rnd(r, 12, 22), o.mad(e, 0.7), e.mul(0.34).mad(n, -0.12), 0.35f, rnd(r, 0.9, 1.5), 0xEAF2FF, 0.34f, rnd(r, 0, 6.28), 0f, (i & 1) == 0));
        }
        sparks(w, o, 30, 0.7, pal, 0.04f, 14);
    }

    /** Partículas sueltas alrededor de algo que se está sosteniendo. */
    public static void holdMotes(FxWorld w, V3 o, double rx, double ry, Palette pal, float crush) {
        Random r = w.random();
        V3 d = dir(r);
        if (crush > 0.3f) {
            for (int i = 0; i < 3; i++) {
                V3 e = dir(r);
                w.add(new Shapes.Mote(rnd(r, 7, 12), o.mad(e, Math.max(rx, ry) * 2), e.cross(V3.UP).mul(0.1), FxCanvas.STREAK, 0.03f, 0.02f, pal.core, pal.main, 1f).stretch(1.5f).pull(o, 0.08f, 0.02f));
            }
        } else {
            w.add(new Shapes.Mote(rnd(r, 16, 28), o.add(d.x * rx, d.y * ry, d.z * rx), new V3(d.x * 0.01, 0.035, d.z * 0.01), FxCanvas.HOT, 0.055f, 0.015f, pal.core, pal.main, 0.9f));
        }
    }

    /** Rastro de algo lanzado con la mente. */
    public static void thrown(FxWorld w, V3 p, V3 v, double size, Palette pal) {
        Random r = w.random();
        double sp = v.len();
        if (sp < 0.15) return;
        for (int i = 0; i < 3; i++) {
            V3 q = p.mad(dir(r), size * 0.5);
            w.add(new Shapes.Mote(rnd(r, 9, 17), q, v.mul(0.15), FxCanvas.STREAK, 0.05f, 0.015f, pal.core, (i & 1) == 0 ? pal.main : pal.alt, 0.9f).stretch(2f).drag(0.88f));
        }
        w.add(new Shapes.Mote(11, p, v.mul(0.05), FxCanvas.GLOW, (float) size * 0.9f, (float) size * 0.2f, pal.main, pal.main, 0.35f));
    }
}
