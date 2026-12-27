package com.telequinesis.fx;

/** Efectos continuos: se dibujan cada cuadro a partir del estado actual, sin guardar partículas. */
public final class Live {
    private Live() {}

    private static double n(double t, double seed) {
        return Math.sin(t + seed * 12.99) * 0.5 + Math.sin(t * 2.3 + seed * 78.2) * 0.3 + Math.sin(t * 4.7 + seed * 37.7) * 0.2;
    }

    // ------------------------------------------------------------------ mano y agarre

    /** Energía alrededor de la mano. */
    public static void hand(FxCanvas c, V3 h, Palette pal, float power, float size) {
        if (power <= 0.01f) return;
        float t = c.time;
        float pulse = 0.85f + 0.15f * (float) Math.sin(t * 0.35);
        c.billboard(FxCanvas.GLOW, h, 0.42 * size * pulse, 0, pal.main, 0.50f * power);
        c.billboard(FxCanvas.HOT, h, 0.26 * size, t * 0.05, pal.core, 0.75f * power);
        for (int k = 0; k < 3; k++) {
            double a = t * (0.21 + k * 0.05) + k * 2.1, b = t * 0.13 + k;
            V3 d = new V3(Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b));
            c.billboard(FxCanvas.HOT, h.mad(d, 0.17 * size), 0.055 * size, 0, k == 1 ? pal.alt : pal.core, 0.9f * power);
        }
        double r = n(t * 0.9, 3);
        if (r > 0.05) c.billboard(FxCanvas.BOLT, h, 0.24 * size, Math.floor(t / 2) * 1.7, pal.alt, (float) Math.min(0.85, r * 2) * power);
    }

    /**
     * Lazo de energía entre la mano y lo que se sostiene: hebras trenzadas con pulsos que viajan.
     *
     * @param aim dirección de la palma
     */
    public static void tether(FxCanvas c, V3 hand, V3 aim, V3 target, Palette pal, float power, float strain, float crush) {
        if (power <= 0.01f) return;
        double dist = hand.dist(target);
        if (dist < 0.05) return;
        float t = c.time;
        V3 ctrl = hand.mad(aim.norm(), dist * 0.55);
        V3 axis = target.sub(hand).norm();
        V3 s = axis.side(), u = axis.cross(s);
        int m = 26;
        V3[] base = new V3[m];
        for (int i = 0; i < m; i++) {
            double q = i / (m - 1.0);
            base[i] = hand.mul((1 - q) * (1 - q)).add(ctrl.mul(2 * q * (1 - q))).add(target.mul(q * q));
        }
        V3[] p = new V3[m];
        float[] w = new float[m], a = new float[m];
        int strands = 5;
        for (int k = 0; k < strands; k++) {
            double ph = k * Math.PI * 2 / strands;
            double amp = (0.07 + 0.022 * dist) * (k == 0 ? 0.25 : 1) * (1 + strain * 0.5);
            for (int i = 0; i < m; i++) {
                double q = i / (m - 1.0), env = Math.pow(Math.sin(Math.PI * Math.min(1, q * 0.93 + 0.035)), 0.75);
                double tw = q * 7.5 - t * 0.24 + ph;
                double jit = (0.35 + strain) * n(q * 19 - t * 0.9, k + 1) * 0.55;
                p[i] = base[i].mad(s, (Math.cos(tw) + jit) * amp * env).mad(u, (Math.sin(tw) + n(q * 17 + t * 0.8, k + 9) * 0.5) * amp * env);
                float flow = 0.55f + 0.45f * (float) Math.sin(q * 22 - t * 0.95 + ph * 2);
                w[i] = (k == 0 ? 0.20f : 0.085f) * (0.8f + 0.4f * flow) * (1f + crush * 0.5f);
                a[i] = power * (k == 0 ? 0.55f : 0.80f) * (0.45f + 0.55f * flow) * (float) Math.min(1, q * 9 + 0.25);
            }
            c.ribbon(p, w, a, m, pal.main, k == 0 ? pal.alt : Palette.mix(pal.alt, pal.core, 0.6f));
        }
        // halo ancho
        for (int i = 0; i < m; i++) {
            double q = i / (m - 1.0);
            w[i] = (float) (0.34 + 0.30 * q);
            a[i] = 0.16f * power;
        }
        c.ribbon(base, w, a, m, pal.main, pal.main);
        // pulsos
        for (int k = 0; k < 3; k++) {
            double q = (t * 0.035 + k / 3.0) % 1.0;
            int i = Math.min(m - 2, (int) (q * (m - 1)));
            V3 o = base[i].lerp(base[i + 1], q * (m - 1) - i), d = base[i + 1].sub(base[i]).norm();
            float fade = (float) Math.sin(Math.PI * q);
            c.flat(FxCanvas.RING_THIN, o, d, 0.10 + 0.30 * q, 0, pal.core, 0.65f * power * fade);
            c.billboard(FxCanvas.GLOW, o, 0.20, 0, pal.alt, 0.35f * power * fade);
        }
    }

    /** Capullo de energía alrededor de lo que se sostiene. */
    public static void cocoon(FxCanvas c, V3 o, double rx, double ry, Palette pal, float power, float crush) {
        if (power <= 0.01f) return;
        float t = c.time;
        double sq = 1 - 0.22 * crush + 0.03 * Math.sin(t * 2.6) * crush;
        double ax = rx * sq, ay = ry * sq;
        c.sphere(o, ax * 1.05, ay * 1.05, 26, 16, pal.main, (nn, f) -> {
            float band = 0.55f + 0.45f * (float) Math.sin(nn.y * 11 - t * 0.33 + Math.sin(Math.atan2(nn.z, nn.x) * 3 + t * 0.07) * 1.6);
            return power * (0.02f + 0.42f * (float) Math.pow(1 - f, 2.6) * band) * (1f + crush * 0.5f);
        });
        int m = 30;
        V3[] p = new V3[m];
        float[] w = new float[m], a = new float[m];
        for (int k = 0; k < 3; k++) {
            double tilt = 0.45 + k * 0.72, spin = t * (0.10 + 0.045 * k + 0.12 * crush) * ((k & 1) == 0 ? 1 : -1);
            V3 axis = new V3(Math.sin(tilt) * Math.cos(t * 0.021 + k * 2.1), Math.cos(tilt), Math.sin(tilt) * Math.sin(t * 0.021 + k * 2.1));
            V3 s = axis.side(), u = axis.cross(s);
            for (int i = 0; i < m; i++) {
                double q = i / (m - 1.0), ang = spin * 2 - q * 3.9;
                V3 d = s.mul(Math.cos(ang)).mad(u, Math.sin(ang));
                p[i] = new V3(o.x + d.x * ax * 1.12, o.y + d.y * ay * 1.12, o.z + d.z * ax * 1.12);
                w[i] = 0.10f * (float) (1 - q * 0.8);
                a[i] = power * 0.95f * (float) ((1 - q) * (1 - q));
            }
            c.ribbon(p, w, a, m, k == 1 ? pal.alt : pal.main, pal.core);
            c.billboard(FxCanvas.HOT, p[0], 0.11, 0, pal.core, 0.8f * power);
        }
        c.billboard(FxCanvas.GLOW, o, Math.max(ax, ay) * 1.7, 0, pal.main, 0.13f * power);
        if (crush > 0.02f) {
            // anillos que se cierran
            for (int k = 0; k < 3; k++) {
                float q = (t * 0.075f + k / 3f) % 1f;
                double rr = ax * (1.9 - 0.95 * q);
                c.ring(o.add(0, (k - 1) * ay * 0.5, 0), V3.UP, rr, 0.10, 0.05, 40, pal.main, pal.core, crush * power * 0.8f * (float) Math.sin(Math.PI * q));
            }
        }
    }

    // ------------------------------------------------------------------ vuelo

    /** Chorro de propulsión. */
    public static void jet(FxCanvas c, V3 o, V3 dir, float len, float width, Palette pal, float power, float seed) {
        if (power <= 0.01f || len <= 0.01f) return;
        float t = c.time;
        V3 d = dir.norm(), s = d.side(), u = d.cross(s);
        int m = 10;
        V3[] p = new V3[m];
        float[] w = new float[m], a = new float[m];
        double flick = 1 + 0.16 * n(t * 1.7, seed);
        for (int i = 0; i < m; i++) {
            double q = i / (m - 1.0);
            p[i] = o.mad(d, len * q * flick).mad(s, n(q * 6 - t * 1.4, seed) * 0.05 * q * len).mad(u, n(q * 6 - t * 1.3, seed + 4) * 0.05 * q * len);
            w[i] = (float) (width * (0.55 + 1.1 * Math.sin(Math.PI * Math.min(1, q * 1.5 + 0.12))) * (1 - q * 0.75));
            a[i] = power * (float) Math.pow(1 - q, 1.4) * 0.85f;
        }
        c.ribbon(p, w, a, m, pal.main, pal.alt);
        for (int i = 0; i < m; i++) {
            w[i] *= 0.38f;
            a[i] = Math.min(1f, a[i] * 1.25f) * (1f - i / (float) m * 0.5f);
        }
        c.ribbon(p, w, a, m, pal.alt, pal.core);
        // rombos de choque, como en un motor real
        for (int k = 1; k <= 3; k++) {
            double q = k * 0.19;
            c.stretched(FxCanvas.HOT, o.mad(d, len * q), d, width * 0.62, width * 0.40, pal.core, power * 0.55f * (1f - k * 0.22f));
        }
        c.billboard(FxCanvas.GLOW, o, width * 1.9, 0, pal.main, 0.40f * power);
        c.billboard(FxCanvas.HOT, o, width * 1.1, 0, pal.core, 0.85f * power);
    }

    /** Cono de vapor y aire comprimido a máxima velocidad. */
    public static void machCone(FxCanvas c, V3 tip, V3 dir, Palette pal, float power) {
        if (power <= 0.01f) return;
        float t = c.time;
        V3 d = dir.norm(), s = d.side(), u = d.cross(s);
        int seg = 30, rows = 6;
        V3[][] g = new V3[rows + 1][seg + 1];
        float[][] al = new float[rows + 1][seg + 1];
        for (int j = 0; j <= rows; j++) {
            double q = j / (double) rows, r = 0.10 + 0.92 * Math.pow(q, 0.72), back = 2.5 * q;
            for (int i = 0; i <= seg; i++) {
                double a = i * Math.PI * 2 / seg;
                V3 e = s.mul(Math.cos(a)).mad(u, Math.sin(a));
                V3 p = tip.mad(d, -back).mad(e, r);
                g[j][i] = p;
                double face = Math.abs(e.mad(d, 0.4).norm().dot(c.cam.sub(p).norm()));
                double streak = 0.55 + 0.45 * Math.sin(a * 9 + Math.sin(a * 4) * 2 + q * 3 - t * 0.9);
                al[j][i] = (float) (power * 0.34 * Math.pow(1 - face, 1.5) * streak * Math.sin(Math.PI * Math.min(1, q * 0.9 + 0.1)));
            }
        }
        for (int j = 0; j < rows; j++) {
            int c0 = Palette.mix(pal.core, pal.main, j / (float) rows), c1 = Palette.mix(pal.core, pal.main, (j + 1f) / rows);
            for (int i = 0; i < seg; i++) {
                c.glow(g[j][i], c0, al[j][i]);
                c.glow(g[j][i + 1], c0, al[j][i + 1]);
                c.glow(g[j + 1][i + 1], c1, al[j + 1][i + 1]);
                c.glow(g[j + 1][i], c1, al[j + 1][i]);
            }
        }
        c.flat(FxCanvas.SHOCK, tip.mad(d, -0.15), d, 0.42 + 0.03 * Math.sin(t * 1.9), t * 0.2, pal.core, 0.5f * power);
    }

    // ------------------------------------------------------------------ aura

    /** Jirones de energía que suben alrededor del cuerpo. */
    public static void aura(FxCanvas c, V3 feet, double height, Palette pal, float power, float seed) {
        if (power <= 0.01f) return;
        float t = c.time;
        for (int k = 0; k < 7; k++) {
            double life = (t * 0.021 * (1 + 0.23 * (k % 3)) + k * 0.371 + seed) % 1.0;
            double a = k * 2.399 + seed * 5 + t * 0.017 + Math.floor(t * 0.021 * (1 + 0.23 * (k % 3)) + k * 0.371 + seed) * 1.7;
            double r = 0.50 - 0.14 * life;
            V3 p = feet.add(Math.cos(a) * r, 0.25 + height * life, Math.sin(a) * r);
            float al = (float) (Math.sin(Math.PI * life) * 0.34) * power;
            c.stretched(FxCanvas.WISP, p, new V3(Math.cos(a + 1.6) * 0.12, -1, Math.sin(a + 1.6) * 0.12), 0.42, 0.15, (k & 1) == 0 ? pal.main : pal.alt, al);
        }
        c.flat(FxCanvas.GLOW, feet.add(0, 0.04, 0), V3.UP, 0.95, 0, pal.main, 0.26f * power);
    }

    /** Brillo en los ojos. */
    public static void eye(FxCanvas c, V3 p, V3 look, Palette pal, float power) {
        V3 toCam = c.cam.sub(p).norm();
        float f = (float) Math.max(0, toCam.dot(look));
        if (f <= 0.02f || power <= 0.01f) return;
        float pulse = 0.85f + 0.15f * (float) Math.sin(c.time * 0.21);
        c.billboard(FxCanvas.GLOW, p, 0.115 * pulse, 0, pal.main, 0.75f * f * power);
        c.billboard(FxCanvas.HOT, p, 0.060, 0, pal.core, 0.95f * f * power);
        c.stretched(FxCanvas.STREAK, p, c.right, 0.17 * pulse, 0.03, pal.alt, 0.55f * f * power);
    }

    // ------------------------------------------------------------------ gravedad cero

    /** Zona de gravedad cero: sello giratorio, borde de luz y bandas que suben. */
    public static void zone(FxCanvas c, V3 o, double r, Palette pal, float open, float seed) {
        if (open <= 0.01f) return;
        float t = c.time;
        double rr = r * (0.25 + 0.75 * open);
        c.flat(FxCanvas.SIGIL, o.add(0, 0.05, 0), V3.UP, rr, t * 0.006, pal.main, 0.60f * open);
        c.flat(FxCanvas.SIGIL, o.add(0, 0.07, 0), V3.UP, rr * 0.45, -t * 0.013, pal.alt, 0.55f * open);
        c.flat(FxCanvas.GLOW, o.add(0, 0.03, 0), V3.UP, rr * 1.15, 0, pal.main, 0.20f * open);
        int seg = 64;
        for (int band = 0; band < 4; band++) {
            double q = (t * 0.0085 + band / 4.0) % 1.0;
            c.ring(o.add(0, 0.1 + q * 5.2, 0), V3.UP, rr * (1 - 0.05 * q), 0.55, 0.05, seg, pal.main, pal.alt, 0.34f * open * (float) (Math.sin(Math.PI * q)));
        }
        V3 pb = null, pt = null;
        float pa = 0;
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2 / seg;
            V3 b = o.add(Math.cos(a) * rr, 0.05, Math.sin(a) * rr);
            double h = 1.5 + 1.0 * n(a * 3 + t * 0.05, seed) + 0.6 * Math.sin(a * 11 + t * 0.09);
            V3 u = b.add(0, Math.max(0.3, h), 0);
            float al = 0.34f * open * (0.7f + 0.3f * (float) Math.sin(a * 24 + t * 0.12));
            if (pb != null) {
                c.glow(pb, pal.alt, pa);
                c.glow(b, pal.alt, al);
                c.glow(u, pal.main, 0);
                c.glow(pt, pal.main, 0);
            }
            pb = b;
            pt = u;
            pa = al;
        }
        for (int k = 0; k < 16; k++) {
            double q = (t * 0.0075 * (1 + (k % 5) * 0.12) + k * 0.618) % 1.0;
            double a = k * 2.399 + seed, rad = rr * Math.sqrt((k * 0.377) % 1.0) * 0.92;
            V3 p = o.add(Math.cos(a) * rad, 0.2 + q * 5.0, Math.sin(a) * rad);
            c.stretched(FxCanvas.STREAK, p, V3.UP, 0.34, 0.035, pal.core, 0.75f * open * (float) Math.sin(Math.PI * q));
        }
    }

    // ------------------------------------------------------------------ singularidad

    /**
     * Agujero negro: disco negro que tapa la luz, anillo de fotones, disco de acreción con brillo
     * Doppler, la imagen curvada del disco por detrás y materia cayendo en espiral.
     */
    public static void blackHole(FxCanvas c, V3 o, double r, Palette pal, float power, float seed) {
        if (power <= 0.01f || r <= 0.01) return;
        float t = c.time;
        V3 view = c.cam.sub(o).norm();
        V3 s = view.side(), u = s.cross(view).norm();
        s = u.cross(view).norm();
        int seg = 48;

        c.billboard(FxCanvas.GLOW, o, r * 7.5, 0, pal.main, 0.30f * power);

        // sombra: oscurece lo de alrededor antes del borde
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            V3 d0 = s.mul(Math.cos(a0)).mad(u, Math.sin(a0)), d1 = s.mul(Math.cos(a1)).mad(u, Math.sin(a1));
            V3 p0 = o.mad(d0, r * 0.98), p1 = o.mad(d1, r * 0.98), q0 = o.mad(d0, r * 2.3), q1 = o.mad(d1, r * 2.3);
            c.solid(p0, 0x020006, 0.85f * power);
            c.solid(p1, 0x020006, 0.85f * power);
            c.solid(q1, 0x020006, 0f);
            c.solid(q0, 0x020006, 0f);
        }
        // horizonte: esfera negra opaca
        int rows = 12, cols = 24;
        for (int j = 0; j < rows; j++) {
            double b0 = Math.PI * j / rows - Math.PI / 2, b1 = Math.PI * (j + 1) / rows - Math.PI / 2;
            for (int i = 0; i < cols; i++) {
                double a0 = Math.PI * 2 * i / cols, a1 = Math.PI * 2 * (i + 1) / cols;
                core(c, o, r, a0, b0);
                core(c, o, r, a1, b0);
                core(c, o, r, a1, b1);
                core(c, o, r, a0, b1);
            }
        }

        V3 axis = new V3(0.30 * Math.cos(t * 0.011 + seed), 1, 0.30 * Math.sin(t * 0.011 + seed)).norm();
        disk(c, o, axis, r, view, pal, power, t);

        // imagen curvada: la luz del disco de atrás rodea al agujero
        V3 upv = axis.sub(view.mul(axis.dot(view))).norm(), sd = upv.cross(view).norm();
        halo(c, o, sd, upv, r * 1.02, r * 1.62, pal, power * 0.95f, t);
        // anillo de fotones
        photon(c, o, sd, upv, r * 1.035, r * 0.055, pal, power, t);

        // materia que cae
        int m = 7;
        V3[] p = new V3[m];
        float[] w = new float[m], a = new float[m];
        for (int k = 0; k < 26; k++) {
            double sp = 0.012 + 0.006 * ((k * 0.618) % 1), life = (t * sp + k * 0.618) % 1.0;
            V3 ax = axis.rot(axis.side(), 0.22 * Math.sin(k * 1.7)).norm();
            V3 e = ax.side(), f = ax.cross(e);
            for (int i = 0; i < m; i++) {
                double q = Math.max(0, life - i * 0.016);
                double rad = r * (1.15 + 6.2 * Math.pow(1 - q, 1.35)), ang = k * 2.399 + 9.5 * Math.pow(q, 2.1) + q * 3;
                p[i] = o.mad(e, Math.cos(ang) * rad).mad(f, Math.sin(ang) * rad);
                w[i] = (float) (r * 0.075 * (1 - i / (double) m));
                a[i] = power * 0.9f * (float) (Math.min(1, life * 5) * (1 - i / (double) m));
            }
            c.ribbon(p, w, a, m, (k & 1) == 0 ? pal.main : pal.alt, pal.core);
        }
    }

    private static void core(FxCanvas c, V3 o, double r, double a, double b) {
        c.core(o.x + Math.cos(a) * Math.cos(b) * r, o.y + Math.sin(b) * r, o.z + Math.sin(a) * Math.cos(b) * r, 0x000000);
    }

    private static void disk(FxCanvas c, V3 o, V3 axis, double r, V3 view, Palette pal, float power, float t) {
        V3 e = axis.side(), f = axis.cross(e);
        double r0 = r * 1.22, r1 = r * 3.9;
        int bands = 4, seg = 64, sub = 3;
        for (int b = 0; b < bands; b++) {
            double b0 = b / (double) bands, b1 = Math.min(1, (b + 1.7) / bands);
            double mid = (b0 + b1) / 2, om = 0.23 * Math.pow(1 + 2.2 * mid, -1.5), rot = -t * om;
            for (int j = 0; j < sub; j++) {
                double q0 = b0 + (b1 - b0) * j / sub, q1 = b0 + (b1 - b0) * (j + 1) / sub;
                float e0 = env(q0, b0, b1, b == 0, b == bands - 1), e1 = env(q1, b0, b1, b == 0, b == bands - 1);
                double ra = r0 + (r1 - r0) * q0, rb = r0 + (r1 - r0) * q1;
                int ca = tone(pal, q0), cb = tone(pal, q1);
                for (int i = 0; i < seg; i++) {
                    double u0 = i / (double) seg, u1 = (i + 1) / (double) seg;
                    double a0 = u0 * Math.PI * 2 + rot, a1 = u1 * Math.PI * 2 + rot;
                    V3 d0 = e.mul(Math.cos(a0)).mad(f, Math.sin(a0)), d1 = e.mul(Math.cos(a1)).mad(f, Math.sin(a1));
                    float g0 = doppler(axis, d0, view), g1 = doppler(axis, d1, view);
                    c.sprite(FxCanvas.DISK, o.mad(d0, ra), (float) u0, (float) q0, ca, clamp(power * e0 * g0));
                    c.sprite(FxCanvas.DISK, o.mad(d1, ra), (float) u1, (float) q0, ca, clamp(power * e0 * g1));
                    c.sprite(FxCanvas.DISK, o.mad(d1, rb), (float) u1, (float) q1, cb, clamp(power * e1 * g1));
                    c.sprite(FxCanvas.DISK, o.mad(d0, rb), (float) u0, (float) q1, cb, clamp(power * e1 * g0));
                }
            }
        }
    }

    private static int tone(Palette pal, double q) {
        return q < 0.28 ? Palette.mix(0xFFFFFF, pal.core, (float) (q / 0.28)) : (q < 0.6 ? Palette.mix(pal.core, pal.main, (float) ((q - 0.28) / 0.32)) : Palette.mix(pal.main, pal.alt, (float) ((q - 0.6) / 0.4)));
    }

    private static float env(double q, double b0, double b1, boolean first, boolean last) {
        double k = (q - b0) / (b1 - b0);
        double in = first ? 1 : Math.min(1, k / 0.42), out = last ? 1 : Math.min(1, (1 - k) / 0.42);
        return (float) (in * out);
    }

    /** El lado que gira hacia la cámara brilla más. */
    private static float doppler(V3 axis, V3 d, V3 view) {
        double k = d.cross(axis).dot(view);
        return (float) (0.42 + 0.58 * Math.pow(0.5 + 0.5 * k, 1.4) * 1.75);
    }

    private static void halo(FxCanvas c, V3 o, V3 s, V3 u, double r0, double r1, Palette pal, float power, float t) {
        int seg = 60;
        for (int i = 0; i < seg; i++) {
            double q0 = i / (double) seg, q1 = (i + 1) / (double) seg;
            double a0 = q0 * Math.PI * 2 - t * 0.10, a1 = q1 * Math.PI * 2 - t * 0.10;
            V3 d0 = s.mul(Math.cos(a0)).mad(u, Math.sin(a0)), d1 = s.mul(Math.cos(a1)).mad(u, Math.sin(a1));
            float k0 = power * arc(Math.sin(a0), Math.cos(a0)), k1 = power * arc(Math.sin(a1), Math.cos(a1));
            c.sprite(FxCanvas.DISK, o.mad(d0, r0), (float) q0, 0.10f, 0xFFFFFF, clamp(k0));
            c.sprite(FxCanvas.DISK, o.mad(d1, r0), (float) q1, 0.10f, 0xFFFFFF, clamp(k1));
            c.sprite(FxCanvas.DISK, o.mad(d1, r1), (float) q1, 0.98f, pal.main, clamp(k1));
            c.sprite(FxCanvas.DISK, o.mad(d0, r1), (float) q0, 0.98f, pal.main, clamp(k0));
        }
    }

    private static float arc(double up, double side) {
        return (float) ((0.35 + 0.65 * Math.abs(up)) * (0.75 + 0.45 * side));
    }

    private static void photon(FxCanvas c, V3 o, V3 s, V3 u, double r, double w, Palette pal, float power, float t) {
        int seg = 60;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            V3 d0 = s.mul(Math.cos(a0)).mad(u, Math.sin(a0)), d1 = s.mul(Math.cos(a1)).mad(u, Math.sin(a1));
            float k0 = clamp(power * (0.75f + 0.35f * (float) Math.cos(a0))), k1 = clamp(power * (0.75f + 0.35f * (float) Math.cos(a1)));
            c.glow(o.mad(d0, r - w), pal.core, 0);
            c.glow(o.mad(d0, r), 0xFFFFFF, k0);
            c.glow(o.mad(d1, r), 0xFFFFFF, k1);
            c.glow(o.mad(d1, r - w), pal.core, 0);
            c.glow(o.mad(d0, r), 0xFFFFFF, k0);
            c.glow(o.mad(d0, r + w * 2.4), pal.main, 0);
            c.glow(o.mad(d1, r + w * 2.4), pal.main, 0);
            c.glow(o.mad(d1, r), 0xFFFFFF, k1);
        }
    }

    private static float clamp(float a) {
        return a < 0f ? 0f : (a > 1f ? 1f : a);
    }
}
