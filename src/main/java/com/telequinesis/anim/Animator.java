package com.telequinesis.anim;

import static com.telequinesis.anim.Ease.clamp;
import static com.telequinesis.anim.Ease.clamp01;
import static com.telequinesis.anim.Ease.lerp;
import static com.telequinesis.anim.Ease.noise;
import static com.telequinesis.anim.Ease.smooth;

/**
 * Mezcla todas las animaciones: locomoción (de pie, levitar, caminar, correr, agacharse, saltar, volar),
 * posturas mantenidas (agarre, escudo, caída sísmica...) y clips de una sola vez (golpes, lanzamientos...).
 */
public final class Animator {
    private final Pose out = new Pose();
    private final Pose a = new Pose();
    private final Pose b = new Pose();

    public Pose evaluate(AnimInput in) {
        stand(out, in);
        if (in.floatIdle > 0f) out.lerp(floating(a, in), smooth(in.floatIdle));
        if (in.walk > 0f) out.lerp(walking(a, in), in.walk);
        if (in.run > 0f) out.lerp(running(a, in), in.run);
        if (in.crouch > 0f) out.lerp(crouching(a, in), smooth(in.crouch));
        if (in.air > 0f) out.lerp(airborne(a, in), smooth(in.air));
        if (in.fly > 0f) out.lerp(flying(a, in), smooth(in.fly));

        float busy = Math.max(Math.max(in.walk, in.run), Math.max(in.air, in.fly));
        float still = 1f - clamp01(busy);

        if (in.hold > 0f) {
            float w = smooth(in.hold);
            holding(a, in);
            out.lerp(a, w, Pose.HEAD | Pose.TORSO | Pose.ARMS);
            out.lerp(a, w * still, Pose.LEGS | Pose.ROOT);
        }
        if (in.effort != null && in.effortAmount > 0f) {
            float w = smooth(in.effortAmount);
            effort(a, in);
            out.lerp(a, w, Pose.HEAD | Pose.TORSO | Pose.ARMS);
            out.lerp(a, w * still, Pose.LEGS | Pose.ROOT);
        }

        if (in.swing > 0f && in.clip == null) swing(out, in.swing, 1f);

        float legs = clamp01(1f - busy * 1.15f);
        if (in.prevClip != null && in.prevClipWeight > 0f) {
            in.prevClip.clip().apply(out, in.prevClipTime, in.prevClipWeight, legs);
        }
        if (in.clip != null) {
            float full = in.clip == ClipId.SLAM_LAND || in.clip == ClipId.LAND ? 1f : legs;
            in.clip.clip().apply(out, in.clipTime, 1f, full);
        }
        return out;
    }

