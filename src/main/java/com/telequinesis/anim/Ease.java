package com.telequinesis.anim;

/** Curvas de aceleración para que los movimientos tengan peso. */
public enum Ease {
    LINEAR, IN, OUT, SMOOTH, SNAP, BACK, HOLD;

    public float at(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        return switch (this) {
            case LINEAR -> t;
            case IN -> t * t * t;
            case OUT -> 1f - (1f - t) * (1f - t) * (1f - t);
            case SMOOTH -> t * t * (3f - 2f * t);
            case SNAP -> 1f - (float) Math.pow(2.0, -10.0 * t);
            case BACK -> {
                float k = t - 1f;
                yield 1f + 2.70158f * k * k * k + 1.70158f * k * k;
            }
            case HOLD -> 0f;
        };
    }

    public static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    public static float clamp01(float t) {
        return t < 0f ? 0f : (t > 1f ? 1f : t);
    }

    public static float clamp(float t, float lo, float hi) {
        return t < lo ? lo : (t > hi ? hi : t);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Ruido suave y barato, valores aprox. entre -1 y 1. */
    public static float noise(float t, float seed) {
        return (float) (Math.sin(t * 1.0 + seed * 12.9898) * 0.5
                + Math.sin(t * 2.17 + seed * 78.233) * 0.3
                + Math.sin(t * 4.31 + seed * 37.719) * 0.2);
    }
}
