package com.telequinesis.fx;

/** Vector inmutable propio, para que los efectos no dependan de clases de Minecraft. */
public final class V3 {
    public static final V3 ZERO = new V3(0, 0, 0);
    public static final V3 UP = new V3(0, 1, 0);

    public final double x, y, z;

    public V3(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 add(double a, double b, double c) { return new V3(x + a, y + b, z + c); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(double k) { return new V3(x * k, y * k, z * k); }
    public V3 mad(V3 d, double k) { return new V3(x + d.x * k, y + d.y * k, z + d.z * k); }
    public double dot(V3 o) { return x * o.x + y * o.y + z * o.z; }
    public double len() { return Math.sqrt(x * x + y * y + z * z); }
    public double dist(V3 o) { return sub(o).len(); }

    public V3 cross(V3 o) {
        return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public V3 norm() {
        double n = len();
        return n < 1.0e-9 ? UP : new V3(x / n, y / n, z / n);
    }

    public V3 lerp(V3 o, double t) {
        return new V3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t);
    }

    /** Un vector cualquiera perpendicular a este (ya normalizado). */
    public V3 side() {
        V3 s = Math.abs(y) < 0.95 ? cross(UP) : cross(new V3(1, 0, 0));
        return s.norm();
    }

    /** Gira este vector alrededor de un eje unitario. */
    public V3 rot(V3 axis, double ang) {
        double c = Math.cos(ang), s = Math.sin(ang);
        return mul(c).add(axis.cross(this).mul(s)).add(axis.mul(axis.dot(this) * (1 - c)));
    }
}