    /**
     * Brazos en primera persona: los mismos clips, pero medidos desde los ojos.
     * Se resuelve con la cabeza en cero, así que "al frente" es el centro de la pantalla.
     */
    public Pose evaluateFirstPerson(AnimInput in) {
        float t = in.time;
        float br = sin(t * 0.085f), s = sin(t * 0.07f), s2 = sin(t * 0.052f + 1.3f);
        float cr = cos(in.stride), move = clamp01(Math.max(in.walk, in.run));
        // guardia relajada: manos abajo en las esquinas
        out.clear();
        out.rArm(-47f + br * 1.5f + s * 1.2f, 3, 9f + s2, 6, 50f + s * 2f, 1);
        out.lArm(-47f + br * 1.5f + s2 * 1.2f, 3, 9f + s, 6, 50f + s2 * 2f, 1);
        // caminar y correr
        a.clear();
        a.rArm(-46f - 13f * cr, 4, 10, 8, 62f + 9f * cr, 1).lArm(-46f + 13f * cr, 4, 10, 8, 62f - 9f * cr, 1);
        out.lerp(a, in.walk, Pose.ARMS);
        a.rArm(-43f - 19f * cr, 8, 10, 12, 72f + 12f * cr, 1).lArm(-43f + 19f * cr, 8, 10, 12, 72f - 12f * cr, 1);
        out.lerp(a, in.run, Pose.ARMS);
        // vuelo: suspendido con las palmas abajo, turbo con el puño al frente
        if (in.fly > 0f) {
            float turbo = smooth(in.turbo) * clamp01(in.flyForward * 1.4f);
            a.clear();
            a.rArm(-49f + s * 3f, -7, 17f + s2 * 2f, -16, 40f + s * 3f, 1).lArm(-49f + s2 * 3f, -7, 17f + s * 2f, -16, 40f + s2 * 3f, 1);
            b.clear();
            float sh = noise(t * 2.3f, 3f) * 0.9f;
            b.rArm(-97f + sh, 9, 0, 4, 4, 1).lArm(-26f + sh, 0, 16, 10, 24, 1);
            a.lerp(b, turbo, Pose.ARMS);
            out.lerp(a, smooth(in.fly), Pose.ARMS);
        }
        if (in.hold > 0f) {
            float w = smooth(in.hold);
            holding(a, in);
            a.v[Pose.RAX] += 4f;
            a.v[Pose.RAY] += 5f;
            out.lerp(a, w, Pose.RARM);
            out.lerp(a, w * smooth((in.strain - 0.45f) * 2.4f), Pose.LARM);
        }
        if (in.effort != null && in.effortAmount > 0f) {
            effort(a, in);
            // desde los ojos: un poco más altas y juntas para que se vean las dos manos
            if (in.effort == Effort.TEAR) {
                a.v[Pose.RAX] += 1.5f;
                a.v[Pose.LAX] += 1.5f;
                a.v[Pose.RAY] = a.v[Pose.RAY] * 0.72f + 5f;
                a.v[Pose.LAY] = a.v[Pose.LAY] * 0.72f + 5f;
            } else if (in.effort == Effort.HURL) {
                // la derecha se va hacia atrás, fuera de la vista; la izquierda apunta
                float g = smooth(in.effortT), n = noise(t * 2.6f, 1f) * (0.6f + 2.6f * g);
                a.rArm(lerp(-88f, -58f, g) + n, lerp(7f, -44f, g), lerp(2f, 26f, g), 6, lerp(10f, 104f, g), 1);
                a.lArm(lerp(-60f, -83f, g) - n, lerp(14f, 9f, g), 4, 8, lerp(34f, 12f, g), 1);
            } else if (in.effort == Effort.CRUSH) {
                a.v[Pose.RAX] += 5f;
                a.v[Pose.LAX] += 5f;
            } else if (in.effort == Effort.FLAIL) {
                a.v[Pose.RAX] = Math.max(a.v[Pose.RAX], -132f);
            }
            out.lerp(a, smooth(in.effortAmount), Pose.ARMS);
        }
        if (in.swing > 0f && in.clip == null) swing(out, in.swing, 0.8f);
        if (in.prevClip != null && in.prevClipWeight > 0f) in.prevClip.clip().apply(out, in.prevClipTime, in.prevClipWeight, 0f);
        if (in.clip != null) in.clip.clip().apply(out, in.clipTime, 1f, 0f);
        if (in.clip == ClipId.HEART) {
            float w = smooth((in.clipTime - 13.5f) / 5f) * smooth((37f - in.clipTime) / 7f), squeeze = smooth((in.clipTime - 26f) / 2.5f);
            a.clear();
            a.rArm(-77f + s * 1.2f, 13f, 3f, -46f, 26f + 16f * squeeze + noise(t * 3f, 2f) * 2.5f * squeeze, 1);
            out.lerp(a, w, Pose.RARM);
        }
        // el torso solo acompaña un poco: si gira completo, los brazos se salen de la vista
        out.v[Pose.BX] = clamp(out.v[Pose.BX] * 0.12f, -4f, 5f);
        out.v[Pose.BY] *= 0.38f;
        out.v[Pose.BZ] = 0f;
        out.v[Pose.RAL] = 1f;
        out.v[Pose.LAL] = 1f;
        for (int k = Pose.RLX; k < Pose.N; k++) out.v[k] = 0f;
        out.v[Pose.OY] = move > 0f ? 0.5f * Math.abs(cr) * move : 0f;
        return out;
    }

    // ------------------------------------------------------------------ locomoción

