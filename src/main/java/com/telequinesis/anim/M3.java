package com.telequinesis.anim;

/** Matematica minima: vectores double[3] y matrices 3x3 guardadas por columnas. */
public final class M3 {
    private M3() {}
    public static final double[][] ID = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
    public static final double[] DOWN = {0, -1, 0};

    public static double[] v(double x, double y, double z) { return new double[]{x, y, z}; }
    public static double[] add(double[] a, double[] b) { return v(a[0] + b[0], a[1] + b[1], a[2] + b[2]); }
    public static double[] sub(double[] a, double[] b) { return v(a[0] - b[0], a[1] - b[1], a[2] - b[2]); }
    public static double[] mul(double[] a, double s) { return v(a[0] * s, a[1] * s, a[2] * s); }
    public static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    public static double[] cross(double[] a, double[] b) {
        return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }
    public static double len(double[] a) { return Math.sqrt(dot(a, a)); }
    public static double[] norm(double[] a) { double l = len(a); return l < 1e-9 ? v(0, 0, 0) : mul(a, 1 / l); }
    public static double mix(double a, double b, double t) { return a + (b - a) * t; }
    public static double[] mix(double[] a, double[] b, double t) { return v(mix(a[0], b[0], t), mix(a[1], b[1], t), mix(a[2], b[2], t)); }
    public static double clamp(double x) { return x < 0 ? 0 : Math.min(x, 1); }
    public static double smooth(double a, double b, double x) { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x); }

    public static double[] apply(double[][] m, double[] p) { return add(add(mul(m[0], p[0]), mul(m[1], p[1])), mul(m[2], p[2])); }
    public static double[][] times(double[][] a, double[][] b) { return new double[][]{apply(a, b[0]), apply(a, b[1]), apply(a, b[2])}; }
    public static double[][] axis(double[] k0, double a) {
        double[] k = norm(k0);
        double c = Math.cos(a), s = Math.sin(a);
        double[][] r = new double[3][];
        for (int i = 0; i < 3; i++) r[i] = add(add(mul(ID[i], c), mul(cross(k, ID[i]), s)), mul(k, dot(k, ID[i]) * (1 - c)));
        return r;
    }
    public static double[][] rx(double a) { return axis(ID[0], a); }
    public static double[][] ry(double a) { return axis(ID[1], a); }
    public static double[][] rz(double a) { return axis(ID[2], a); }
    /** Rotacion mas corta que lleva a hasta b (ambos unitarios). */
    public static double[][] arc(double[] a, double[] b) {
        double[] c = cross(a, b);
        double d = Math.max(-1, Math.min(1, dot(a, b)));
        if (len(c) < 1e-5) return d > 0 ? ID : rx(Math.PI);
        return axis(c, Math.acos(d));
    }
}
