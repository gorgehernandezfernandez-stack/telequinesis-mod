package com.telequinesis.anim;

import java.util.ArrayList;
import java.util.List;

/**
 * Animación de una sola vez, hecha con cuadros clave. Solo toca los canales que se escriben;
 * lo demás sigue con la locomoción (así se puede golpear mientras se corre o se vuela).
 */
public final class Clip {
    public final float length;
    private final float fadeIn;
    private final float fadeOut;
    private final List<Key> keys = new ArrayList<>();
    private float[][] times;
    private float[][] values;
    private Ease[][] eases;

    public Clip(float length, float fadeIn, float fadeOut) {
        this.length = length;
        this.fadeIn = fadeIn;
        this.fadeOut = fadeOut;
    }

    public final class Key {
        final float t;
        final Ease ease;
        final float[] val = new float[Pose.N];

        Key(float t, Ease ease) {
            this.t = t;
            this.ease = ease;
            java.util.Arrays.fill(val, Float.NaN);
        }

        private Key put(int from, float... x) {
            System.arraycopy(x, 0, val, from, x.length);
            return this;
        }

        public Key head(float x, float y, float z) { return put(Pose.HX, x, y, z); }
        public Key body(float x, float y, float z) { return put(Pose.BX, x, y, z); }
        public Key rArm(float x, float y, float z, float t, float b, float l) { return put(Pose.RAX, x, y, z, t, b, l); }
        public Key lArm(float x, float y, float z, float t, float b, float l) { return put(Pose.LAX, x, y, z, t, b, l); }
        public Key arms(float x, float y, float z, float t, float b, float l) { return rArm(x, y, z, t, b, l).lArm(x, y, z, t, b, l); }
        public Key rLeg(float x, float y, float z, float b) { return put(Pose.RLX, x, y, z, b); }
        public Key lLeg(float x, float y, float z, float b) { return put(Pose.LLX, x, y, z, b); }
        public Key move(float x, float y, float z) { return put(Pose.OX, x, y, z); }
        public Key tilt(float p, float r, float w) { return put(Pose.RP, p, r, w); }
        public Key ground(float g) { return put(Pose.GR, g); }

        public Key key(float t, Ease ease) { return Clip.this.key(t, ease); }
        public Clip done() { return Clip.this.bake(); }
    }

    public Key key(float t, Ease ease) {
        Key k = new Key(t, ease);
        keys.add(k);
        return k;
    }

    Clip bake() {
        times = new float[Pose.N][];
        values = new float[Pose.N][];
        eases = new Ease[Pose.N][];
        for (int c = 0; c < Pose.N; c++) {
            int n = 0;
            for (Key k : keys) if (!Float.isNaN(k.val[c])) n++;
            if (n == 0) continue;
            times[c] = new float[n];
            values[c] = new float[n];
            eases[c] = new Ease[n];
            int j = 0;
            for (Key k : keys) {
                if (Float.isNaN(k.val[c])) continue;
                times[c][j] = k.t;
                values[c][j] = k.val[c];
                eases[c][j] = k.ease;
                j++;
            }
        }
        return this;
    }

    /** Aplica el clip sobre la pose. {@code legs}: 0 ignora piernas y desplazamiento (corriendo o volando). */
    public void apply(Pose p, float t, float weight, float legs) {
        if (t < 0f || t >= length || weight <= 0f) return;
        float w = weight * Ease.smooth(fadeIn <= 0f ? 1f : t / fadeIn) * Ease.smooth(fadeOut <= 0f ? 1f : (length - t) / fadeOut);
        for (int c = 0; c < Pose.N; c++) {
            float[] ts = times[c];
            if (ts == null) continue;
            float cw = c >= Pose.RLX ? w * legs : w;
            if (cw <= 0f) continue;
            p.v[c] += (sample(c, t) - p.v[c]) * cw;
        }
    }

    private float sample(int c, float t) {
        float[] ts = times[c];
        float[] vs = values[c];
        int n = ts.length;
        if (t <= ts[0]) return vs[0];
        if (t >= ts[n - 1]) return vs[n - 1];
        int k = 1;
        while (ts[k] < t) k++;
        float u = (t - ts[k - 1]) / (ts[k] - ts[k - 1]);
        return vs[k - 1] + (vs[k] - vs[k - 1]) * eases[c][k].at(u);
    }
}
