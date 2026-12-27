package com.telequinesis.anim;

/**
 * Convierte una {@link Pose} en posiciones y rotaciones reales de cada parte del modelo.
 * El torso gira desde la cintura y arrastra cabeza y brazos (en el juego normal cada parte va por su lado).
 */
public final class Rig {
    public static final int HEAD = 0, BODY = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
    public static final float ELBOW = 4f, KNEE = 6f;
    /** Altura del centro de giro del cuerpo, en píxeles del modelo. */
    public static final float PIVOT_Y = 12f;
    public static final float SCALE = 0.9375f;

    public final float[][] pos = new float[6][3];
    public final float[][] rot = new float[6][3];
    /** Dobleces en radianes: brazo derecho, brazo izquierdo, pierna derecha, pierna izquierda. */
    public final float[] bend = new float[4];
    public M3 root = new M3();
    /** Desplazamiento del cuerpo completo en píxeles del modelo (y hacia abajo). */
    public final float[] off = new float[3];
    /** Manos y pies ya con todo aplicado, en píxeles del modelo. */
    public final float[] handR = new float[3], handL = new float[3], footR = new float[3], footL = new float[3];
    public final float[] chest = new float[3];

    private final float[] tmp = new float[3];
    private final float[] c = new float[3];

    public void solve(Pose p, float headYaw, float headPitch, float footLine) {
        final float D = M3.DEG;
        final float[] v = p.v;

        root = M3.rz(v[Pose.RR] * D).mul(M3.rx(v[Pose.RP] * D)).mul(M3.ry(v[Pose.RW] * D));
        M3 look = M3.ry(headYaw * D).mul(M3.rx(headPitch * D));
        M3 lookLocal = root.transpose().mul(look);
        M3 torso = M3.euler(v[Pose.BX] * D, v[Pose.BY] * D, v[Pose.BZ] * D);

        // cabeza: mira a donde mira el jugador, con límite de cuello
        lookLocal.mul(M3.euler(v[Pose.HX] * D, v[Pose.HY] * D, v[Pose.HZ] * D)).toEuler(tmp);
        rot[HEAD][0] = Ease.clamp(tmp[0], -68f * D, 80f * D);
        rot[HEAD][1] = Ease.clamp(tmp[1], -80f * D, 80f * D);
        rot[HEAD][2] = Ease.clamp(tmp[2], -40f * D, 40f * D);
        place(HEAD, torso, 0f, -12f, 0f);

        torso.toEuler(rot[BODY]);
        place(BODY, torso, 0f, -12f, 0f);

        M3 frameR = M3.blend(torso, lookLocal, Ease.clamp01(v[Pose.RAL]));
        M3 armR = frameR.mul(M3.euler(v[Pose.RAX] * D, -v[Pose.RAY] * D, v[Pose.RAZ] * D)).mul(M3.ry(-v[Pose.RAT] * D));
        armR.toEuler(rot[RARM]);
        place(RARM, torso, -5f, -10f, 0f);
        bend[0] = -Math.max(0f, v[Pose.RAB]) * D;

        M3 frameL = M3.blend(torso, lookLocal, Ease.clamp01(v[Pose.LAL]));
        M3 armL = frameL.mul(M3.euler(v[Pose.LAX] * D, v[Pose.LAY] * D, -v[Pose.LAZ] * D)).mul(M3.ry(v[Pose.LAT] * D));
        armL.toEuler(rot[LARM]);
        place(LARM, torso, 5f, -10f, 0f);
        bend[1] = -Math.max(0f, v[Pose.LAB]) * D;

        M3 legR = M3.euler(v[Pose.RLX] * D, v[Pose.RLY] * D, v[Pose.RLZ] * D);
        legR.toEuler(rot[RLEG]);
        set(pos[RLEG], -1.9f, 12f, 0f);
        bend[2] = Math.max(0f, v[Pose.RLB]) * D;

        M3 legL = M3.euler(v[Pose.LLX] * D, -v[Pose.LLY] * D, -v[Pose.LLZ] * D);
        legL.toEuler(rot[LLEG]);
        set(pos[LLEG], 1.9f, 12f, 0f);
        bend[3] = Math.max(0f, v[Pose.LLB]) * D;

        off[0] = v[Pose.OX];
        off[1] = -v[Pose.OY];
        off[2] = v[Pose.OZ];
        float gr = v[Pose.GR];
        if (gr > 0f) {
            float low = Math.max(sole(legR, pos[RLEG], bend[2]), sole(legL, pos[LLEG], bend[3]));
            off[1] += (footLine - low) * gr;
        }

        limbEnd(armR, pos[RARM], -1f, 9.5f, ELBOW, bend[0], handR);
        limbEnd(armL, pos[LARM], 1f, 9.5f, ELBOW, bend[1], handL);
        limbEnd(legR, pos[RLEG], 0f, 11.5f, KNEE, bend[2], footR);
        limbEnd(legL, pos[LLEG], 0f, 11.5f, KNEE, bend[3], footL);
        set(tmp, torso.tx(0, -8f, 0), 12f + torso.ty(0, -8f, 0), torso.tz(0, -8f, 0));
        rootApply(tmp, chest);
    }

    private void place(int part, M3 torso, float x, float y, float z) {
        pos[part][0] = torso.tx(x, y, z);
        pos[part][1] = 12f + torso.ty(x, y, z);
        pos[part][2] = torso.tz(x, y, z);
    }

    /** Punto más bajo de la suela (y del modelo, hacia abajo es positivo). */
    private float sole(M3 leg, float[] hip, float knee) {
        LimbMesh.centerAt(12f, KNEE, knee, c);
        float low = -1000f;
        for (int k = -1; k <= 1; k += 2) {
            float ly = c[0] - 2f * k * M3.sin(c[2]);
            float lz = c[1] + 2f * k * M3.cos(c[2]);
            float x = hip[0] + leg.tx(0f, ly, lz);
            float y = hip[1] + leg.ty(0f, ly, lz) - PIVOT_Y;
            float z = hip[2] + leg.tz(0f, ly, lz);
            low = Math.max(low, root.ty(x, y, z) + PIVOT_Y);
        }
        return low;
    }

    private void limbEnd(M3 m, float[] origin, float x, float y, float joint, float b, float[] out) {
        LimbMesh.centerAt(y, joint, b, c);
        tmp[0] = origin[0] + m.tx(x, c[0], c[1]);
        tmp[1] = origin[1] + m.ty(x, c[0], c[1]);
        tmp[2] = origin[2] + m.tz(x, c[0], c[1]);
        rootApply(tmp, out);
    }

    private void rootApply(float[] in, float[] out) {
        float x = in[0], y = in[1] - PIVOT_Y, z = in[2];
        out[0] = root.tx(x, y, z) + off[0];
        out[1] = root.ty(x, y, z) + PIVOT_Y + off[1];
        out[2] = root.tz(x, y, z) + off[2];
    }

    /** Pasa un punto del modelo a coordenadas del mundo relativas a los pies del jugador. */
    public static void toWorld(float[] model, float bodyYaw, float[] out) {
        double x = model[0] / 16.0 * SCALE;
        double y = (model[1] / 16.0 - 1.501) * SCALE;
        double z = model[2] / 16.0 * SCALE;
        double t = Math.toRadians(180.0 - bodyYaw);
        double cs = Math.cos(t), sn = Math.sin(t);
        x = -x;
        out[0] = (float) (x * cs + z * sn);
        out[1] = (float) -y;
        out[2] = (float) (-x * sn + z * cs);
    }

    private static void set(float[] a, float x, float y, float z) {
        a[0] = x; a[1] = y; a[2] = z;
    }
}
