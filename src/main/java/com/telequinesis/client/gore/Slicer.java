package com.telequinesis.client.gore;

import java.util.ArrayList;
import java.util.List;

/** Corta el modelo con planos y tapa el corte con carne. */
final class Slicer {
    /** Renglones y columnas de textures/entity/carne.png. */
    private static final float COLS = 4f, ROWS = 16f;
    private static final float EPS = 1.0e-5f;

    private Slicer() {}

    /** Plano a·x + b·y + c·z = d. Cada lado se va a su lista. {@code row}: tipo de sangre; menor a 0 = sin tapa. */
    static void cut(List<Part> in, float a, float b, float c, float d, int row, List<Part> front, List<Part> back) {
        for (Part p : in) cut(p, a, b, c, d, row, front, back);
    }

    static void cut(Part p, float a, float b, float c, float d, int row, List<Part> front, List<Part> back) {
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (Poly q : p.faces) {
            for (int i = 0; i < q.v.length; i += 5) {
                float s = q.v[i] * a + q.v[i + 1] * b + q.v[i + 2] * c - d;
                lo = Math.min(lo, s);
                hi = Math.max(hi, s);
            }
        }
        if (lo >= -EPS) {
            front.add(p);
            return;
        }
        if (hi <= EPS) {
            back.add(p);
            return;
        }
        List<Poly> f = new ArrayList<>(), k = new ArrayList<>();
        List<float[]> rim = new ArrayList<>();
        for (Poly q : p.faces) split(q, a, b, c, d, f, k, rim);
        if (row >= 0 && !p.shell && !p.flat) {
            float[] cap = cap(rim, a, b, c, p.kind, row);
            if (cap != null) {
                f.add(new Poly(null, cap, -a, -b, -c, 0xFFFFFF));
                k.add(new Poly(null, cap, a, b, c, 0xFFFFFF));
            }
        }
        if (!f.isEmpty()) front.add(new Part(f, p));
        if (!k.isEmpty()) back.add(new Part(k, p));
    }

    private static void split(Poly q, float a, float b, float c, float d, List<Poly> front, List<Poly> back, List<float[]> rim) {
        int n = q.count();
        float[] f = new float[(n + 2) * 5], k = new float[(n + 2) * 5];
        int nf = 0, nk = 0;
        for (int i = 0; i < n; i++) {
            int u = i * 5, w = (i + 1) % n * 5;
            float s = q.v[u] * a + q.v[u + 1] * b + q.v[u + 2] * c - d;
            float t = q.v[w] * a + q.v[w + 1] * b + q.v[w + 2] * c - d;
            if (s >= -EPS && nf < n + 2) System.arraycopy(q.v, u, f, nf++ * 5, 5);
            if (s <= EPS && nk < n + 2) System.arraycopy(q.v, u, k, nk++ * 5, 5);
            if (Math.abs(s) <= EPS) rim.add(new float[]{q.v[u], q.v[u + 1], q.v[u + 2]});
            if (s > EPS && t < -EPS || s < -EPS && t > EPS) {
                float m = s / (s - t);
                float[] x = new float[5];
                for (int j = 0; j < 5; j++) x[j] = q.v[u + j] + (q.v[w + j] - q.v[u + j]) * m;
                if (nf < n + 2) System.arraycopy(x, 0, f, nf++ * 5, 5);
                if (nk < n + 2) System.arraycopy(x, 0, k, nk++ * 5, 5);
                rim.add(new float[]{x[0], x[1], x[2]});
            }
        }
        if (nf >= 3) front.add(q.with(java.util.Arrays.copyOf(f, nf * 5), q.nx, q.ny, q.nz, q.rgb));
        if (nk >= 3) back.add(q.with(java.util.Arrays.copyOf(k, nk * 5), q.nx, q.ny, q.nz, q.rgb));
    }

