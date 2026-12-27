package com.telequinesis.fx;

/**
 * Lienzo donde se dibujan los efectos. Dentro del juego lo implementa el render de Minecraft;
 * fuera del juego, un render de prueba. Cada cuatro vértices forman un cuadrilátero.
 */
public abstract class FxCanvas {
    // celdas del atlas textures/fx/atlas.png
    /** Pirámide de roca que sale del suelo. {@code top}: altura visible; {@code wet}: 0..1 qué tan manchada. */
    public abstract void spike(V3 base, double top, double wide, double turn, int material, float light, float wet, int stain);

    public static final int GLOW = 0, HOT = 1, FLARE = 2, RING_SOFT = 3, RING_THIN = 4, SMOKE = 5, STREAK = 6, SHOCK = 7,
            CRACKS = 8, SIGIL = 9, DUST = 10, SWIRL = 11, WISP = 12, BOLT = 13, DISK = 14, WHITE = 15;

    public V3 cam = V3.ZERO;
    public V3 right = new V3(1, 0, 0);
    public V3 up = V3.UP;
    public V3 fwd = new V3(0, 0, 1);
    /** Tiempo en ticks con fracción. */
    public float time;

    /** Opaco y tapa lo que hay detrás. */
    public abstract void core(double x, double y, double z, int rgb);
    /** Mezcla normal. */
    public abstract void solid(double x, double y, double z, int rgb, float a);
    /** Mezcla normal con textura del atlas (humo, polvo). */
    public abstract void smoke(double x, double y, double z, float u, float v, int rgb, float a);
    /** Luz: se suma a lo que hay detrás. */
    public abstract void glow(double x, double y, double z, int rgb, float a);
    /** Luz con textura del atlas. */
    public abstract void sprite(double x, double y, double z, float u, float v, int rgb, float a);
    /** El aire se deforma: donde está {@code p} se ve lo que hay en {@code q}. De cuatro en cuatro vértices. */
    public abstract void lens(V3 p, V3 q, float a);
    /** Cubo con la textura de un bloque real. {@code half}: media arista. */
    public abstract void cube(V3 p, float half, float ax, float ay, float az, int material, float light);
    /** Esquina de una pieza de metal; {@code sheet}: cuál textura de {@link Metal}. */
    public abstract void metal(double x, double y, double z, float u, float v, int sheet, int rgb, float a);

    // ------------------------------------------------------------------ metal

    private static final double SX = -0.446, SY = 0.793, SZ = 0.347;

    /** Pieza del mismo tamaño en los tres ejes, apuntando hacia {@code z} y con lo de arriba hacia {@code y}. */
    public void mesh(Mesh m, V3 o, V3 x, V3 y, V3 z, double size, int tint, float light) {
        mesh(m, o, x.mul(size), y.mul(size), z.mul(size), tint, light, 1f);
    }

    /**
     * Dibuja una pieza de metal. {@code x y z}: hacia dónde queda cada uno de sus ejes, ya con su tamaño.
     * Cada cara brilla según lo que reflejaría: cielo claro, suelo oscuro y el destello del sol.
     */
    public void mesh(Mesh m, V3 o, V3 x, V3 y, V3 z, int tint, float light, float alpha) {
        double kx = 1 / Math.max(1e-9, x.dot(x)), ky = 1 / Math.max(1e-9, y.dot(y)), kz = 1 / Math.max(1e-9, z.dot(z));
        int tr = tint >> 16 & 255, tg = tint >> 8 & 255, tb = tint & 255;
        for (int f = 0; f < m.faces; f++) {
            int i = f * 6;
            double a = m.n[i] * kx, b = m.n[i + 1] * ky, c = m.n[i + 2] * kz;
            double nx = a * x.x + b * y.x + c * z.x, ny = a * x.y + b * y.y + c * z.y, nz = a * x.z + b * y.z + c * z.z;
            a = m.n[i + 3];
            b = m.n[i + 4];
            c = m.n[i + 5];
            double ex = cam.x - (o.x + a * x.x + b * y.x + c * z.x), ey = cam.y - (o.y + a * x.y + b * y.y + c * z.y), ez = cam.z - (o.z + a * x.z + b * y.z + c * z.z);
            double d = (nx * ex + ny * ey + nz * ez) / Math.sqrt((nx * nx + ny * ny + nz * nz) * (ex * ex + ey * ey + ez * ez) + 1e-18);
            if (d <= 0 && m.closed) continue;
            double nl = (d < 0 ? -1 : 1) / Math.sqrt(nx * nx + ny * ny + nz * nz + 1e-18), el = 1 / Math.sqrt(ex * ex + ey * ey + ez * ez + 1e-18);
            d = Math.abs(d);
            nx *= nl;
            ny *= nl;
            nz *= nl;
            double rx = 2 * d * nx - ex * el, ry = 2 * d * ny - ey * el, rz = 2 * d * nz - ez * el;
            double sky = (ry + 0.32) / 0.80;
            sky = sky < 0 ? 0 : sky > 1 ? 1 : sky * sky * (3 - 2 * sky);
            double hit = rx * SX + ry * SY + rz * SZ, day = nx * SX + ny * SY + nz * SZ;
            float shade = light * (float) (0.38 + 0.56 * sky + 0.18 * Math.max(0, day));
            float spark = hit <= 0.6 ? 0f : light * 190f * (float) Math.pow(hit, 20);
            int rgb = tone(tr * shade + spark) << 16 | tone(tg * shade + spark) << 8 | tone(tb * shade + spark);
            for (int k = f * 20, e = k + 20; k < e; k += 5) {
                double px = m.v[k], py = m.v[k + 1], pz = m.v[k + 2];
                metal(o.x + px * x.x + py * y.x + pz * z.x, o.y + px * x.y + py * y.y + pz * z.y, o.z + px * x.z + py * y.z + pz * z.z, m.v[k + 3], m.v[k + 4], m.sheet[f], rgb, alpha);
            }
        }
    }

