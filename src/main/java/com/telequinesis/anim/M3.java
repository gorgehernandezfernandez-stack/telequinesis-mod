package com.telequinesis.anim;

/**
 * Matriz de rotación 3x3 (vectores columna, guardada por filas).
 * Java puro: no depende de Minecraft, así las animaciones se pueden probar fuera del juego.
 */
public final class M3 {
    public static final float DEG = (float) (Math.PI / 180.0);

    public float a, b, c, d, e, f, g, h, i;

    public M3() {
        a = e = i = 1f;
    }

    public M3(float a, float b, float c, float d, float e, float f, float g, float h, float i) {
        this.a = a; this.b = b; this.c = c;
        this.d = d; this.e = e; this.f = f;
        this.g = g; this.h = h; this.i = i;
    }

    public static M3 rx(float r) {
        float s = sin(r), k = cos(r);
        return new M3(1, 0, 0, 0, k, -s, 0, s, k);
    }

    public static M3 ry(float r) {
        float s = sin(r), k = cos(r);
        return new M3(k, 0, s, 0, 1, 0, -s, 0, k);
    }

    public static M3 rz(float r) {
        float s = sin(r), k = cos(r);
        return new M3(k, -s, 0, s, k, 0, 0, 0, 1);
    }

    /** Mismo orden que usa ModelPart de Minecraft: Rz * Ry * Rx (radianes). */
    public static M3 euler(float x, float y, float z) {
        return rz(z).mul(ry(y)).mul(rx(x));
    }

    public M3 mul(M3 o) {
        return new M3(
                a * o.a + b * o.d + c * o.g, a * o.b + b * o.e + c * o.h, a * o.c + b * o.f + c * o.i,
                d * o.a + e * o.d + f * o.g, d * o.b + e * o.e + f * o.h, d * o.c + e * o.f + f * o.i,
                g * o.a + h * o.d + i * o.g, g * o.b + h * o.e + i * o.h, g * o.c + h * o.f + i * o.i);
    }

    public M3 transpose() {
        return new M3(a, d, g, b, e, h, c, f, i);
    }

    /** Mezcla dos rotaciones y vuelve a dejar la base ortonormal. */
    public static M3 blend(M3 p, M3 q, float w) {
        if (w <= 0.0001f) return p;
        if (w >= 0.9999f) return q;
        float v = 1f - w;
        float x0 = p.a * v + q.a * w, x1 = p.d * v + q.d * w, x2 = p.g * v + q.g * w;
        float y0 = p.b * v + q.b * w, y1 = p.e * v + q.e * w, y2 = p.h * v + q.h * w;
        float n = (float) Math.sqrt(x0 * x0 + x1 * x1 + x2 * x2);
        if (n < 1.0e-4f) return w < 0.5f ? p : q;
        x0 /= n; x1 /= n; x2 /= n;
        float t = x0 * y0 + x1 * y1 + x2 * y2;
        y0 -= x0 * t; y1 -= x1 * t; y2 -= x2 * t;
        n = (float) Math.sqrt(y0 * y0 + y1 * y1 + y2 * y2);
        if (n < 1.0e-4f) return w < 0.5f ? p : q;
        y0 /= n; y1 /= n; y2 /= n;
        float z0 = x1 * y2 - x2 * y1, z1 = x2 * y0 - x0 * y2, z2 = x0 * y1 - x1 * y0;
        return new M3(x0, y0, z0, x1, y1, z1, x2, y2, z2);
    }

    public float tx(float x, float y, float z) { return a * x + b * y + c * z; }
    public float ty(float x, float y, float z) { return d * x + e * y + f * z; }
    public float tz(float x, float y, float z) { return g * x + h * y + i * z; }

    /** Saca los ángulos (x, y, z) en radianes con el orden de Minecraft. */
    public void toEuler(float[] out) {
        float s = -g;
        s = s > 1f ? 1f : (s < -1f ? -1f : s);
        out[1] = (float) Math.asin(s);
        if (Math.abs(s) < 0.99995f) {
            out[0] = (float) Math.atan2(h, i);
            out[2] = (float) Math.atan2(d, a);
        } else {
            out[0] = (float) Math.atan2(-f, e);
            out[2] = 0f;
        }
    }

    /** Cuaternión (x, y, z, w) equivalente. */
    public float[] toQuat() {
        float tr = a + e + i;
        float x, y, z, w;
        if (tr > 0) {
            float s = (float) Math.sqrt(tr + 1.0) * 2f;
            w = 0.25f * s; x = (h - f) / s; y = (c - g) / s; z = (d - b) / s;
        } else if (a > e && a > i) {
            float s = (float) Math.sqrt(1.0 + a - e - i) * 2f;
            w = (h - f) / s; x = 0.25f * s; y = (b + d) / s; z = (c + g) / s;
        } else if (e > i) {
            float s = (float) Math.sqrt(1.0 + e - a - i) * 2f;
            w = (c - g) / s; x = (b + d) / s; y = 0.25f * s; z = (f + h) / s;
        } else {
            float s = (float) Math.sqrt(1.0 + i - a - e) * 2f;
            w = (d - b) / s; x = (c + g) / s; y = (f + h) / s; z = 0.25f * s;
        }
        return new float[]{x, y, z, w};
    }

    static float sin(float r) { return (float) Math.sin(r); }
    static float cos(float r) { return (float) Math.cos(r); }
}
