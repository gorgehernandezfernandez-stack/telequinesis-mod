package com.telequinesis.fx;

import java.util.Random;

/** Las piezas de metal que salen en los poderes magnéticos. Todas apuntan hacia +Z o crecen hacia +Y. */
public final class Metal {
    /** Texturas: acero forjado, filo pulido, placa gruesa con remaches y hierro fundido. */
    public static final int ACERO = 0, FILO = 1, PLACA = 2, ESCORIA = 3, SHEETS = 4;
    private static final double[] O = {0, 0, 0};

    /** Largo 1, con la punta en z = 0.5. */
    public static final Mesh[] BLADE = new Mesh[5], SPIKE = new Mesh[3];
    public static final Mesh LANCE = lance();
    /** Lámina curva que cubre un tercio de vuelta; el origen es la bisagra, en el suelo, y el centro queda en z = -1. */
    public static final Mesh PLATE = plate();
    /** Barrotes de radio 1, de y = -1 a y = 1; y el aro que gira alrededor. */
    public static final Mesh BARS = bars(), RING = ring(20, 0.045, 0.085);
    /** Bola arrugada de radio 1, y la del meteoro con más detalle. */
    public static final Mesh BALL = ball(11, 7, 0.16, 5, ACERO), METEOR = ball(18, 12, 0.13, 9, ESCORIA);
    /** Pedazo de lámina que flota debajo de los pies. */
    public static final Mesh[] SLAB = new Mesh[3];
    /** Limadura. */
    public static final Mesh CHIP = chip();

    static {
        for (int i = 0; i < BLADE.length; i++) BLADE[i] = blade(i);
        for (int i = 0; i < SPIKE.length; i++) SPIKE[i] = spike(i);
        for (int i = 0; i < SLAB.length; i++) SLAB[i] = slab(i);
    }

    private Metal() {}