    private static int tone(float v) {
        return v <= 0 ? 0 : v >= 255 ? 255 : (int) v;
    }

    // ------------------------------------------------------------------ ayudas

    private static final float EPS = 0.75f / 1024f;

    public static float u(int cell, float t) {
        float a = (cell & 3) * 0.25f + EPS;
        return a + (0.25f - 2 * EPS) * t;
    }

    public static float v(int cell, float t) {
        float a = (cell >> 2) * 0.25f + EPS;
        return a + (0.25f - 2 * EPS) * t;
    }

    public void sprite(int cell, V3 p, float su, float sv, int rgb, float a) {
        sprite(p.x, p.y, p.z, u(cell, su), v(cell, sv), rgb, a);
    }

    public void smoke(int cell, V3 p, float su, float sv, int rgb, float a) {
        smoke(p.x, p.y, p.z, u(cell, su), v(cell, sv), rgb, a);
    }

    public void glow(V3 p, int rgb, float a) { glow(p.x, p.y, p.z, rgb, a); }
    public void solid(V3 p, int rgb, float a) { solid(p.x, p.y, p.z, rgb, a); }

    /** Imagen que siempre mira a la cámara; {@code half}: medio lado. */
    public void billboard(int cell, V3 p, double half, double rot, int rgb, float a) {
        if (a <= 0.003f) return;
        double c = Math.cos(rot) * half, s = Math.sin(rot) * half;
        V3 r = right.mul(c).mad(up, s), q = up.mul(c).mad(right, -s);
        quadSprite(cell, p.sub(r).add(q), p.add(r).add(q), p.add(r).sub(q), p.sub(r).sub(q), rgb, a);
    }

    public void puff(int cell, V3 p, double half, double rot, int rgb, float a) {
        if (a <= 0.003f) return;
        double c = Math.cos(rot) * half, s = Math.sin(rot) * half;
        V3 r = right.mul(c).mad(up, s), q = up.mul(c).mad(right, -s);
        smoke(cell, p.sub(r).add(q), 0, 0, rgb, a);
        smoke(cell, p.add(r).add(q), 1, 0, rgb, a);
        smoke(cell, p.add(r).sub(q), 1, 1, rgb, a);
        smoke(cell, p.sub(r).sub(q), 0, 1, rgb, a);
    }

    /** Imagen alargada a lo largo de {@code dir}, girada para dar la cara a la cámara. */
    public void stretched(int cell, V3 p, V3 dir, double halfLen, double halfWide, int rgb, float a) {
        if (a <= 0.003f) return;
        V3 d = dir.norm();
        V3 s = d.cross(cam.sub(p)).norm().mul(halfWide);
        V3 l = d.mul(halfLen);
        quadSprite(cell, p.sub(l).add(s), p.add(l).add(s), p.add(l).sub(s), p.sub(l).sub(s), rgb, a);
    }

