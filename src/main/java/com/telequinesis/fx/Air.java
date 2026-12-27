package com.telequinesis.fx;

/**
 * Energía invisible: no brilla, dobla lo que se ve a través de ella.
 * Cada superficie dice, para cada punto, qué parte del mundo se ve ahí en realidad.
 */
public final class Air {
    private Air() {}

    /** Burbuja de aire apretado: clara al centro y deforme en la orilla, como vidrio. */
    public static void bubble(FxCanvas c, V3 o, double rx, double ry, int seg, int rows, double k, float alpha, float rim) {
        if (alpha <= 0.01f) return;
        V3[] pp = new V3[seg + 1], pq = new V3[seg + 1];
        float[] pa = new float[seg + 1], pr = new float[seg + 1];
        V3 sun = new V3(-0.45, 0.80, 0.35).norm();
        for (int j = 0; j <= rows; j++) {
            double b = Math.PI * j / rows - Math.PI / 2, cb = Math.cos(b), sb = Math.sin(b);
            V3 lp = null, lq = null, lpp = null, lpq = null;
            float la = 0, lpa = 0, lr = 0, lpr = 0;
            for (int i = 0; i <= seg; i++) {
                double a = Math.PI * 2 * i / seg;
                V3 n = new V3(Math.cos(a) * cb, sb, Math.sin(a) * cb);
                V3 p = new V3(o.x + n.x * rx, o.y + n.y * ry, o.z + n.z * rx);
                double f = n.dot(c.cam.sub(p).norm()), e = 1 - Math.abs(f);
                // solo el lado que da a la cámara, y se desvanece justo en el borde
                float edge = (float) Math.max(0, Math.min(1, f * 7));
                float al = alpha * edge * (float) Math.min(1, e * e * 2.6);
                float rm = rim * edge * (float) (e * e * e) * (float) (0.55 + 0.75 * Math.max(0, n.dot(sun)));
                V3 q = p.mad(n, -k * e * e);
                if (j > 0 && i > 0 && f > -0.1) {
                    if (al + la + pa[i] + lpa > 0.02f) {
                        c.lens(lpp, lpq, lpa);
                        c.lens(pp[i], pq[i], pa[i]);
                        c.lens(p, q, al);
                        c.lens(lp, lq, la);
                    }
                    if (rm + lr + pr[i] + lpr > 0.01f) {
                        c.glow(lpp, Palette.AIR, lpr);
                        c.glow(pp[i], Palette.AIR, pr[i]);
                        c.glow(p, Palette.AIR, rm);
                        c.glow(lp, Palette.AIR, lr);
                    }
                }
                lpp = pp[i];
                lpq = pq[i];
                lpa = pa[i];
                lpr = pr[i];
                pp[i] = p;
                pq[i] = q;
                pa[i] = al;
                pr[i] = rm;
                lp = p;
                lq = q;
                la = al;
                lr = rm;
            }
        }
    }

