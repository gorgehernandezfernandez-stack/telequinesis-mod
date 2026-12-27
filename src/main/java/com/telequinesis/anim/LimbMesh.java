package com.telequinesis.anim;

/**
 * Dibuja un brazo o una pierna que SÍ se dobla en el codo / la rodilla.
 * El modelo normal de Minecraft usa cajas rígidas; aquí la caja se parte en anillos y la zona
 * de la articulación se curva como un arco, conservando el mapeo de la skin del jugador.
 * Unidades: píxeles del modelo (y hacia abajo, el frente es -z).
 */
public final class LimbMesh {
    private LimbMesh() {}

    public interface Sink {
        void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz);
    }

    private static final int SEG = 7;

    /** Mitad del largo de la zona que se curva: poco doblez = articulación marcada, mucho = más suave. */
    static float radius(float bend) {
        return Ease.clamp(Math.abs(bend) * 1.02f, 0.8f, 2.6f);
    }

    /** Centro (y, z) del eje de la extremidad a la altura py, después de doblar. */
    public static void centerAt(float py, float bendY, float bend, float[] out) {
        if (Math.abs(bend) < 1.0e-3f) {
            out[0] = py;
            out[1] = 0f;
            out[2] = 0f;
            return;
        }
        float r = radius(bend);
        float y0 = bendY - r;
        if (py <= y0) {
            out[0] = py;
            out[1] = 0f;
            out[2] = 0f;
            return;
        }
        float rho = 2f * r / bend;
        float s = Math.min((py - y0) / (2f * r), 1f);
        float phi = bend * s;
        float cy = y0 + rho * M3.sin(phi);
        float cz = rho * (1f - M3.cos(phi));
        if (py > bendY + r) {
            float rest = py - (bendY + r);
            cy += rest * M3.cos(bend);
            cz += rest * M3.sin(bend);
        }
        out[0] = cy;
        out[1] = cz;
        out[2] = phi;
    }

    /**
     * Transformación rígida del extremo (antebrazo, pantorrilla) para colocar lo que lleva en la mano.
     * out = {altura donde termina la curva, y del eje ahí, z del eje ahí}
     */
    public static void tip(float bendY, float bend, float[] out) {
        float y = bendY + radius(bend);
        float[] c = new float[3];
        centerAt(y, bendY, bend, c);
        out[0] = y;
        out[1] = c[0];
        out[2] = c[1];
    }

    public static void emit(Sink s, float x0, float y0, float z0, float w, float h, float d, float grow,
                            int tu, int tv, float texW, float texH, boolean mirror,
                            float bendY, float bend) {
        float ax = x0 - grow, bx = x0 + w + grow;
        float az = z0 - grow, bz = z0 + d + grow;
        float top = y0 - grow, bottom = y0 + h + grow;

        float r = radius(bend);
        int rings = Math.abs(bend) < 1.0e-3f ? 2 : SEG + 3;
        float[] py = new float[rings];
        float[] cy = new float[rings];
        float[] cz = new float[rings];
        float[] sn = new float[rings];
        float[] cs = new float[rings];
        py[0] = top;
        py[rings - 1] = bottom;
        if (rings > 2) {
            for (int k = 0; k <= SEG; k++) {
                py[k + 1] = Ease.clamp(bendY - r + 2f * r * k / SEG, top + 0.001f, bottom - 0.001f);
            }
        }
        float[] tmp = new float[3];
        for (int k = 0; k < rings; k++) {
            centerAt(py[k], bendY, bend, tmp);
            cy[k] = tmp[0];
            cz[k] = tmp[1];
            sn[k] = M3.sin(tmp[2]);
            cs[k] = M3.cos(tmp[2]);
        }

        // Mapeo de una caja de skin: u crece W -> N -> E -> S
        float uW0 = tu, uN0 = tu + d, uE0 = tu + d + w, uS0 = tu + d + w + d, uEnd = tu + d + w + d + w;
        float v0 = tv + d, vh = h;
        float lx = mirror ? bx : ax;   // lado que recibe la cara "oeste" de la textura
        float rxx = mirror ? ax : bx;
        float nW = mirror ? 1f : -1f;

        for (int k = 0; k + 1 < rings; k++) {
            float va = (v0 + vh * Ease.clamp01((py[k] - top) / (bottom - top))) / texH;
            float vb = (v0 + vh * Ease.clamp01((py[k + 1] - top) / (bottom - top))) / texH;
            // frente (norte, -z)
            quad(s, lx, az, rxx, az, k, k + 1, cy, cz, sn, cs, uN0 / texW, uE0 / texW, va, vb, 0f, -1f);
            // atrás (sur, +z)
            quad(s, rxx, bz, lx, bz, k, k + 1, cy, cz, sn, cs, uS0 / texW, uEnd / texW, va, vb, 0f, 1f);
            // oeste
            quad(s, lx, bz, lx, az, k, k + 1, cy, cz, sn, cs, uW0 / texW, uN0 / texW, va, vb, nW, 0f);
            // este
            quad(s, rxx, az, rxx, bz, k, k + 1, cy, cz, sn, cs, uE0 / texW, uS0 / texW, va, vb, -nW, 0f);
        }

        // tapa de arriba (hombro / cadera)
        float vt0 = tv / texH, vt1 = (tv + d) / texH;
        put(s, rxx, bz, 0, cy, cz, sn, cs, uE0 / texW, vt0, 0f, -cs[0], -sn[0]);
        put(s, lx, bz, 0, cy, cz, sn, cs, uN0 / texW, vt0, 0f, -cs[0], -sn[0]);
        put(s, lx, az, 0, cy, cz, sn, cs, uN0 / texW, vt1, 0f, -cs[0], -sn[0]);
        put(s, rxx, az, 0, cy, cz, sn, cs, uE0 / texW, vt1, 0f, -cs[0], -sn[0]);
        // tapa de abajo (palma / suela)
        int e = rings - 1;
        float ub0 = (tu + d + w) / texW, ub1 = (tu + d + w + w) / texW;
        put(s, rxx, az, e, cy, cz, sn, cs, ub1, vt1, 0f, cs[e], sn[e]);
        put(s, lx, az, e, cy, cz, sn, cs, ub0, vt1, 0f, cs[e], sn[e]);
        put(s, lx, bz, e, cy, cz, sn, cs, ub0, vt0, 0f, cs[e], sn[e]);
        put(s, rxx, bz, e, cy, cz, sn, cs, ub1, vt0, 0f, cs[e], sn[e]);
    }

    private static void quad(Sink s, float xa, float za, float xb, float zb, int k0, int k1,
                             float[] cy, float[] cz, float[] sn, float[] cs,
                             float ua, float ub, float va, float vb, float nx, float nz) {
        put(s, xb, zb, k0, cy, cz, sn, cs, ub, va, nx, -nz * sn[k0], nz * cs[k0]);
        put(s, xa, za, k0, cy, cz, sn, cs, ua, va, nx, -nz * sn[k0], nz * cs[k0]);
        put(s, xa, za, k1, cy, cz, sn, cs, ua, vb, nx, -nz * sn[k1], nz * cs[k1]);
        put(s, xb, zb, k1, cy, cz, sn, cs, ub, vb, nx, -nz * sn[k1], nz * cs[k1]);
    }

    private static void put(Sink s, float x, float z, int k, float[] cy, float[] cz, float[] sn, float[] cs,
                            float u, float v, float nx, float ny, float nz) {
        s.vertex(x, cy[k] - z * sn[k], cz[k] + z * cs[k], u, v, nx, ny, nz);
    }
}