    /** Imagen acostada sobre un plano. */
    public void flat(int cell, V3 p, V3 normal, double half, double rot, int rgb, float a) {
        if (a <= 0.003f) return;
        V3 s = normal.side().rot(normal, rot).mul(half);
        V3 t = normal.cross(s);
        quadSprite(cell, p.sub(s).add(t), p.add(s).add(t), p.add(s).sub(t), p.sub(s).sub(t), rgb, a);
    }

    private void quadSprite(int cell, V3 a, V3 b, V3 c, V3 d, int rgb, float al) {
        sprite(cell, a, 0, 0, rgb, al);
        sprite(cell, b, 1, 0, rgb, al);
        sprite(cell, c, 1, 1, rgb, al);
        sprite(cell, d, 0, 1, rgb, al);
    }

    /** Listón de luz que mira a la cámara, brillante al centro y transparente en las orillas. */
    public void ribbon(V3[] p, float[] width, float[] alpha, int n, int edge, int mid) {
        V3 pl = null, pr = null, pc = null;
        float pa = 0;
        for (int i = 0; i < n; i++) {
            V3 t = p[Math.min(n - 1, i + 1)].sub(p[Math.max(0, i - 1)]);
            V3 s = t.cross(cam.sub(p[i])).norm().mul(width[i] * 0.5);
            V3 l = p[i].add(s), r = p[i].sub(s);
            float a = alpha[i];
            if (i > 0 && (a > 0.003f || pa > 0.003f)) {
                glow(pl, edge, 0);
                glow(pc, mid, pa);
                glow(p[i], mid, a);
                glow(l, edge, 0);
                glow(pc, mid, pa);
                glow(pr, edge, 0);
                glow(r, edge, 0);
                glow(p[i], mid, a);
            }
            pl = l;
            pr = r;
            pc = p[i];
            pa = a;
        }
    }

    /** Anillo plano con degradado: transparente adentro y afuera, brillante en {@code r}. */
    public void ring(V3 o, V3 normal, double r, double inner, double outer, int seg, int rgbIn, int rgb, float a) {
        if (a <= 0.003f || r <= 0) return;
        V3 s = normal.side();
        V3 t = normal.cross(s);
        V3 pd = null;
        for (int i = 0; i <= seg; i++) {
            double k = i * Math.PI * 2 / seg;
            V3 d = s.mul(Math.cos(k)).mad(t, Math.sin(k));
            if (pd != null) {
                double ri = Math.max(0, r - inner);
                glow(o.mad(pd, ri), rgbIn, 0);
                glow(o.mad(pd, r), rgb, a);
                glow(o.mad(d, r), rgb, a);
                glow(o.mad(d, ri), rgbIn, 0);
                glow(o.mad(pd, r), rgb, a);
                glow(o.mad(pd, r + outer), rgb, 0);
                glow(o.mad(d, r + outer), rgb, 0);
                glow(o.mad(d, r), rgb, a);
            }
            pd = d;
        }
    }

    public interface Shade {
        /** @param facing 1 = la superficie mira de frente a la cámara, 0 = de canto. */
        float alpha(V3 n, double facing);
    }

    /** Esfera de luz; el sombreado decide la transparencia en cada punto. */
    public void sphere(V3 o, double rx, double ry, int seg, int rows, int rgb, Shade shade) {
        V3[] prev = new V3[seg + 1];
        float[] pa = new float[seg + 1];
        for (int j = 0; j <= rows; j++) {
            double b = Math.PI * j / rows - Math.PI / 2, cb = Math.cos(b), sb = Math.sin(b);
            V3 lastP = null;
            float lastA = 0;
            V3 lastPrev = null;
            float lastPrevA = 0;
            for (int i = 0; i <= seg; i++) {
                double a = Math.PI * 2 * i / seg;
                V3 n = new V3(Math.cos(a) * cb, sb, Math.sin(a) * cb);
                V3 p = new V3(o.x + n.x * rx, o.y + n.y * ry, o.z + n.z * rx);
                float al = shade.alpha(n, Math.abs(n.dot(cam.sub(p).norm())));
                if (j > 0 && i > 0 && (al > 0.003f || lastA > 0.003f || pa[i] > 0.003f || lastPrevA > 0.003f)) {
                    glow(lastPrev, rgb, lastPrevA);
                    glow(prev[i], rgb, pa[i]);
                    glow(p, rgb, al);
                    glow(lastP, rgb, lastA);
                }
                lastPrev = prev[i];
                lastPrevA = pa[i];
                prev[i] = p;
                pa[i] = al;
                lastP = p;
                lastA = al;
            }
        }
    }
}