    /** Arruga circular sobre un plano, como piedra en el agua. */
    public static void ripple(FxCanvas c, V3 o, V3 n, double r, double wide, double k, float alpha, float rim) {
        if (alpha <= 0.01f || r <= 0) return;
        V3 s = n.side(), t = n.cross(s);
        int seg = 44, rows = 4;
        V3 last = null;
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2 / seg;
            V3 d = s.mul(Math.cos(a)).mad(t, Math.sin(a));
            if (last != null) {
                for (int j = 0; j < rows; j++) {
                    double u = j / (double) rows, w = (j + 1) / (double) rows;
                    point(c, o, last, n, r, wide, k, alpha, u);
                    point(c, o, d, n, r, wide, k, alpha, u);
                    point(c, o, d, n, r, wide, k, alpha, w);
                    point(c, o, last, n, r, wide, k, alpha, w);
                }
            }
            last = d;
        }
        if (rim > 0.01f) c.ring(o, n, r, wide * 0.55, wide * 0.25, seg, Palette.AIR, Palette.LIGHT, rim);
    }

    private static void point(FxCanvas c, V3 o, V3 d, V3 n, double r, double wide, double k, float alpha, double u) {
        double q = Math.max(0, r + (u - 0.6) * wide), h = Math.sin(Math.PI * u);
        V3 p = o.mad(d, q).mad(n, 0.03 + h * 0.05 * wide);
        c.lens(p, p.mad(d, -k * h), alpha * (float) h);
    }

    /** Aire caliente a lo largo de una línea: tiembla hacia los lados. */
    public static void haze(FxCanvas c, V3[] p, float[] width, float[] alpha, int n, double k) {
        V3 pl = null, pr = null, ql = null, qr = null, pc = null, qc = null;
        float pa = 0;
        for (int i = 0; i < n; i++) {
            V3 t = p[Math.min(n - 1, i + 1)].sub(p[Math.max(0, i - 1)]);
            if (t.len() < 1.0e-6) continue;
            V3 s = t.cross(c.cam.sub(p[i])).norm();
            double m = k * (Math.sin(c.time * 0.9 + i * 1.7) * 0.6 + Math.sin(c.time * 1.7 + i * 0.9) * 0.4);
            V3 l = p[i].mad(s, width[i] * 0.5), r = p[i].mad(s, -width[i] * 0.5), q = p[i].mad(s, m).mad(c.up, m * 0.5);
            float a = alpha[i];
            if (pl != null && (a > 0.02f || pa > 0.02f)) {
                c.lens(pl, ql, 0);
                c.lens(pc, qc, pa);
                c.lens(p[i], q, a);
                c.lens(l, l, 0);
                c.lens(pc, qc, pa);
                c.lens(pr, qr, 0);
                c.lens(r, r, 0);
                c.lens(p[i], q, a);
            }
            pl = ql = l;
            pr = qr = r;
            pc = p[i];
            qc = q;
            pa = a;
        }
    }

    // ------------------------------------------------------------------ con tiempo de vida

    /** Onda de presión que se abre (o se cierra) en esfera. */
    public static final class Shock extends Fx {
        private final V3 o;
        private final float r0, r1, force, rim;

        public Shock(float life, V3 o, float r0, float r1, float force, float rim) {
            super(life);
            this.o = o;
            this.r0 = r0;
            this.r1 = r1;
            this.force = force;
            this.rim = rim;
        }

        public Shock delay(float d) { age = -d; return this; }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt < 0f) return;
            float t = t(pt), r = r0 + (r1 - r0) * out(t), a = (1f - t) * Math.min(1f, (age + pt) * 1.2f);
            bubble(c, o, r, r, 30, 18, force * r * 0.34 * (1f - t * 0.6f), Math.min(1f, a * 1.5f), rim * a);
        }
    }

    /** Arruga que corre por el suelo, o alrededor de una dirección. */
    public static final class Wave extends Fx {
        private final V3 o, n;
        private final float r0, r1, wide, force, rim;

        public Wave(float life, V3 o, V3 n, float r0, float r1, float wide, float force, float rim) {
            super(life);
            this.o = o;
            this.n = n.norm();
            this.r0 = r0;
            this.r1 = r1;
            this.wide = wide;
            this.force = force;
            this.rim = rim;
        }

        public Wave delay(float d) { age = -d; return this; }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt < 0f) return;
            float t = t(pt), a = (1f - t) * Math.min(1f, (age + pt) * 0.8f);
            ripple(c, o, n, r0 + (r1 - r0) * out(t), wide * (0.6f + 0.8f * t), force * (1f - 0.5f * t), Math.min(1f, a * 1.6f), rim * a);
        }
    }

    /** Hoja invisible: un arco delgadísimo que avanza y parte lo que toca. */
    public static final class Blade extends Fx {
        private final V3 o, dir, side;
        private final float reach, open;

        public Blade(float life, V3 o, V3 dir, V3 side, float reach, float open) {
            super(life);
            this.o = o;
            this.dir = dir;
            this.side = side;
            this.reach = reach;
            this.open = open;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt), a = (1f - t) * (1f - t * 0.3f);
            double r = 0.8 + reach * t;
            V3 n = dir.cross(side).norm();
            int seg = 26;
            V3 lp = null, li = null, lo = null;
            float la = 0;
            for (int i = 0; i <= seg; i++) {
                double u = i / (double) seg * 2 - 1, g = u * open;
                V3 d = dir.mul(Math.cos(g)).mad(side, Math.sin(g));
                V3 p = o.mad(d, r), in = o.mad(d, r - 0.55 - 0.05 * r), out = o.mad(d, r + 0.05);
                float e = a * (float) Math.pow(1 - Math.abs(u), 0.7);
                if (lp != null) {
                    c.lens(li, li, 0);
                    c.lens(in, in, 0);
                    c.lens(p, p.mad(n, 0.32), e);
                    c.lens(lp, lp.mad(n, 0.32), la);
                    c.glow(li, Palette.AIR, 0);
                    c.glow(in, Palette.AIR, 0);
                    c.glow(p, Palette.LIGHT, e * 0.75f);
                    c.glow(lp, Palette.LIGHT, la * 0.75f);
                    c.glow(lp, Palette.LIGHT, la * 0.75f);
                    c.glow(p, Palette.LIGHT, e * 0.75f);
                    c.glow(out, Palette.AIR, 0);
                    c.glow(lo, Palette.AIR, 0);
                }
                lp = p;
                li = in;
                lo = out;
                la = e;
            }
        }
    }

    /** Estaca de roca: sale de golpe, se queda y al final se desmorona. */
    public static final class Spike extends Fx {
        private final V3 base;
        private final float height, wide, turn, light;
        private final int material, stain;
        private final boolean hit;

        public Spike(float life, V3 base, float height, int material, float light, boolean hit, int stain, java.util.Random r) {
            super(life);
            this.base = base;
            this.height = height;
            this.material = material;
            this.light = light;
            this.hit = hit;
            this.stain = stain;
            this.wide = 0.30f + height * 0.07f;
            this.turn = r.nextFloat() * 6.28f;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float a = age + pt, up = Math.min(1f, a / 2.2f);
            up = up * (2f - up);
            // se pasa tantito y regresa, para que se sienta el golpe
            float k = a < 2.2f ? up : 1f + 0.05f * (float) Math.exp(-(a - 2.2f) * 0.5f) * (float) Math.cos((a - 2.2f) * 1.6f);
            float down = smooth((a - (life - 12f)) / 12f);
            double h = height * k * (1f - down);
            if (h > 0.02) c.spike(base.add(0, -0.05, 0), h, wide * (1 - 0.25 * down), turn, material, light, hit ? Math.min(1f, a / 14f) : 0f, stain);
        }
    }
}
