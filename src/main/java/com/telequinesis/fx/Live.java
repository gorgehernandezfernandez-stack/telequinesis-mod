package com.telequinesis.fx;

/** Efectos que se redibujan completos en cada cuadro mientras algo está pasando. */
public final class Live {
    private Live() {}

    private static double noise(double t, double s) {
        return Math.sin(t + s * 12.99) * 0.5 + Math.sin(t * 2.17 + s * 78.2) * 0.3 + Math.sin(t * 4.31 + s * 37.7) * 0.2;
    }

    /** El aire se arruga alrededor de la mano. */
    public static void hand(FxCanvas c, V3 h, float power, float size) {
        if (power <= 0.02f) return;
        double b = 1 + 0.10 * Math.sin(c.time * 0.31);
        Air.bubble(c, h, 0.20 * size * b, 0.20 * size * b, 14, 9, 0.07 * power, 0.9f * power, 0.16f * power);
    }

    /** Fuerza que va de la mano al objetivo: un tubo de aire que tiembla y se tensa con el peso. */
    public static void tether(FxCanvas c, V3 hand, V3 aim, V3 target, float power, float strain) {
        int n = 18;
        double len = hand.dist(target);
        V3 m1 = hand.mad(aim, len * 0.40), m2 = target.lerp(hand, 0.30);
        V3[] p = new V3[n];
        float[] w = new float[n], a = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), u = 1 - t;
            V3 q = hand.mul(u * u * u).mad(m1, 3 * u * u * t).mad(m2, 3 * u * t * t).mad(target, t * t * t);
            double k = Math.sin(Math.PI * t) * (0.03 + 0.05 * strain);
            p[i] = q.add(noise(c.time * 0.5 + t * 9, 1) * k, noise(c.time * 0.5 + t * 9, 2) * k, noise(c.time * 0.5 + t * 9, 3) * k);
            w[i] = (float) (0.16 + 0.34 * t);
            a[i] = power * (float) Math.min(1, Math.min(t * 7, (1 - t) * 5));
        }
        Air.haze(c, p, w, a, n, 0.09 + 0.05 * strain);
        // unos cuantos hilos casi transparentes que corren hacia el objetivo
        for (int k = 0; k < 3; k++) {
            float[] g = new float[n], v = new float[n];
            V3[] q = new V3[n];
            for (int i = 0; i < n; i++) {
                double t = i / (n - 1.0), ang = k * 2.09 + t * 7 - c.time * 0.22, r = Math.sin(Math.PI * t) * (0.05 + 0.05 * strain) + 0.02;
                V3 dir = target.sub(hand).norm(), s = dir.side(), u = dir.cross(s);
                q[i] = p[i].mad(s, Math.cos(ang) * r).mad(u, Math.sin(ang) * r);
                double run = (t * 2.2 - c.time * 0.055 + k * 0.33) % 1;
                if (run < 0) run += 1;
                g[i] = power * a[i] * (0.05f + 0.22f * (float) Math.pow(run, 4));
                v[i] = 0.035f;
            }
            c.ribbon(q, v, g, n, Palette.AIR, Palette.LIGHT);
        }
    }

    /** Lo agarrado va dentro de una burbuja de aire apretado que late. */
    public static void cocoon(FxCanvas c, V3 o, double rx, double ry, float power, float strain) {
        if (power <= 0.02f) return;
        double b = 1 + (0.03 + 0.05 * strain) * Math.sin(c.time * (0.25 + strain * 0.9));
        Air.bubble(c, o, rx * b, ry * b, 24, 16, (0.13 + 0.12 * strain) * Math.min(1.4, ry), 0.95f * power, (0.17f + 0.10f * strain) * power);
    }

    /** Remolino que muele todo: polvo del suelo que se va poniendo rojo. */
    public static void tornado(FxCanvas c, V3 o, double radius, float power, float red, int dust, int blood) {
        if (power <= 0.02f) return;
        double t = c.time;
        double top = 7.5 * power;
        for (int i = 0; i < 150; i++) {
            double h = (i * 0.618034 + t * 0.010 * (1 + i % 3 * 0.35)) % 1.0;
            double r = 0.62 + 2.7 * h * h + 0.22 * noise(t * 0.12, i), a = i * 2.399 + t * (0.62 - 0.30 * h);
            V3 p = o.add(Math.cos(a) * r, 0.1 + h * top, Math.sin(a) * r);
            float al = power * 0.46f * (float) Math.min(1, Math.min(h * 9, (1 - h) * 3.2));
            // más rojo mientras más cerca del centro
            float k = Math.min(1f, red * (1.25f - (float) h * 0.6f));
            c.puff((i & 1) == 0 ? FxCanvas.SMOKE : FxCanvas.DUST, p, 0.38 + 0.75 * h, a * 1.3, Palette.mix(dust, blood, k), al * (0.75f + 0.5f * k));
        }
        // anillo de polvo que corre por el piso
        for (int i = 0; i < 34; i++) {
            double a = i * Math.PI * 2 / 34 + t * 0.28, q = (i * 0.37 + t * 0.016) % 1.0, r = radius * (1 - q * 0.8);
            c.puff(FxCanvas.DUST, o.add(Math.cos(a) * r, 0.22 + 0.2 * (1 - q), Math.sin(a) * r), 0.35 + 0.35 * q, a, Palette.mix(dust, blood, red * (float) q), power * 0.26f * (float) Math.sin(Math.PI * q));
        }
        // el aire también gira
        for (int k = 0; k < 4; k++) {
            int n = 26;
            V3[] p = new V3[n];
            float[] w = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                double h = i / (n - 1.0), r = 0.7 + 2.3 * h * h, g = k * 1.571 + h * 7.5 - t * 0.55;
                p[i] = o.add(Math.cos(g) * r, 0.1 + h * top, Math.sin(g) * r);
                w[i] = 0.55f + 0.5f * (float) h;
                a[i] = power * (float) Math.sin(Math.PI * h);
            }
            Air.haze(c, p, w, a, n, 0.20);
            for (int i = 0; i < n; i++) {
                w[i] = 0.10f + 0.16f * i / n;
                a[i] *= 0.30f;
            }
            c.ribbon(p, w, a, n, Palette.VAPOR, Palette.LIGHT);
        }
    }
}
