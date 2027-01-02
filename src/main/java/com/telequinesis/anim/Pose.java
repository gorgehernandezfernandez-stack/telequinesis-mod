package com.telequinesis.anim;

/** Pose del cuerpo con codos y rodillas. +z = frente, -x = derecha del jugador. */
public final class Pose {
    public static final int RU = 0, RL = 1, LU = 2, LL = 3, RT = 4, RS = 5, LT = 6, LS = 7;
    /** giro torso, inclinacion torso, ladeo torso, giro cabeza, inclinacion cabeza */
    public final double[] r = new double[5];
    /** direcciones: brazo der. (arriba, abajo), brazo izq., pierna der., pierna izq. */
    public final double[][] d = new double[8][];

    public static Pose of(double[] key) {
        Pose p = new Pose();
        System.arraycopy(key, 2, p.r, 0, 5);
        for (int i = 0; i < 8; i++) p.d[i] = M3.norm(M3.v(key[7 + i * 3], key[8 + i * 3], key[9 + i * 3]));
        return p;
    }
    public static Pose blend(Pose a, Pose b, double t) {
        Pose p = new Pose();
        for (int i = 0; i < 5; i++) p.r[i] = M3.mix(a.r[i], b.r[i], t);
        for (int i = 0; i < 8; i++) p.d[i] = M3.norm(M3.mix(a.d[i], b.d[i], t));
        return p;
    }
    private static double ease(int e, double x) {
        return switch (e) {
            case 1 -> x * x * x;
            case 2 -> 1 - Math.pow(1 - x, 3);
            case 3 -> x;
            default -> x * x * (3 - 2 * x);
        };
    }
    public static Pose sample(double[][] track, double t) {
        if (t <= track[0][0]) return of(track[0]);
        for (int i = 1; i < track.length; i++) {
            if (t < track[i][0]) {
                double x = (t - track[i - 1][0]) / (track[i][0] - track[i - 1][0]);
                return blend(of(track[i - 1]), of(track[i]), ease((int) track[i][1], x));
            }
        }
        return of(track[track.length - 1]);
    }
}