    private static double[] p(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    /** Cuchilla de un solo filo: lomo casi recto de un lado y, del otro, el bisel ancho y brillante que se curva hacia la punta. */
    private static Mesh blade(int seed) {
        Random r = new Random(31 + seed * 7L);
        double wide = 0.120 + r.nextDouble() * 0.045, bend = (r.nextDouble() - 0.5) * 0.12, back = 0.030 + r.nextDouble() * 0.012;
        double[] z = {-0.50, -0.42, -0.24, 0.02, 0.28, 0.50}, w = {0.10, 0.42, 1.0, 0.86, 0.66, 0}, t = {0.5, 1, 1, 0.9, 0.7, 0};
        Mesh.Maker m = new Mesh.Maker();
        double[][] last = null;
        for (int i = 0; i < z.length; i++) {
            boolean tip = i == z.length - 1;
            double a = tip ? 0 : wide * w[i] * (1 + (r.nextDouble() - 0.5) * 0.30), h = 0.024 * t[i], c = bend * (z[i] * z[i] * 4 - 0.4), k = tip ? 0 : back;
            double[][] now = {p(c + a, 0, z[i]), p(c + a * 0.16, h, z[i]), p(c - k, 0, z[i]), p(c + a * 0.16, -h, z[i])};
            if (last != null) {
                double u0 = z[i - 1] + 0.5, u1 = z[i] + 0.5;
                double[] in = p(c + a * 0.2, 0, (z[i] + z[i - 1]) / 2);
                // v: 0 en el lomo, 1 en el filo
                m.quad(last[1], now[1], now[0], last[0], in, FILO, u0, 0.02, u1, 0.98);
                m.quad(last[3], now[3], now[0], last[0], in, FILO, u0, 0.02, u1, 0.98);
                m.quad(last[1], now[1], now[2], last[2], in, ACERO, u0, 0.1, u1, 0.3);
                m.quad(last[3], now[3], now[2], last[2], in, ACERO, u0, 0.5, u1, 0.7);
            }
            last = now;
        }
        return m.done(true);
    }

    /** Pico de cuatro caras, como clavo de fierro viejo. */
    private static Mesh spike(int seed) {
        Random r = new Random(5 + seed * 11L);
        double turn = r.nextDouble() * 0.6, bend = 0.05 * (r.nextDouble() - 0.5);
        double[] z = {-0.50, -0.42, 0.02, 0.50}, w = {0.062, 0.078, 0.050, 0};
        Mesh.Maker m = new Mesh.Maker();
        double[][] last = null;
        for (int i = 0; i < z.length; i++) {
            double[][] now = new double[4][];
            for (int k = 0; k < 4; k++) {
                double a = turn + z[i] * 0.5 + k * Math.PI / 2, q = w[i] * (0.86 + 0.28 * r.nextDouble());
                now[k] = p(Math.cos(a) * q + bend * z[i] * z[i] * 4, Math.sin(a) * q, z[i]);
            }
            if (last == null) m.quad(now[0], now[1], now[2], now[3], p(0, 0, 0), ACERO, 0.3, 0.3, 0.6, 0.6);
            else for (int k = 0; k < 4; k++) m.quad(last[k], now[k], now[k + 1 & 3], last[k + 1 & 3], p(0, 0, (z[i] + z[i - 1]) / 2), ACERO, z[i - 1] + 0.5, k * 0.25, z[i] + 0.5, k * 0.25 + 0.25);
            last = now;
        }
        return m.done(true);
    }

    /** El pico gigante: decenas de hojas retorcidas alrededor de una sola punta. */
    private static Mesh lance() {
        Random r = new Random(77);
        double[] z = {-0.50, -0.40, -0.18, 0.06, 0.28, 0.50}, w = {0.022, 0.062, 0.072, 0.056, 0.032, 0};
        int n = 8;
        Mesh.Maker m = new Mesh.Maker();
        double[][] last = null;
        for (int i = 0; i < z.length; i++) {
            double[][] now = new double[n][];
            for (int k = 0; k < n; k++) {
                double a = k * Math.PI * 2 / n + z[i] * 2.6, q = w[i] * ((k & 1) == 0 ? 1 : 0.55);
                now[k] = p(Math.cos(a) * q, Math.sin(a) * q, z[i]);
            }
            if (last != null) for (int k = 0; k < n; k++) {
                int j = (k + 1) % n;
                boolean edge = (k & 1) == 0;
                m.quad(last[edge ? j : k], now[edge ? j : k], now[edge ? k : j], last[edge ? k : j], p(0, 0, (z[i] + z[i - 1]) / 2), FILO, z[i - 1] + 0.5, 0.05, z[i] + 0.5, 0.95);
            }
            last = now;
        }
        // las hojas van encimadas como escamas, con la punta hacia adelante
        for (int k = 0; k < 11; k++) {
            double u = k / 10.0, a = k * 2.4 + 0.3, at = -0.36 + 0.56 * u, q = 0.050 * (1 - 0.62 * u), c = Math.cos(a), s = Math.sin(a), len = 0.34 - 0.13 * u;
            double tilt = -0.13 + 0.06 * r.nextDouble();
            double[] fwd = p(c * tilt * len, s * tilt * len, len), side = p(c * len * 1.05, s * len * 1.05, -tilt * len * 1.05), up = p(-s * len * 1.3, c * len * 1.3, 0);
            m.add(blade(k % 5), p(c * q, s * q, at), side, up, fwd);
        }
        return m.done(true);
    }

    /** Lámina gruesa que sube derecha y se cierra arriba como pétalo. */
    private static Mesh plate() {
        int rows = 6, cols = 6;
        double half = Math.toRadians(59.2), thick = 0.115;
        double[][][] out = new double[rows + 1][cols + 1][], in = new double[rows + 1][cols + 1][];
        double[][] axis = new double[rows + 1][];
        for (int j = 0; j <= rows; j++) {
            double h = j / (double) rows, close = Math.max(0, (h - 0.42) / 0.58), r = 1 - 0.90 * close * close, y = h * (1 - 0.06 * close * close);
            axis[j] = p(0, y, -1);
            for (int i = 0; i <= cols; i++) {
                double f = (i / (double) cols * 2 - 1) * half * (1 - 0.02 * h), s = Math.sin(f), c = Math.cos(f), ri = Math.max(0.02, r - thick * (1 - 0.35 * close));
                out[j][i] = p(r * s, y + 0.02 * close, r * c - 1);
                in[j][i] = p(ri * s, y - 0.05 * close, ri * c - 1);
            }
        }
        Mesh.Maker m = new Mesh.Maker();
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) {
            double u0 = i / (double) cols, u1 = (i + 1) / (double) cols, v0 = 1 - j / (double) rows, v1 = 1 - (j + 1) / (double) rows;
            double[] mid = p((axis[j][0] + axis[j + 1][0]) / 2, (axis[j][1] + axis[j + 1][1]) / 2, -1);
            m.quad(out[j][i], out[j][i + 1], out[j + 1][i + 1], out[j + 1][i], mid, PLACA, u0, v0, u1, v1);
            // por dentro la cara mira al centro
            double[] far = p(in[j][i][0] * 3, in[j][i][1], (in[j][i][2] + 1) * 3 - 1);
            m.quad(in[j][i], in[j][i + 1], in[j + 1][i + 1], in[j + 1][i], far, PLACA, u0, v0, u1, v1);
        }
        for (int j = 0; j < rows; j++) for (int e = 0; e < 2; e++) {
            int i = e * cols;
            m.quad(out[j][i], in[j][i], in[j + 1][i], out[j + 1][i], p(0, out[j][i][1], out[j][i][2]), ACERO, 0.1, j / 6.0, 0.35, (j + 1) / 6.0);
        }
        for (int i = 0; i < cols; i++) m.quad(out[rows][i], out[rows][i + 1], in[rows][i + 1], in[rows][i], p(0, 0, -1), ACERO, i / 6.0, 0.1, (i + 1) / 6.0, 0.35);
        return m.done(true);
    }

