package com.telequinesis.fx;

import java.util.Random;

/** Composición de cada efecto: qué piezas salen, cuántas y con qué ritmo. */
public final class Scenes {
    /** Escala de lo que pasa pegado a la cámara. */
    public static float near = 1f;

    private Scenes() {}

    private static V3 dir(Random r) {
        double y = r.nextDouble() * 2 - 1, a = r.nextDouble() * Math.PI * 2, k = Math.sqrt(1 - y * y);
        return new V3(Math.cos(a) * k, y, Math.sin(a) * k);
    }

    private static float rnd(Random r, double a, double b) {
        return (float) (a + r.nextDouble() * (b - a));
    }

    private static int lit(FxWorld w, V3 g) {
        return Palette.mix(0x000000, w.groundColor(g.x, g.y, g.z), 0.30f + 0.70f * w.light(g.x, g.y + 0.5, g.z));
    }

    /** Polvo del color del suelo que sale en anillo. */
    private static void dustRing(FxWorld w, V3 g, int n, double speed, double r0, float size, float alpha) {
        Random r = w.random();
        int c = lit(w, g);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + r.nextDouble() * 0.3;
            V3 d = new V3(Math.cos(a), 0, Math.sin(a)), p = g.mad(d, r0).add(0, 0.15, 0);
            w.add(new Shapes.Puff(rnd(r, 20, 40), p, d.mul(speed * rnd(r, 0.55, 1.25)).add(0, 0.025, 0), size * 0.5f, size * rnd(r, 1.5, 2.7), c, alpha, rnd(r, 0, 6.28), 0.003f, (i & 1) == 0));
        }
    }

    private static void dust(FxWorld w, V3 p, int n, double spread, double speed, float size, float alpha) {
        Random r = w.random();
        int c = lit(w, p);
        for (int i = 0; i < n; i++) {
            w.add(new Shapes.Puff(rnd(r, 16, 34), p.mad(dir(r), rnd(r, 0, spread)), dir(r).mul(speed * rnd(r, 0.4, 1)).add(0, speed * 0.3, 0), size * 0.5f, size * rnd(r, 1.3, 2.3), c, alpha, rnd(r, 0, 6.28), 0.002f, (i & 1) == 0));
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

    /** Piedritas del suelo que se quedan flotando alrededor. */
    public static void hoverChunks(FxWorld w, V3 feet, int n, double spread, float hover) {
        Random r = w.random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = 0.7 + Math.sqrt(r.nextDouble()) * spread;
            double x = feet.x + Math.cos(a) * q, z = feet.z + Math.sin(a) * q;
            int m = w.groundMaterial(x, feet.y + 0.5, z);
            if (m < 0) continue;
            double fy = w.groundY(x, feet.y + 0.5, z);
            float s = (float) (0.022 + 0.055 * Math.pow(r.nextDouble(), 2.4));
            w.add(new Shapes.Chunk(hover * rnd(r, 0.7, 1.1) + 26, new V3(x, fy + 0.05, z), new V3((r.nextDouble() - .5) * 0.02, rnd(r, 0.05, 0.13), (r.nextDouble() - .5) * 0.02),
                    s, m, w.light(x, fy + 0.6, z), fy, r, hover * rnd(r, 0.6, 1.0), fy + rnd(r, 0.4, 1.7)));
        }
    }

    /** Los bloques brincan al paso de la onda. */
    private static void groundWave(FxWorld w, V3 g, double from, double to, double speed, float height) {
        Random r = w.random();
        for (int x = (int) -Math.ceil(to); x <= to; x++) {
            for (int z = (int) -Math.ceil(to); z <= to; z++) {
                double bx = Math.floor(g.x) + x + 0.5, bz = Math.floor(g.z) + z + 0.5, dx = bx - g.x, dz = bz - g.z, d = Math.sqrt(dx * dx + dz * dz);
                if (d < from || d > to) continue;
                int m = w.groundMaterial(bx, g.y + 0.5, bz);
                if (m < 0) continue;
                double fy = w.groundY(bx, g.y + 0.5, bz);
                if (Math.abs(fy - g.y) > 1.6) continue;
                float h = height * (float) (1 - d / (to + 2)) * rnd(r, 0.7, 1.2);
                w.add(new Shapes.WaveBlock(new V3(bx, fy - 0.5, bz), (float) (d / speed), h, m, w.light(bx, fy + 0.6, bz), dx / d, dz / d));
            }
        }
    }

    // ------------------------------------------------------------------

    public static void awaken(FxWorld w, V3 feet) {
        V3 c = feet.add(0, 1.1, 0);
        w.add(new Air.Shock(16, c, 0.3f, 7.5f, 1.0f, 0.30f));
        w.add(new Air.Wave(22, feet.add(0, 0.05, 0), V3.UP, 0.3f, 9f, 1.7f, 0.55f, 0.14f));
        w.add(new Air.Wave(20, feet.add(0, 0.05, 0), V3.UP, 0.2f, 5f, 1.0f, 0.4f, 0.10f).delay(4));
        dustRing(w, feet, 26, 0.42, 0.7, 0.60f, 0.46f);
        hoverChunks(w, feet, 34, 3.4, 90);
        chunks(w, feet, 18, 1.4, 0.24, 0.16, 0.05f, 60);
        w.crack(feet.x, feet.y - 0.5, feet.z, 2.3, 0.75f);
    }

    public static void sleep(FxWorld w, V3 feet) {
        w.add(new Air.Shock(12, feet.add(0, 1, 0), 2.4f, 0.4f, 0.6f, 0.10f));
        dustRing(w, feet, 10, 0.10, 0.5, 0.4f, 0.28f);
    }

    public static void grab(FxWorld w, V3 at, double size) {
        w.add(new Air.Shock(9, at, (float) size * 2.0f, (float) size * 0.8f, 0.9f, 0.22f));
        V3 g = new V3(at.x, w.groundY(at.x, at.y, at.z), at.z);
        dustRing(w, g, 10, 0.13, 0.35, 0.36f, 0.38f);
        chunks(w, g, 8, 0.7, 0.20, 0.05, 0.045f, 50);
    }

    /** Lo aventó: el aire se rompe en anillos sobre la línea del tiro. */
    public static void launch(FxWorld w, V3 at, V3 d, double size) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(new Air.Shock(9, at, 0.3f, (float) size * 2.6f, 1.0f, 0.26f));
        for (int k = 0; k < 4; k++) w.add(new Air.Wave(13, at.mad(n, 0.6 + k * 1.7), n, 0.2f, (float) size * (2.1f - k * 0.3f), 0.7f, 0.42f, 0.16f).delay(k * 1.1f));
        w.add(new Shapes.Rays(9, at, n, 0.30f, 26, 8f, 0.42f, r));
        V3 g = new V3(at.x, w.groundY(at.x, at.y, at.z), at.z);
        if (at.y - g.y < 3) dust(w, g.add(0, 0.2, 0), 10, 0.7, 0.16, 0.45f, 0.36f);
    }

    public static void punch(FxWorld w, V3 at, V3 d, float force) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(new Air.Shock(8, at, 0.1f, 1.7f * force * near, 1.0f, 0.24f));
        w.add(new Air.Wave(10, at, n, 0.1f, 1.8f * force * near, 0.6f, 0.4f, 0.18f));
        w.add(new Shapes.Rays(7, at, n, 0.8f, 14, 2.6f * force, 0.40f * near, r));
    }

    /** Todo sale disparado: aire, polvo, bloques. */
    public static void wave(FxWorld w, V3 feet, double reach) {
        Random r = w.random();
        V3 c = feet.add(0, 1.1, 0);
        float R = (float) reach;
        w.add(new Air.Shock(20, c, 0.4f, R * 1.15f, 1.35f, 0.34f));
        w.add(new Air.Shock(24, c, 0.2f, R * 0.8f, 1.0f, 0.18f).delay(3));
        w.add(new Air.Wave(22, feet.add(0, 0.06, 0), V3.UP, 0.4f, R * 1.1f, 2.6f, 0.9f, 0.16f));
        w.add(new Air.Wave(26, feet.add(0, 0.06, 0), V3.UP, 0.3f, R * 0.7f, 1.6f, 0.6f, 0.10f).delay(4));
        for (int k = 0; k < 3; k++) dustRing(w, feet, 30, 0.75 - k * 0.2, 0.8 + k * 0.7, 0.85f, 0.46f);
        groundWave(w, feet, 1.3, reach * 0.85, 0.95, 0.62f);
        chunks(w, feet, 60, 4.5, 0.42, 0.50, 0.075f, 75);
        w.crack(feet.x, feet.y - 0.5, feet.z, 4.4, 1f);
        for (int i = 0; i < 26; i++) {
            V3 d = dir(r);
            if (d.y < -0.1) d = new V3(d.x, -d.y, d.z);
            w.add(new Shapes.Rays(11, c, d, 0.05f, 1, R * 0.9f, 0.32f, r));
        }
    }

    /** Choque contra lo que sea. {@code vel}: con qué velocidad venía. */
    public static void impact(FxWorld w, V3 at, V3 vel, float force) {
        V3 n = vel.len() < 0.05 ? V3.UP : vel.norm();
        w.add(new Air.Shock(10, at, 0.2f, 1.6f + 1.4f * force, 1.0f, 0.22f));
        w.add(new Air.Wave(14, at, n, 0.2f, 1.3f + 1.5f * force, 0.9f, 0.5f, 0.14f));
        dust(w, at, (int) (7 + 9 * force), 0.45, 0.16 + 0.09 * force, 0.42f, 0.46f);
        chunks(w, at, (int) (7 + 13 * force), 0.8, 0.22 + 0.08 * force, 0.20 + 0.08 * force, 0.06f, 60);
        V3 b = at.mad(n, 0.75);
        w.crack(b.x, b.y, b.z, 0.9 + 0.75 * force, Math.min(1f, 0.45f + 0.3f * force));
    }

    /** Azotón contra el suelo. */
    public static void flail(FxWorld w, V3 at, V3 side, float force) {
        w.add(new Air.Shock(9, at.add(0, 0.3, 0), 0.2f, 1.8f * force, 0.9f, 0.18f));
        w.add(new Air.Wave(15, at.add(0, 0.05, 0), V3.UP, 0.2f, 2.6f * force, 1.0f, 0.55f, 0.13f));
        dustRing(w, at, (int) (12 * force), 0.26 * force, 0.4, 0.55f, 0.48f);
        dust(w, at.add(0, 0.2, 0), (int) (6 * force), 0.6, 0.16, 0.5f, 0.42f);
        chunks(w, at, (int) (15 * force), 0.9, 0.32, 0.18, 0.07f, 70);
        groundWave(w, at, 0.4, 1.7 * force, 0.8, 0.34f);
        w.crack(at.x, at.y - 0.5, at.z, 1.4 * force, 0.95f);
    }

    public static void land(FxWorld w, V3 feet, float force) {
        w.add(new Air.Wave(15, feet.add(0, 0.05, 0), V3.UP, 0.2f, 2.4f * force, 0.9f, 0.45f, 0.12f));
        dustRing(w, feet, (int) (10 + 10 * force), 0.22 * force + 0.08, 0.4, 0.5f, 0.44f);
        chunks(w, feet, (int) (8 * force), 0.9, 0.2 * force, 0.12, 0.05f, 50);
        if (force > 1.15f) {
            w.add(new Air.Shock(12, feet.add(0, 0.6, 0), 0.3f, 3.0f * force, 1.0f, 0.22f));
            groundWave(w, feet, 0.8, 2.2 * force, 0.85, 0.36f * force);
            w.crack(feet.x, feet.y - 0.5, feet.z, 1.7 * force, 1f);
        }
    }

    /** Despegue: el suelo truena y el polvo se lo traga. */
    public static void takeoff(FxWorld w, V3 feet) {
        Random r = w.random();
        double g = w.groundY(feet.x, feet.y, feet.z);
        V3 f = new V3(feet.x, g, feet.z);
        boolean low = feet.y - g < 3.2;
        w.add(new Air.Shock(13, feet.add(0, 0.5, 0), 0.3f, 4.6f, 1.15f, 0.30f));
        w.add(new Air.Wave(16, feet.add(0, 0.4, 0), V3.UP, 0.2f, 4.2f, 1.3f, 0.6f, 0.20f));
        w.add(new Air.Wave(14, feet.add(0, 1.6, 0), V3.UP, 0.2f, 2.4f, 0.9f, 0.5f, 0.16f).delay(3));
        if (!low) return;
        for (int k = 0; k < 2; k++) dustRing(w, f, 24, 0.46 - k * 0.2, 0.5 + k * 0.4, 0.75f, 0.50f);
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * 6.28, q = r.nextDouble() * 0.8;
            w.add(new Shapes.Puff(rnd(r, 20, 38), f.add(Math.cos(a) * q, 0.2, Math.sin(a) * q), new V3(Math.cos(a) * 0.03, rnd(r, 0.10, 0.42), Math.sin(a) * 0.03), 0.35f, rnd(r, 0.9, 1.5), lit(w, f), 0.42f, rnd(r, 0, 6.28), 0.002f, true));
        }
        groundWave(w, f, 0.7, 4.0, 0.9, 0.42f);
        chunks(w, f, 34, 1.7, 0.42, 0.20, 0.07f, 75);
        w.crack(f.x, f.y - 0.5, f.z, 2.8, 1f);
    }

    /** Rompe la barrera del sonido. */
    public static void boost(FxWorld w, V3 at, V3 d) {
        Random r = w.random();
        V3 n = d.norm();
        w.add(new Air.Shock(13, at, 0.4f, 6.5f, 1.3f, 0.32f));
        for (int k = 0; k < 3; k++) w.add(new Air.Wave(18, at.mad(n, -k * 1.1), n, 0.3f, 5.2f - k * 1.2f, 1.3f, 0.7f, 0.22f).delay(k * 1.3f));
        V3 s = n.side(), u = n.cross(s);
        for (int i = 0; i < 30; i++) {
            double a = i * Math.PI * 2 / 30;
            V3 q = s.mul(Math.cos(a)).mad(u, Math.sin(a));
            w.add(new Shapes.Puff(rnd(r, 10, 20), at.mad(q, 0.8 * near + 0.2), q.mul(0.42).mad(n, -0.12), 0.35f, rnd(r, 0.9, 1.5), Palette.VAPOR, 0.34f * near, rnd(r, 0, 6.28), 0f, false));
        }
        double g = w.groundY(at.x, at.y, at.z);
        if (at.y - g < 5) dustRing(w, new V3(at.x, g, at.z), 26, 0.5, 0.8, 0.8f, 0.46f);
    }

    /** Estelas detrás de lo que salió volando. */
    public static void thrown(FxWorld w, V3 at, V3 v, double size) {
        double sp = v.len();
        if (sp < 0.35) return;
        Random r = w.random();
        for (int i = 0; i < 3; i++) {
            V3 p = at.mad(dir(r), size * 0.6);
            w.add(new Shapes.Mote(rnd(r, 7, 12), p, v.mul(0.25), FxCanvas.STREAK, 0.02f, 0.01f, Palette.VAPOR, Palette.VAPOR, 0.34f).stretch(1.2f).drag(0.8f));
        }
        w.add(new Air.Wave(9, at, v, (float) size * 0.5f, (float) size * 1.25f, 0.5f, 0.24f, 0.07f));
    }

    public static void rip(FxWorld w, V3 feet) {
        w.add(new Air.Wave(18, feet.add(0, 0.06, 0), V3.UP, 0.3f, 6f, 1.4f, 0.5f, 0.12f));
        dustRing(w, feet, 16, 0.22, 0.8, 0.5f, 0.42f);
        hoverChunks(w, feet, 14, 2.6, 40);
        w.crack(feet.x, feet.y - 0.5, feet.z, 2.0, 0.6f);
    }

    public static void spike(FxWorld w, V3 base, float height, boolean hit, int blood) {
        int m = w.groundMaterial(base.x, base.y + 0.2, base.z);
        if (m < 0) return;
        w.add(new Air.Spike(hit ? 92 : 58, base, height, m, w.light(base.x, base.y + 1, base.z), hit, blood, w.random()));
        dustRing(w, base, 12, 0.20, 0.3, 0.48f, 0.50f);
        dust(w, base.add(0, 0.4, 0), 6, 0.4, 0.14, 0.4f, 0.42f);
        chunks(w, base, 16, 0.6, 0.40, 0.14, 0.07f, 70);
        w.crack(base.x, base.y - 0.5, base.z, 1.6, 0.9f);
    }

    /** {@code roll}: inclinación del tajo en grados. */
    public static void slash(FxWorld w, V3 at, V3 d, float roll) {
        Random r = w.random();
        V3 n = d.norm(), right = n.cross(V3.UP).norm(), up = right.cross(n).norm();
        double a = Math.toRadians(roll);
        // mismo plano que usa el servidor para cortar
        V3 normal = up.mul(Math.cos(a)).mad(right, Math.sin(a)), side = n.cross(normal).norm();
        w.add(new Air.Blade(7, at, n, side, 19f, 0.72f));
        w.add(new Air.Blade(9, at, n, side, 13f, 0.60f));
        for (int i = 0; i < 9; i++) {
            double g = (r.nextDouble() * 2 - 1) * 0.6;
            V3 q = n.mul(Math.cos(g)).mad(side, Math.sin(g));
            w.add(new Shapes.Rays(8, at.mad(q, 1.0), q, 0.02f, 1, 13f, 0.32f, r));
        }
    }

    public static void vortexEnd(FxWorld w, V3 at, float size) {
        V3 g = new V3(at.x, w.groundY(at.x, at.y, at.z), at.z);
        w.add(new Air.Shock(20, at, 0.5f, size * 1.7f, 1.4f, 0.32f));
        w.add(new Air.Wave(24, g.add(0, 0.06, 0), V3.UP, 0.4f, size * 1.6f, 2.2f, 0.9f, 0.16f));
        for (int k = 0; k < 2; k++) dustRing(w, g, 30, 0.6 - k * 0.2, 0.8, 0.85f, 0.46f);
        chunks(w, g, 40, 2.4, 0.50, 0.40, 0.08f, 80);
        groundWave(w, g, 0.6, size, 0.9, 0.5f);
        w.crack(g.x, g.y - 0.5, g.z, 3.4, 1f);
    }

    /** Algo rebotó en el aire frente al cuerpo. */
    public static void bounce(FxWorld w, V3 at, V3 n) {
        w.add(new Air.Wave(10, at, n, 0.05f, 1.1f, 0.6f, 0.35f, 0.30f));
        w.add(new Air.Wave(12, at, n, 0.05f, 0.7f, 0.4f, 0.25f, 0.20f).delay(3));
    }

    /** Polvo que se levanta debajo de quien está agarrado. */
    public static void holdMotes(FxWorld w, V3 at, double wide) {
        Random r = w.random();
        double g = w.groundY(at.x, at.y, at.z);
        if (at.y - g > 5) return;
        double a = r.nextDouble() * 6.28, q = Math.sqrt(r.nextDouble()) * (0.4 + wide);
        V3 p = new V3(at.x + Math.cos(a) * q, g + 0.08, at.z + Math.sin(a) * q);
        w.add(new Shapes.Puff(rnd(r, 18, 34), p, new V3(-Math.sin(a) * 0.03, rnd(r, 0.04, 0.10), Math.cos(a) * 0.03), 0.06f, rnd(r, 0.14, 0.3), lit(w, p), 0.34f, rnd(r, 0, 6.28), 0.003f, true));
        if (r.nextInt(6) == 0) hoverChunks(w, new V3(at.x, g, at.z), 1, 0.4 + wide, 24);
    }

    /** Pasar volando bajito levanta lo que haya: polvo, nieve o agua. */
    public static void wake(FxWorld w, V3 at, V3 v) {
        double g = w.groundY(at.x, at.y, at.z), h = at.y - g;
        if (h > 5.5 || h < 0) return;
        Random r = w.random();
        V3 s = new V3(-v.z, 0, v.x).norm();
        float k = (float) (1 - h / 6);
        for (int i = -1; i <= 1; i += 2) {
            V3 p = new V3(at.x, g + 0.15, at.z).mad(s, i * rnd(r, 0.3, 0.8));
            w.add(new Shapes.Puff(rnd(r, 18, 36), p, s.mul(i * 0.16 * k).add(0, 0.05 * k, 0).mad(v, 0.18), 0.3f, rnd(r, 0.9, 1.7), lit(w, p), 0.42f * k, rnd(r, 0, 6.28), 0.002f, r.nextBoolean()));
        }
        if (r.nextInt(3) == 0) chunks(w, new V3(at.x, g, at.z), 2, 0.6, 0.2 * k, 0.12, 0.045f, 40);
    }

    /** El suelo se abre para dejar salir metal. */
    public static void breach(FxWorld w, V3 feet, float size) {
        double g = w.groundY(feet.x, feet.y + 0.5, feet.z);
        if (feet.y - g > 4) return;
        V3 f = new V3(feet.x, g, feet.z);
        w.add(new Air.Wave(18, f.add(0, 0.06, 0), V3.UP, 0.3f, 4.5f * size, 1.3f, 0.5f, 0.10f));
        dustRing(w, f, (int) (9 + 5 * size), 0.18 * size, 0.7, 0.45f, 0.40f);
        chunks(w, f, (int) (6 + 8 * size), 2.0 * size, 0.26, 0.10, 0.055f, 50);
        w.crack(f.x, f.y - 0.5, f.z, 1.6 * size, 0.7f);
    }

    /** Un pedazo de terreno se deshace contra lo que sea. {@code from}: de qué bloques estaba hecho. */
    public static void smash(FxWorld w, V3 at, V3 vel, float radius, int[] from) {
        Random r = w.random();
        V3 n = vel.len() < 0.05 ? new V3(0, -1, 0) : vel.norm();
        w.add(new Air.Shock(14, at, 0.4f, radius * 1.9f, 1.1f, 0.24f));
        w.add(new Air.Wave(18, at.add(0, 0.1, 0), V3.UP, 0.3f, radius * 1.8f, 1.6f, 0.7f, 0.14f));
        dust(w, at, (int) (12 + 6 * radius), radius * 0.6, 0.30, 0.85f, 0.48f);
        double fy = w.groundY(at.x, at.y + 0.6, at.z);
        float l = w.light(at.x, at.y + 1, at.z);
        for (int i = 0; i < Math.min(46, 10 + 8 * radius) && from.length > 0; i++) {
            V3 d = dir(r), v = d.mul(0.10 + 0.30 * r.nextDouble()).mad(n, 0.16).add(0, 0.16 + 0.2 * r.nextDouble(), 0);
            // unos cuantos grandes y muchos chicos
            w.add(new Shapes.Chunk(70, at.mad(d, r.nextDouble() * radius * 0.6).add(0, 0.4, 0), v, i % 5 == 0 ? rnd(r, 0.16, 0.30) : rnd(r, 0.05, 0.13), from[r.nextInt(from.length)], l, fy, r));
        }
        w.crack(at.x, at.y - 0.5, at.z, Math.min(5.5, radius + 1), 1f);
    }
}
