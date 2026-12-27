package com.telequinesis.anim;

/**
 * Una pose completa del cuerpo: un arreglo de canales en grados (y píxeles para el desplazamiento).
 * Convención de brazos y piernas, igual para los dos lados para poder escribir poses simétricas:
 *   X  negativo = hacia el frente
 *   Y  positivo = hacia adentro (brazos) / punta del pie hacia afuera (piernas)
 *   Z  positivo = separar del cuerpo
 *   T  positivo = giro del brazo sobre su propio eje, hacia adentro
 *   B  positivo = doblar el codo o la rodilla
 *   L  0..1     = cuánto sigue el brazo la mirada
 */
public final class Pose {
    public static final int HX = 0, HY = 1, HZ = 2;
    public static final int BX = 3, BY = 4, BZ = 5;
    public static final int RAX = 6, RAY = 7, RAZ = 8, RAT = 9, RAB = 10, RAL = 11;
    public static final int LAX = 12, LAY = 13, LAZ = 14, LAT = 15, LAB = 16, LAL = 17;
    public static final int RLX = 18, RLY = 19, RLZ = 20, RLB = 21;
    public static final int LLX = 22, LLY = 23, LLZ = 24, LLB = 25;
    /** Desplazamiento de todo el cuerpo en píxeles; OY positivo = hacia arriba. */
    public static final int OX = 26, OY = 27, OZ = 28;
    /** Inclinación de todo el cuerpo: RP hacia el frente, RR alabeo, RW giro. */
    public static final int RP = 29, RR = 30, RW = 31;
    /** 1 = pega el pie más bajo al suelo; 0 = libre en el aire. */
    public static final int GR = 32;
    public static final int N = 33;

    public static final long HEAD = 0b111L;
    public static final long TORSO = 0b111L << BX;
    public static final long RARM = 0b111111L << RAX;
    public static final long LARM = 0b111111L << LAX;
    public static final long ARMS = RARM | LARM;
    public static final long LEGS = 0b11111111L << RLX;
    public static final long ROOT = 0b1111111L << OX;
    public static final long UPPER = HEAD | TORSO | ARMS;
    public static final long ALL = (1L << N) - 1;

    public final float[] v = new float[N];

    public Pose copy(Pose o) {
        System.arraycopy(o.v, 0, v, 0, N);
        return this;
    }

    public Pose clear() {
        java.util.Arrays.fill(v, 0f);
        return this;
    }

    public Pose lerp(Pose o, float w) {
        return lerp(o, w, ALL);
    }

    public Pose lerp(Pose o, float w, long mask) {
        if (w <= 0f) return this;
        if (w > 1f) w = 1f;
        for (int k = 0; k < N; k++) {
            if ((mask >>> k & 1L) != 0L) v[k] += (o.v[k] - v[k]) * w;
        }
        return this;
    }

    // --- escritura rápida de poses ---
    public Pose head(float x, float y, float z) { v[HX] = x; v[HY] = y; v[HZ] = z; return this; }
    public Pose body(float x, float y, float z) { v[BX] = x; v[BY] = y; v[BZ] = z; return this; }

    public Pose rArm(float x, float y, float z, float twist, float bend, float look) {
        v[RAX] = x; v[RAY] = y; v[RAZ] = z; v[RAT] = twist; v[RAB] = bend; v[RAL] = look;
        return this;
    }

    public Pose lArm(float x, float y, float z, float twist, float bend, float look) {
        v[LAX] = x; v[LAY] = y; v[LAZ] = z; v[LAT] = twist; v[LAB] = bend; v[LAL] = look;
        return this;
    }

    public Pose arms(float x, float y, float z, float twist, float bend, float look) {
        return rArm(x, y, z, twist, bend, look).lArm(x, y, z, twist, bend, look);
    }

    public Pose rLeg(float x, float y, float z, float bend) { v[RLX] = x; v[RLY] = y; v[RLZ] = z; v[RLB] = bend; return this; }
    public Pose lLeg(float x, float y, float z, float bend) { v[LLX] = x; v[LLY] = y; v[LLZ] = z; v[LLB] = bend; return this; }
    public Pose move(float x, float y, float z) { v[OX] = x; v[OY] = y; v[OZ] = z; return this; }
    public Pose tilt(float pitch, float roll, float yaw) { v[RP] = pitch; v[RR] = roll; v[RW] = yaw; return this; }
    public Pose ground(float g) { v[GR] = g; return this; }
}
