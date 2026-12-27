package com.telequinesis.fx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Cúpula de hexágonos: el dual de una esfera geodésica (como un balón de fútbol muy fino). */
public final class HexDome {
    private static final V3[] CENTER;
    private static final V3[][] CORNER;

    private HexDome() {}

    static {
        int f = 4;
        double g = (1 + Math.sqrt(5)) / 2;
        V3[] ico = {
                new V3(-1, g, 0), new V3(1, g, 0), new V3(-1, -g, 0), new V3(1, -g, 0),
                new V3(0, -1, g), new V3(0, 1, g), new V3(0, -1, -g), new V3(0, 1, -g),
                new V3(g, 0, -1), new V3(g, 0, 1), new V3(-g, 0, -1), new V3(-g, 0, 1)};
        int[][] face = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
                {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
        List<V3> verts = new ArrayList<>();
        List<List<V3>> around = new ArrayList<>();
        for (int[] t : face) {
            V3 a = ico[t[0]].norm(), b = ico[t[1]].norm(), c = ico[t[2]].norm();
            int[][] id = new int[f + 1][];
            for (int i = 0; i <= f; i++) {
                id[i] = new int[i + 1];
                for (int j = 0; j <= i; j++) {
                    double u = 1 - i / (double) f, w = j / (double) f, v = 1 - u - w;
                    V3 p = a.mul(u).add(b.mul(v)).add(c.mul(w)).norm();
                    id[i][j] = vertex(verts, around, p);
                }
            }
            for (int i = 0; i < f; i++) {
                for (int j = 0; j <= i; j++) {
                    addTri(verts, around, id[i][j], id[i + 1][j], id[i + 1][j + 1]);
                    if (j < i) addTri(verts, around, id[i][j], id[i + 1][j + 1], id[i][j + 1]);
                }
            }
        }
        CENTER = verts.toArray(new V3[0]);
        CORNER = new V3[CENTER.length][];
        for (int i = 0; i < CENTER.length; i++) {
            V3 n = CENTER[i], s = n.side(), t = n.cross(s);
            V3[] q = around.get(i).toArray(new V3[0]);
            Arrays.sort(q, (p1, p2) -> Double.compare(Math.atan2(p1.dot(t), p1.dot(s)), Math.atan2(p2.dot(t), p2.dot(s))));
            CORNER[i] = q;
        }
    }

    /** Los vértices de la orilla se comparten entre caras: se buscan por cercanía. */
    private static int vertex(List<V3> verts, List<List<V3>> around, V3 p) {
        for (int k = 0; k < verts.size(); k++) if (verts.get(k).dist(p) < 1.0e-5) return k;
        verts.add(p);
        around.add(new ArrayList<>());
        return verts.size() - 1;
    }

    private static void addTri(List<V3> v, List<List<V3>> around, int a, int b, int c) {
        V3 m = v.get(a).add(v.get(b)).add(v.get(c)).norm();
        around.get(a).add(m);
        around.get(b).add(m);
        around.get(c).add(m);
    }

    public static int cells() {
        return CENTER.length;
    }

    /**
     * @param open  0..1, las celdas aparecen desde el frente hacia atrás
     * @param front hacia dónde mira quien lo sostiene
     * @param hits  impactos recientes: x, y, z (dirección) y edad en ticks
     */
    public static void render(FxCanvas c, V3 o, double r, float open, V3 front, float[][] hits, int nHits, Palette pal, float power) {
        float time = c.time;
        for (int i = 0; i < CENTER.length; i++) {
            V3 d = CENTER[i];
            double back = Math.acos(Math.max(-1, Math.min(1, d.dot(front)))) / Math.PI;
            float show = (float) Math.max(0, Math.min(1, (open * 1.5 - back) * 3.2));
            if (show <= 0f) continue;
            V3 p = o.mad(d, r);
            double face = Math.abs(d.dot(c.cam.sub(p).norm()));
            float fres = (float) Math.pow(1 - face, 2.0);
            float flick = 0.5f + 0.5f * (float) (Math.sin(time * 0.11 + i * 2.399) * Math.sin(time * 0.047 + i * 1.13));
            float wave = 0f;
            for (int h = 0; h < nHits; h++) {
                double ang = Math.acos(Math.max(-1, Math.min(1, d.x * hits[h][0] + d.y * hits[h][1] + d.z * hits[h][2])));
                double age = hits[h][3];
                double front1 = (ang - age * 0.115) / 0.17;
                wave += (float) (Math.exp(-front1 * front1) * Math.max(0, 1 - age / 22) + Math.exp(-ang * ang / 0.05) * Math.max(0, 1 - age / 14) * 1.2);
            }
            float birth = show * (1f - show) * 4f;
            float edge = power * show * (0.10f + 0.58f * fres + 0.12f * flick) + 0.8f * wave + 0.55f * birth;
            float fill = power * show * (0.015f + 0.13f * fres + 0.045f * flick * flick) + 0.30f * wave + 0.12f * birth;
            edge = Math.min(1f, edge);
            fill = Math.min(1f, fill);
            int col = Palette.mix(Palette.mix(pal.main, pal.alt, flick * 0.7f), pal.core, Math.min(1f, wave + birth * 0.4f));
            V3[] q = CORNER[i];
            int n = q.length;
            double lift = r * (1 + 0.05 * wave - 0.03 * birth);
            for (int k = 0; k < n; k++) {
                V3 a = q[k], b = q[(k + 1) % n];
                V3 a0 = at(o, d, a, 0.95, lift), b0 = at(o, d, b, 0.95, lift);
                V3 a1 = at(o, d, a, 0.80, lift), b1 = at(o, d, b, 0.80, lift);
                c.glow(a0, col, edge);
                c.glow(b0, col, edge);
                c.glow(b1, col, fill);
                c.glow(a1, col, fill);
                if ((k & 1) == 0) {
                    V3 e1 = at(o, d, q[(k + 2) % n], 0.80, lift);
                    V3 m = o.mad(d, lift);
                    boolean last = k + 1 >= n;
                    c.glow(a1, col, fill);
                    c.glow(b1, col, fill);
                    c.glow(last ? m : e1, col, last ? fill * 0.5f : fill);
                    c.glow(m, col, fill * 0.5f);
                }
            }
        }
    }

    private static V3 at(V3 o, V3 d, V3 corner, double s, double r) {
        return o.mad(d.lerp(corner, s).norm(), r);
    }
}