    /** Ocho barrotes curvos con forma de huevo. */
    private static Mesh bars() {
        Mesh.Maker m = new Mesh.Maker();
        int n = 8, seg = 6;
        double t = 0.05;
        for (int k = 0; k < n; k++) {
            double a = k * Math.PI * 2 / n, c = Math.cos(a), s = Math.sin(a);
            double[][] last = null;
            double[] mid = null;
            for (int i = 0; i <= seg; i++) {
                double b = (i / (double) seg - 0.5) * Math.PI * 0.94, r = Math.pow(Math.cos(b), 0.62), y = Math.sin(b) / Math.sin(Math.PI * 0.47);
                double[] o = p(c * r, y, s * r);
                double nx = c * Math.cos(b), ny = Math.sin(b), nz = s * Math.cos(b);
                double[][] now = {p(o[0] + nx * t - s * t, o[1] + ny * t, o[2] + nz * t + c * t), p(o[0] + nx * t + s * t, o[1] + ny * t, o[2] + nz * t - c * t),
                        p(o[0] - nx * t + s * t, o[1] - ny * t, o[2] - nz * t - c * t), p(o[0] - nx * t - s * t, o[1] - ny * t, o[2] - nz * t + c * t)};
                if (last != null) for (int q = 0; q < 4; q++)
                    m.quad(last[q], now[q], now[q + 1 & 3], last[q + 1 & 3], p((o[0] + mid[0]) / 2, (o[1] + mid[1]) / 2, (o[2] + mid[2]) / 2), ACERO, i / 7.0, q * 0.22, (i + 1) / 7.0, q * 0.22 + 0.2);
                last = now;
                mid = o;
            }
        }
        return m.done(true);
    }