    /** La cara interior del corte: se ordenan los puntos del contorno alrededor de su centro. */
    private static float[] cap(List<float[]> rim, float a, float b, float c, int kind, int row) {
        List<float[]> p = new ArrayList<>();
        for (float[] r : rim) {
            boolean dup = false;
            for (float[] o : p) {
                float x = r[0] - o[0], y = r[1] - o[1], z = r[2] - o[2];
                if (x * x + y * y + z * z < 1.0e-7f) {
                    dup = true;
                    break;
                }
            }
            if (!dup) p.add(r);
        }
        if (p.size() < 3) return null;
        float mx = 0, my = 0, mz = 0;
        for (float[] r : p) {
            mx += r[0];
            my += r[1];
            mz += r[2];
        }
        int n = p.size();
        mx /= n;
        my /= n;
        mz /= n;
        // eje s: hacia el primer punto; t: perpendicular dentro del plano
        float[] s = {p.get(0)[0] - mx, p.get(0)[1] - my, p.get(0)[2] - mz};
        float l = (float) Math.sqrt(s[0] * s[0] + s[1] * s[1] + s[2] * s[2]);
        if (l < 1.0e-4f) return null;
        for (int i = 0; i < 3; i++) s[i] /= l;
        float[] t = {b * s[2] - c * s[1], c * s[0] - a * s[2], a * s[1] - b * s[0]};
        float ox = mx, oy = my, oz = mz;
        float[] s0 = s, t0 = t;
        p.sort((x, y) -> Double.compare(angle(x, ox, oy, oz, s0, t0), angle(y, ox, oy, oz, s0, t0)));
        // la textura se alinea con el lado más largo
        float best = -1;
        float[] e = s;
        for (int i = 0; i < n; i++) {
            float[] u = p.get(i), w = p.get((i + 1) % n);
            float x = w[0] - u[0], y = w[1] - u[1], z = w[2] - u[2], q = x * x + y * y + z * z;
            if (q > best) {
                best = q;
                float r = (float) Math.sqrt(q);
                e = new float[]{x / r, y / r, z / r};
            }
        }
        float[] g = {b * e[2] - c * e[1], c * e[0] - a * e[2], a * e[1] - b * e[0]};
        float s1 = Float.MAX_VALUE, s2 = -Float.MAX_VALUE, t1 = Float.MAX_VALUE, t2 = -Float.MAX_VALUE;
        for (float[] r : p) {
            float x = r[0] * e[0] + r[1] * e[1] + r[2] * e[2], y = r[0] * g[0] + r[1] * g[1] + r[2] * g[2];
            s1 = Math.min(s1, x);
            s2 = Math.max(s2, x);
            t1 = Math.min(t1, y);
            t2 = Math.max(t2, y);
        }
        if (s2 - s1 < 1.0e-3f || t2 - t1 < 1.0e-3f) return null;
        float[] out = new float[n * 5];
        for (int i = 0; i < n; i++) {
            float[] r = p.get(i);
            float x = (r[0] * e[0] + r[1] * e[1] + r[2] * e[2] - s1) / (s2 - s1), y = (r[0] * g[0] + r[1] * g[1] + r[2] * g[2] - t1) / (t2 - t1);
            out[i * 5] = r[0];
            out[i * 5 + 1] = r[1];
            out[i * 5 + 2] = r[2];
            out[i * 5 + 3] = (kind + 0.01f + x * 0.98f) / COLS;
            out[i * 5 + 4] = (row + 0.01f + y * 0.98f) / ROWS;
        }
        return out;
    }

    private static double angle(float[] r, float mx, float my, float mz, float[] s, float[] t) {
        float x = r[0] - mx, y = r[1] - my, z = r[2] - mz;
        return Math.atan2(x * t[0] + y * t[1] + z * t[2], x * s[0] + y * s[1] + z * s[2]);
    }

    /** Bloque de carne orientado: {@code (dx, dz)} es hacia dónde mira; {@code deep} es su grosor en esa dirección. */
    static Part plate(float x, float y, float z, float dx, float dz, float wide, float tall, float deep, int col, int row, int tint) {
        Part p = cube(0, 0, 0, wide, tall, deep, col, row);
        return Deform.move(p, v -> {
            float a = v[0], b = v[2];
            v[0] = x + a * dz + b * dx;
            v[1] += y;
            v[2] = z - a * dx + b * dz;
        }, tint);
    }

    /** Un cubito de pura carne (corazón, vísceras). */
    static Part cube(float x, float y, float z, float hx, float hy, float hz, int col, int row) {
        List<Poly> f = new ArrayList<>(6);
        float[][] n = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (float[] d : n) {
            float[] s = d[0] != 0 ? new float[]{0, 0, 1} : new float[]{1, 0, 0};
            float[] t = {d[1] * s[2] - d[2] * s[1], d[2] * s[0] - d[0] * s[2], d[0] * s[1] - d[1] * s[0]};
            float[] v = new float[20];
            for (int k = 0; k < 4; k++) {
                float a = k == 0 || k == 3 ? -1 : 1, b = k < 2 ? -1 : 1;
                v[k * 5] = x + (d[0] + s[0] * a + t[0] * b) * hx;
                v[k * 5 + 1] = y + (d[1] + s[1] * a + t[1] * b) * hy;
                v[k * 5 + 2] = z + (d[2] + s[2] * a + t[2] * b) * hz;
                v[k * 5 + 3] = (col + (a < 0 ? 0.02f : 0.98f)) / COLS;
                v[k * 5 + 4] = (row + (b < 0 ? 0.02f : 0.98f)) / ROWS;
            }
            f.add(new Poly(null, v, d[0], d[1], d[2], 0xFFFFFF));
        }
        return new Part(f);
    }
}
