package com.telequinesis.fx;

/** Las cuentas que el servidor y el cliente tienen que hacer igual, para que lo que se ve coincida con lo que golpea. */
public final class MetalPath {
    /** Formas de una pieza. */
    public static final int BLADE = 0, SPIKE = 1, LANCE = 2, METEOR = 3;

    /** Ticks que sube la lluvia, los que se queda arriba y los que tarda en caer cada pieza. */
    public static final int RAIN_UP = 24, RAIN_HANG = 12, RAIN_FALL = 8, RAIN_COUNT = 44;

    /** Láminas alrededor de alguien: salen, se cierran, aplastan y se hunden. */
    public static final int PRESS_RISE = 9, PRESS_CLOSE = 14, PRESS_LEN = 38, PRESS_SINK = 16;

    /** Radio del meteoro ya terminado y ticks que tarda en formarse. */
    public static final float METEOR_RADIUS = 2.7f;
    public static final int METEOR_TICKS = 84;

    /** Ticks que tarda el muro en salir del piso y en volverse a meter. */
    public static final int WALL_UP = 8, WALL_DOWN = 12;

    private MetalPath() {}

    /** Radio del meteoro a los {@code t} ticks de empezar. Mientras siga la tecla apretada no deja de crecer, salvo que no quepa bajo el techo. */
    public static double meteorRadius(double t, boolean roof) {
        if (t <= METEOR_TICKS) return 0.3 + (METEOR_RADIUS - 0.3) * t / METEOR_TICKS;
        return roof ? METEOR_RADIUS : METEOR_RADIUS + (t - METEOR_TICKS) * 0.04;
    }

    /** Cuánto más arriba y más adelante flota por haber crecido, para que no toque el piso ni lo tape a él. */
    public static double meteorUp(double r) {
        return Math.max(0, r - METEOR_RADIUS) * 1.15;
    }

    public static double meteorAhead(double r) {
        return Math.max(0, r - METEOR_RADIUS) * 0.6;
    }

    /** Bloques recorridos a los {@code t} ticks de salir. */
    public static double travelled(int shape, double t) {
        return switch (shape) {
            case LANCE -> t * 2.4;
            // arranca despacio, como algo que pesa toneladas
            case METEOR -> t * 0.34 + t * t * 0.0105;
            default -> t * 2.7;
        };
    }

    /** Cuándo cae la pieza {@code i} de la lluvia, contando desde que empieza a caer. */
    public static int rainDelay(int i) {
        return i * 17 % RAIN_COUNT * 11 / RAIN_COUNT;
    }

    /** Cuántas piezas le tocan a cada quien. */
    public static int rainEach(int targets) {
        return targets <= 0 ? 0 : Math.max(1, Math.min(3, RAIN_COUNT / 2 / targets));
    }
}