    /** Aro plano de radio 1, acostado. */
    private static Mesh ring(int seg, double t, double h) {
        Mesh.Maker m = new Mesh.Maker();
        double[][] last = null;
        double[] mid = null;
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2 / seg, c = Math.cos(a), s = Math.sin(a);
            double[] o = p(c, 0, s);
            double[][] now = {p(c * (1 + t), h, s * (1 + t)), p(c * (1 - t), h, s * (1 - t)), p(c * (1 - t), -h, s * (1 - t)), p(c * (1 + t), -h, s * (1 + t))};
            if (last != null) for (int q = 0; q < 4; q++)
                m.quad(last[q], now[q], now[q + 1 & 3], last[q + 1 & 3], p((o[0] + mid[0]) / 2, 0, (o[2] + mid[2]) / 2), ACERO, (i - 1) % 5 / 5.0, q * 0.25, (i - 1) % 5 / 5.0 + 0.2, q * 0.25 + 0.2);
            last = now;
            mid = o;
        }
        return m.done(true);
    }

    /** Bola de metal aplastado: nada redonda, llena de dobleces. */
    private static Mesh ball(int seg, int rows, double rough, int seed, int tex) {
        Mesh.Maker m = new Mesh.Maker();
        Random r = new Random(seed);
        double[][][] g = new double[rows + 1][seg + 1][];
        for (int j = 0; j <= rows; j++) {
            double b = Math.PI * j / rows - Math.PI / 2;
            for (int i = 0; i <= seg; i++) {
                double q = 1 - rough * 0.5 + rough * (r.nextDouble() - 0.35);
                if (j == 0 || j == rows) q = 1 - rough * 0.4;
                double a = i * Math.PI * 2 / seg + (j & 1) * 0.12;
                g[j][i] = i == seg ? g[j][0] : p(Math.cos(a) * Math.cos(b) * q, Math.sin(b) * q, Math.sin(a) * Math.cos(b) * q);
            }
        }
        for (int j = 0; j < rows; j++) for (int i = 0; i < seg; i++) {
            double u = (i * 3 % seg) / (double) seg, v = (j * 2 % rows) / (double) rows;
            m.quad(g[j][i], g[j][i + 1], g[j + 1][i + 1], g[j + 1][i], O, tex, u * 0.7, v * 0.7, u * 0.7 + 0.3, v * 0.7 + 0.3);
        }
        return m.done(true);
    }

    /** Lámina arrancada, dispareja. Radio 1 más o menos, acostada. */
    private static Mesh slab(int seed) {
        Random r = new Random(3 + seed * 17L);
        int n = 6;
        double t = 0.10;
        double[][] a = new double[n][], b = new double[n][];
        for (int k = 0; k < n; k++) {
            double f = k * Math.PI * 2 / n + (r.nextDouble() - 0.5) * 0.5, q = 0.72 + 0.38 * r.nextDouble(), y = (r.nextDouble() - 0.5) * 0.10;
            a[k] = p(Math.cos(f) * q, y + t, Math.sin(f) * q);
            b[k] = p(Math.cos(f) * q * 0.94, y - t, Math.sin(f) * q * 0.94);
        }
        Mesh.Maker m = new Mesh.Maker();
        for (double[][] f : new double[][][]{a, b}) {
            m.quad(f[0], f[1], f[2], f[3], O, PLACA, 0.05, 0.05, 0.95, 0.5);
            m.quad(f[0], f[3], f[4], f[5], O, PLACA, 0.05, 0.5, 0.95, 0.95);
        }
        for (int k = 0; k < n; k++) m.quad(a[k], a[(k + 1) % n], b[(k + 1) % n], b[k], O, ACERO, k / 6.0, 0.1, (k + 1) / 6.0, 0.3);
        return m.done(true);
    }

    private static Mesh chip() {
        double[] a = p(0, 0, 0.5), b = p(0.13, 0, 0), c = p(0, 0.06, -0.05), d = p(-0.11, 0, 0.04), e = p(0, 0, -0.45);
        return new Mesh.Maker().quad(a, b, e, c, p(0, -1, 0), FILO, 0, 0, 1, 1).quad(a, d, e, c, p(0, -1, 0), FILO, 0, 0, 1, 1).quad(a, b, e, d, p(0, 1, 0), ACERO, 0, 0, 1, 1).done(true);
    }
}
