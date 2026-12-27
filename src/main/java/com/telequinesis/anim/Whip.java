package com.telequinesis.anim;

/** Ritmo del azotón: sube, cae, rebota... Lo comparten el brazo, el cuerpo azotado y el servidor. */
public final class Whip {
    public static final int LIFT = 9, BEAT = 9, FALL = 4, HITS = 4;
    public static final int LEN = LIFT + BEAT * (HITS - 1) + FALL;

    private Whip() {}

    /** @return número de golpe que cae justo en este tick, o -1. */
    public static int hitAt(int t) {
        int s = t - LIFT;
        return s >= 0 && s % BEAT == FALL ? s / BEAT : -1;
    }

    /** Ángulo del arco en grados: 90 = arriba de la cabeza, -20 = en el suelo. */
    public static double angle(double t) {
        double s = t - LIFT;
        if (s <= 0) return 90;
        double q = s % BEAT;
        if (q <= FALL) {
            double u = q / FALL;
            return 90 - 110 * u * u;
        }
        if (s >= LEN - LIFT) return -20;
        double u = Math.max(0, Math.min(1, (q - FALL - 1) / (BEAT - FALL - 1)));
        return -20 + 110 * u * (2 - u);
    }

    public static int beat(double t) {
        return Math.max(0, Math.min(HITS - 1, (int) ((t - LIFT) / BEAT)));
    }
}