    private static Pose stand(Pose p, AnimInput in) {
        float br = sin(in.time * 0.085f);
        p.clear();
        p.head(0, 0, 0).body(2.5f + br * 1.1f, 0, 0);
        p.rArm(5f + br * 1.6f, 4, 13f + br * 1.6f, 26, 24f + br * 3f, 0);
        p.lArm(1f + br * 1.6f, 4, 13f + br * 1.6f, 26, 28f + br * 3f, 0);
        p.rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7);
        return p.ground(1);
    }

    /** Quieto con el poder encendido: el cuerpo se separa del suelo y flota. */
    private static Pose floating(Pose p, AnimInput in) {
        float t = in.time;
        float s = sin(t * 0.07f), s2 = sin(t * 0.052f + 1.3f), br = sin(t * 0.085f);
        p.clear();
        p.head(-3, 0, s2 * 1.5f).body(-3f + br * 1.4f, s2 * 2.5f, s * 1.2f);
        p.rArm(-6f + s * 4f, -6, 27f + s2 * 4f, -14, 26f + s * 6f, 0);
        p.lArm(2f + s2 * 4f, -6, 25f + s * 4f, -14, 30f + s2 * 6f, 0);
        p.rLeg(5f + s * 3f, 5, 4, 16f + s * 6f).lLeg(-12f + s2 * 4f, 7, 5, 36f + s2 * 8f);
        p.move(s2 * 0.4f, 3.4f + s * 1.1f, 0).tilt(0, s2 * 1.2f, 0);
        return p.ground(1);
    }

    private static Pose walking(Pose p, AnimInput in) {
        float f = in.stride;
        float cr = cos(f), sr = sin(f);
        p.clear();
        p.head(0, 0, 0).body(6f + 1.2f * cos(2 * f), -8f * cr, 2.2f * sr);
        p.rLeg(-3f + 31f * cr, 4, 2, kneeWalk(f)).lLeg(-3f - 31f * cr, 4, 2, kneeWalk(f + PI));
        p.rArm(4f - 27f * cr, 3, 11, 22, 26f + 15f * cr, 0);
        p.lArm(4f + 27f * cr, 3, 11, 22, 26f - 15f * cr, 0);
        p.move(-0.5f * sr, 0, 0);
        return p.ground(1);
    }

    private static float kneeWalk(float f) {
        float swing = Math.max(0f, sin(f + 0.35f));
        float load = Math.max(0f, sin(f - PI - 0.15f));
        return 5f + 54f * (float) Math.pow(swing, 1.4) + 9f * load * load;
    }

    private static Pose running(Pose p, AnimInput in) {
        float f = in.stride;
        float cr = cos(f), sr = sin(f);
        p.clear();
        p.head(-2, 0, 0).body(19f + 2.5f * cos(2 * f + 0.6f), -14f * cr, 3f * sr);
        p.rLeg(-17f + 49f * cr, 3, 1, kneeRun(f)).lLeg(-17f - 49f * cr, 3, 1, kneeRun(f + PI));
        p.rArm(-4f - 47f * cr, 6, 9, 20, 88f + 20f * cr, 0);
        p.lArm(-4f + 47f * cr, 6, 9, 20, 88f - 20f * cr, 0);
        // en la zancada larga los dos pies se despegan un instante
        float hop = Math.max(0f, Math.abs(cr) - 0.35f);
        p.move(-0.4f * sr, 2.2f * hop, 0);
        return p.ground(1);
    }

    private static float kneeRun(float f) {
        float swing = Math.max(0f, sin(f - 0.12f));
        float load = Math.max(0f, sin(f - PI + 0.2f));
        return 13f + 98f * (float) Math.pow(swing, 1.25) + 12f * load * load;
    }

    private static Pose crouching(Pose p, AnimInput in) {
        float f = in.stride;
        float m = clamp01(Math.max(in.walk, in.run) * 2f);
        float cr = cos(f) * m, br = sin(in.time * 0.085f) * (1f - m);
        float lift = (float) Math.pow(Math.max(0f, sin(f)), 1.5) * m;
        float liftL = (float) Math.pow(Math.max(0f, sin(f + PI)), 1.5) * m;
        p.clear();
        p.head(0, 0, 0).body(31f + br * 1.2f, -5f * cr, 0);
        p.rLeg(-39f + 17f * cr, 8, 5, 72f + 26f * lift).lLeg(-50f - 17f * cr, 8, 5, 86f + 26f * liftL);
        p.rArm(-26f - 12f * cr, 6, 13, 28, 62, 0);
        p.lArm(-34f + 12f * cr, 6, 13, 28, 70, 0);
        return p.ground(1);
    }

    private static Pose airborne(Pose p, AnimInput in) {
        float up = clamp01(in.vertical * 2.6f + 0.45f);
        float t = in.time;
        a_rise.clear();
        a_rise.head(0, 0, 0).body(4, 0, 0)
                .rArm(-24, 0, 24, 8, 46, 0).lArm(14, 0, 28, 8, 40, 0)
                .rLeg(-44, 2, 2, 72).lLeg(12, 2, 2, 36);
        float w = sin(t * 0.5f) * 5f;
        p.clear();
        p.head(4, 0, 0).body(9, 0, 0)
                .rArm(-14f + w, 0, 62f + w, -10, 26, 0).lArm(-14f - w, 0, 62f - w, -10, 26, 0)
                .rLeg(-14f + w * 0.6f, 4, 6, 26).lLeg(-26f - w * 0.6f, 4, 6, 42);
        return p.lerp(a_rise, smooth(up));
    }

    private static final Pose a_rise = new Pose();

    // ------------------------------------------------------------------ vuelo

    private Pose flying(Pose p, AnimInput in) {
        float t = in.time;
        float s = sin(t * 0.075f), s2 = sin(t * 0.058f + 0.9f);
        float fw = in.flyForward, up = in.flyUp, sd = in.flySide;
        float turbo = smooth(in.turbo);
        float speed = clamp01((float) Math.sqrt(fw * fw + up * up + sd * sd));

        // suspendido: manos a los lados como estabilizadores
        p.clear();
        p.head(0, 0, 0).body(-2f + s * 1.5f, 0, 0);
        p.rArm(4f + s * 5f, -4, 31f + s2 * 5f, -22, 20f + s * 5f, 0);
        p.lArm(6f + s2 * 5f, -4, 31f + s * 5f, -22, 20f + s2 * 5f, 0);
        p.rLeg(6f + s * 4f, 4, 3, 17f + s2 * 6f).lLeg(-15f + s2 * 4f, 6, 4, 44f + s * 7f);
        p.move(0, s * 1.4f, 0);

        // crucero: cuerpo extendido, brazos atrás empujando, piernas como estela
        float cruise = smooth(clamp01(Math.abs(fw) * 1.25f + Math.max(0f, up) * 0.75f));
        if (fw < -0.05f) cruise *= 0.35f;
        float fl = sin(t * 0.55f) * 3f;
        b.clear();
        b.head(0, 0, 0).body(-7, 0, 0);
        b.rArm(17, 6, 13f + s * 2f, 8, 9, 0).lArm(17, 6, 13f + s2 * 2f, 8, 9, 0);
        b.rLeg(5f + fl, 2, 1.5f, 5).lLeg(-3f - fl, 2, 1.5f, 19f + fl);
        p.lerp(b, cruise);

        // turbo: puño al frente
        if (turbo > 0f) {
            float sh = noise(t * 2.3f, 3f) * 1.3f;
            b.clear();
            b.head(-4, 0, 0).body(-10, -9, 0);
            b.rArm(-176f + sh, 3, 4, 0, 3, 0).lArm(20f + sh, 8, 9, 10, 12, 0);
            b.rLeg(7f + fl * 0.5f, 1, 1, 3).lLeg(1f - fl * 0.5f, 1, 1, 9);
            p.lerp(b, turbo * cruise);
        }

        // el eje del cuerpo se alinea con la dirección en que vuela
        float dir = (float) Math.toDegrees(Math.atan2(up, Math.max(Math.abs(fw), 0.0001f)));
        float lean = smooth(clamp01(Math.abs(fw) * 1.1f)) * lerp(0.72f, 0.96f, turbo);
        float pitch = fw >= 0f ? (90f - dir) * lean : -26f * clamp01(-fw);
        p.v[Pose.RP] = pitch * clamp01(speed * 1.6f);
        // alabeo positivo = se inclina hacia su derecha
        p.v[Pose.RR] = -clamp(in.bank + sd * 24f * (1f - 0.5f * lean), -58f, 58f);
        // frenado o ascenso puro: rodillas y brazos acompañan
        if (up < 0f) {
            float d = clamp01(-up) * (1f - cruise);
            p.v[Pose.RLB] += 22f * d;
            p.v[Pose.LLB] += 18f * d;
            p.v[Pose.RAZ] += 26f * d;
            p.v[Pose.LAZ] += 26f * d;
        }
        return p;
    }

    // ------------------------------------------------------------------ posturas mantenidas

    /** Brazo extendido hacia el objetivo; el temblor crece con la masa. */
    private static Pose holding(Pose p, AnimInput in) {
        float t = in.time;
        float k = lerp(0.5f, 3.4f, in.strain);
        float n1 = noise(t * 1.9f, 1f) * k, n2 = noise(t * 2.2f, 2f) * k;
        float s = sin(t * 0.08f);
        p.clear();
        p.head(2f * in.strain, 0, 0).body(lerp(3f, 9f, in.strain) + n2 * 0.3f, -19f, 0);
        p.rArm(-91f + n1 + s * 1.2f, 2f + n2, 1, 4f, 7f + n2 * 0.6f, 1);
        // el otro brazo hace contrapeso; con mucha masa, también empuja
        a_counter.clear();
        a_counter.lArm(-70f + n2 * 1.3f, 16f + n1, 5, 10, 34f + n1, 0.8f);
        p.lArm(17f + s * 3f, -4, 25f + n2, 12, 38f, 0);
        p.lerp(a_counter, smooth((in.strain - 0.45f) * 2.4f), Pose.LARM);
        p.rLeg(14, 9, 5, 12f + 12f * in.strain).lLeg(-20f - 8f * in.strain, 5, 6, 26f + 20f * in.strain);
        return p.ground(1);
    }

    private static final Pose a_counter = new Pose();

    /** Las posturas de esfuerzo: mientras más avanza, más tiembla el cuerpo entero. */
    private static Pose effort(Pose p, AnimInput in) {
        float t = in.time, u = clamp01(in.effortT);
        float k = lerp(0.6f, 4.6f, u * u);
        float n1 = noise(t * 2.6f, 1f) * k, n2 = noise(t * 3.1f, 2f) * k, n3 = noise(t * 2.2f, 3f) * k;
        p.clear();
        switch (in.effort) {
            case TEAR -> {
                // como abrir una puerta trabada: las manos juntas y luego hacia afuera, a jalones
                float g = pulls(u, 3);
                float y = lerp(20f, -34f, g), b = lerp(12f, 48f, g);
                p.head(lerp(4f, 13f, u) + n3 * 0.4f, n1 * 0.4f, n2 * 0.4f).body(lerp(12f, -9f, g) + n3 * 0.4f, n1 * 0.3f, n2 * 0.25f);
                p.rArm(-85f + n1, y + n2, 2f, lerp(-28f, -8f, g), b + n3, 0.9f);
                p.lArm(-85f + n2, y + n1, 2f, lerp(-28f, -8f, g), b - n3, 0.9f);
                p.rLeg(20, 10, 9f + 3f * u, 20f + 6f * u).lLeg(-24, 8, 9f + 3f * u, 32f + 6f * u);
            }
            case HURL -> {
                float g = smooth(u);
                p.head(lerp(0f, -8f, g), 0, 0).body(lerp(4f, -24f, g) + n3 * 0.3f, lerp(-14f, 32f, g), -5f * g);
                p.rArm(lerp(-90f, -168f, g) + n1, lerp(2f, -22f, g), lerp(1f, 14f, g), 6, lerp(8f, 58f, g) + n2, lerp(0.9f, 0.1f, g));
                p.lArm(lerp(-72f, -138f, g) + n2, lerp(14f, 8f, g), lerp(5f, 14f, g), 10, lerp(30f, 48f, g) + n1, lerp(0.8f, 0.2f, g));
                p.rLeg(lerp(14f, 24f, g), 10, 6, lerp(14f, 36f, g)).lLeg(lerp(-20f, -14f, g), 5, 6, lerp(28f, 14f, g));
            }
            case HEAD -> {
                // una mano a la sien, la otra cerrándose sobre el objetivo
                p.head(6f + n3 * 0.3f, 0, -3).body(4f + n2 * 0.3f, -14, 0);
                p.rArm(-92f + n1, 4f + n2, 1, lerp(-20f, 12f, u), lerp(8f, 26f, u) + n3 * 0.6f, 1);
                p.lArm(-95, -34, 5, 8, 120, 0);
                p.rLeg(14, 9, 5, 16).lLeg(-20, 5, 6, 28);
            }
            case CRUSH -> {
                // las palmas se cierran a golpes
                float g = pulls(u, 4);
                float y = lerp(-40f, 22f, g);
                p.head(lerp(0f, 10f, u), 0, n3 * 0.3f).body(lerp(2f, 16f, g) + n3 * 0.3f, n1 * 0.3f, 0);
                p.rArm(-81f + n1, y + n2, lerp(8f, 2f, g), lerp(-6f, 22f, g), lerp(24f, 34f, g) + n3, 0.8f);
                p.lArm(-81f + n2, y + n1, lerp(8f, 2f, g), lerp(-6f, 22f, g), lerp(24f, 34f, g) - n3, 0.8f);
                p.rLeg(18, 9, 7, 20).lLeg(-26, 6, 7, 38);
            }
            case FLAIL -> {
                float a = (float) Whip.angle(in.effortTicks), up = clamp01((a + 20f) / 110f), low = 1f - up;
                int beat = Whip.beat(in.effortTicks);
                float side = beat >= 3 ? 0f : (beat & 1) == 0 ? 1f : -1f;
                p.head(lerp(12f, -14f, up), 0, 0).body(lerp(27f, -15f, up), lerp(26f * side, 6f, up), 6f * side * low);
                p.rArm(lerp(-42f, -174f, up), lerp(side < 0 ? 38f : 0f, 4f, up), lerp(side > 0 ? 36f : 4f, 8f, up), 6, lerp(10f, 26f, up), 0.1f);
                p.lArm(lerp(26f, -26f, up), 2, 30, 10, 46, 0);
                p.rLeg(lerp(24f, 8f, up), 10, 8, lerp(42f, 14f, up)).lLeg(lerp(-34f, -10f, up), 7, 8, lerp(54f, 18f, up));
            }
            default -> { }
        }
        return p.ground(1);
    }

    /** Avance a jalones: {@code n} tirones que ganan terreno y aflojan un poquito. */
    private static float pulls(float u, int n) {
        float x = u * n, i = (float) Math.floor(x), q = x - i;
        float step = q < 0.45f ? smooth(q / 0.45f) : 1f - 0.12f * smooth((q - 0.45f) / 0.55f);
        return clamp01((i + step) / n);
    }

    /** Picar, colocar un bloque o atacar con un arma: el brazo sube, azota y regresa. */
    private static void swing(Pose p, float t, float power) {
        float q = 1f - t, f = 1f - q * q * q;
        float hit = sin(f * PI) * power, body = sin((float) Math.sqrt(t) * PI * 2f) * power;
        float in = sin(t * PI) * power;
        p.v[Pose.RAX] -= 68f * hit + 26f * in;
        p.v[Pose.RAY] += 16f * in;
        p.v[Pose.RAZ] -= 8f * in;
        p.v[Pose.RAB] = lerp(p.v[Pose.RAB], 16f, hit * 0.8f);
        p.v[Pose.RAL] = Math.max(p.v[Pose.RAL], 0.5f * in);
        p.v[Pose.BY] += 13f * body;
        p.v[Pose.BX] += 6f * in;
        p.v[Pose.LAX] -= 9f * body;
    }

    private static final float PI = (float) Math.PI;

    private static float sin(float x) { return (float) Math.sin(x); }
    private static float cos(float x) { return (float) Math.cos(x); }
}
