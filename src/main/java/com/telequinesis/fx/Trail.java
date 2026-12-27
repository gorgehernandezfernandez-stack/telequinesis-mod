package com.telequinesis.fx;

/** Estela: recuerda por dónde pasó un punto (mano, pie) y la dibuja como vapor que se deshace. */
public final class Trail {
    private final V3[] pts;
    private final float[] str;
    private int n;

    public Trail(int cap) {
        pts = new V3[cap];
        str = new float[cap];
    }

    public void push(V3 p, float strength) {
        for (int i = Math.min(n, pts.length - 1); i > 0; i--) {
            pts[i] = pts[i - 1];
            str[i] = str[i - 1];
        }
        pts[0] = p;
        str[0] = strength;
        if (n < pts.length) n++;
    }

    public void clear() {
        n = 0;
    }

    public boolean visible() {
        for (int i = 0; i < n; i++) if (str[i] > 0.01f) return true;
        return false;
    }

    /** {@code head}: posición exacta en este cuadro, para que la estela salga pegada a la mano. */
    public void render(FxCanvas c, V3 head, float strength, float pt, float width, float alpha) {
        if (n < 2) return;
        V3[] p = new V3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1];
        p[0] = head;
        w[0] = width;
        a[0] = alpha * strength;
        for (int i = 0; i < n; i++) {
            float t = Math.min(1f, (i + pt) / (pts.length - 1f));
            p[i + 1] = pts[i];
            w[i + 1] = width * (1f - t * 0.8f);
            a[i + 1] = alpha * str[i] * (1f - t) * (1f - t);
        }
        c.ribbon(p, w, a, n + 1, Palette.VAPOR, Palette.VAPOR);
        // y el aire se queda temblando detrás
        for (int i = 0; i <= n; i++) {
            w[i] = width * (1.6f + i * 0.12f);
            a[i] = Math.min(1f, a[i] * 2.4f);
        }
        Air.haze(c, p, w, a, n + 1, 0.10);
    }
}
