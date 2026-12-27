package com.telequinesis.anim;

import static com.telequinesis.anim.Ease.BACK;
import static com.telequinesis.anim.Ease.IN;
import static com.telequinesis.anim.Ease.LINEAR;
import static com.telequinesis.anim.Ease.OUT;
import static com.telequinesis.anim.Ease.SMOOTH;
import static com.telequinesis.anim.Ease.SNAP;

import java.util.EnumMap;
import java.util.Map;

/** Cuadros clave de cada movimiento. Tiempos en ticks (20 por segundo), ángulos en grados. */
public final class Clips {
    private static final Map<ClipId, Clip> ALL = new EnumMap<>(ClipId.class);

    private Clips() {}

    public static Clip get(ClipId id) {
        return ALL.get(id);
    }

    static {
        // Despertar: se encoge juntando energía, estalla hacia afuera y queda suspendido.
        ALL.put(ClipId.AWAKEN, new Clip(38, 4, 9)
                .key(0, LINEAR).head(0, 0, 0).body(4, 0, 0).arms(0, 0, 10, 20, 25, 0).rLeg(4, 5, 4, 8).lLeg(-5, 5, 4, 8).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(9, SMOOTH).head(26, 0, 0).body(36, 0, 0).arms(-62, 34, 4, 30, 104, 0).rLeg(-34, 8, 5, 66).lLeg(-46, 8, 5, 82).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(12, SMOOTH).head(28, 0, 0).body(38, 0, 0).arms(-64, 37, 3, 32, 108, 0).rLeg(-36, 8, 5, 69).lLeg(-48, 8, 5, 85).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(16, SNAP).head(-32, 0, 0).body(-24, 0, 0).arms(10, -26, 82, -32, 12, 0).rLeg(13, 5, 7, 14).lLeg(-9, 7, 8, 40).move(0, 9, 0).tilt(-7, 0, 0).ground(1)
                .key(27, SMOOTH).head(-24, 0, 0).body(-17, 0, 0).arms(4, -20, 66, -26, 20, 0).rLeg(9, 5, 6, 18).lLeg(-12, 7, 6, 42).move(0, 9.5f, 0).tilt(-4, 0, 0).ground(1)
                .key(38, SMOOTH).head(-3, 0, 0).body(-3, 0, 0).arms(-2, -6, 27, -14, 28, 0).rLeg(5, 5, 4, 16).lLeg(-12, 7, 5, 36).move(0, 3.4f, 0).tilt(0, 0, 0).ground(1)
                .done());

        ALL.put(ClipId.SLEEP, new Clip(18, 4, 8)
                .key(0, LINEAR).head(-4, 0, 0).body(-4, 0, 0).arms(-10, -4, 30, 0, 26, 0)
                .key(8, SMOOTH).head(17, 0, 0).body(13, 0, 0).arms(-4, 6, 14, 24, 34, 0)
                .key(18, SMOOTH).head(2, 0, 0).body(2, 0, 0).arms(2, 3, 9, 22, 18, 0)
                .done());

        // ---- golpes: cada uno carga con la cadera, revienta y regresa ----
        ALL.put(ClipId.PUNCH_RIGHT, new Clip(11, 1.2f, 4)
                .key(0, LINEAR).body(6, 16, 0).rArm(10, 6, 14, 26, 112, 0).lArm(-58, 14, 8, 30, 96, 0.4f).rLeg(10, 8, 5, 14).lLeg(-16, 5, 5, 22).ground(1)
                .key(2.2f, SMOOTH).head(2, 0, 0).body(4, 27, 0).rArm(24, 5, 17, 26, 124, 0).lArm(-66, 15, 7, 32, 100, 0.4f).rLeg(15, 8, 5, 20).lLeg(-19, 5, 5, 28).ground(1)
                .key(4.2f, SNAP).head(-2, 0, 0).body(13, -35, 0).rArm(-94, 2, 0, 0, 1, 1).lArm(14, 8, 14, 28, 112, 0).rLeg(28, 8, 5, 9).lLeg(-31, 5, 5, 40).ground(1)
                .key(6.2f, OUT).head(-1, 0, 0).body(12, -32, 0).rArm(-92, 2, 0, 0, 4, 1).lArm(12, 8, 14, 28, 108, 0).rLeg(26, 8, 5, 11).lLeg(-29, 5, 5, 38).ground(1)
                .key(11, SMOOTH).head(0, 0, 0).body(5, -4, 0).rArm(-42, 8, 9, 28, 78, 0.2f).lArm(-34, 10, 9, 28, 76, 0.2f).rLeg(9, 8, 5, 12).lLeg(-13, 5, 5, 18).ground(1)
                .done());

        ALL.put(ClipId.PUNCH_LEFT, new Clip(11, 1.2f, 4)
                .key(0, LINEAR).body(6, -14, 0).lArm(10, 6, 14, 26, 112, 0).rArm(-58, 14, 8, 30, 96, 0.4f).rLeg(12, 8, 5, 16).lLeg(-14, 5, 5, 20).ground(1)
                .key(2.2f, SMOOTH).head(2, 0, 0).body(4, -26, 0).lArm(24, 5, 17, 26, 124, 0).rArm(-66, 15, 7, 32, 100, 0.4f).rLeg(12, 8, 5, 16).lLeg(-14, 5, 5, 22).ground(1)
                .key(4.2f, SNAP).head(-2, 0, 0).body(13, 36, 0).lArm(-94, 2, 0, 0, 1, 1).rArm(14, 8, 14, 28, 112, 0).rLeg(29, 10, 5, 10).lLeg(-30, 5, 5, 41).ground(1)
                .key(6.2f, OUT).head(-1, 0, 0).body(12, 33, 0).lArm(-92, 2, 0, 0, 4, 1).rArm(12, 8, 14, 28, 108, 0).rLeg(27, 10, 5, 12).lLeg(-28, 5, 5, 39).ground(1)
                .key(11, SMOOTH).head(0, 0, 0).body(5, 4, 0).lArm(-42, 8, 9, 28, 78, 0.2f).rArm(-34, 10, 9, 28, 76, 0.2f).rLeg(9, 8, 5, 12).lLeg(-13, 5, 5, 18).ground(1)
                .done());

        ALL.put(ClipId.UPPERCUT, new Clip(14, 1.5f, 5)
                .key(0, LINEAR).body(14, 18, 0).rArm(20, 4, 14, 20, 88, 0).lArm(-50, 14, 8, 30, 98, 0.3f).rLeg(-16, 8, 5, 40).lLeg(-28, 5, 5, 48).move(0, 0, 0).ground(1)
                .key(3.5f, SMOOTH).head(8, 0, 0).body(26, 30, 6).rArm(30, 6, 15, 22, 80, 0).lArm(-56, 14, 8, 30, 100, 0.3f).rLeg(-34, 8, 5, 72).lLeg(-44, 5, 5, 78).move(0, 0, 0).ground(1)
                .key(6.2f, SNAP).head(-16, 0, 0).body(-15, -36, -4).rArm(-158, 10, 2, 18, 46, 0).lArm(22, 6, 18, 24, 74, 0).rLeg(20, 7, 5, 16).lLeg(-8, 5, 5, 28).move(0, 7, 0).ground(1)
                .key(8.6f, OUT).head(-18, 0, 0).body(-16, -36, -4).rArm(-166, 10, 2, 18, 38, 0).lArm(24, 6, 18, 24, 70, 0).rLeg(22, 7, 5, 18).lLeg(-10, 5, 5, 34).move(0, 8, 0).ground(1)
                .key(14, SMOOTH).head(0, 0, 0).body(5, 0, 0).rArm(-36, 8, 10, 28, 70, 0).lArm(-30, 10, 9, 28, 72, 0.2f).rLeg(9, 8, 5, 12).lLeg(-13, 5, 5, 18).move(0, 0, 0).ground(1)
                .done());

        // Patada frontal: rodilla al pecho y empuje.
        ALL.put(ClipId.KICK, new Clip(15, 1.5f, 5)
                .key(0, LINEAR).head(0, 0, 0).body(4, 6, 0).arms(-46, 12, 12, 28, 92, 0.2f).rLeg(14, 6, 4, 22).lLeg(-8, 6, 4, 14).tilt(0, 0, 0).ground(1)
                .key(3.6f, SMOOTH).head(4, 0, 0).body(12, 10, 0).arms(-52, 12, 16, 28, 100, 0.2f).rLeg(-92, 4, 3, 112).lLeg(4, 8, 4, 16).tilt(-2, 0, 0).ground(1)
                .key(6, SNAP).head(8, 0, 0).body(-16, -14, 0).rArm(26, 4, 26, 10, 50, 0).lArm(-38, 6, 34, 10, 56, 0).rLeg(-98, 3, 2, 3).lLeg(15, 10, 4, 13).tilt(-13, 0, 0).ground(1)
                .key(8.4f, OUT).head(7, 0, 0).body(-14, -12, 0).rArm(24, 4, 26, 10, 50, 0).lArm(-36, 6, 34, 10, 56, 0).rLeg(-94, 3, 2, 7).lLeg(14, 10, 4, 13).tilt(-12, 0, 0).ground(1)
                .key(11, SMOOTH).body(4, 0, 0).arms(-40, 10, 14, 26, 84, 0.2f).rLeg(-62, 4, 3, 84).lLeg(6, 8, 4, 14).tilt(-3, 0, 0).ground(1)
                .key(15, SMOOTH).head(0, 0, 0).body(4, 0, 0).arms(-24, 8, 11, 26, 60, 0.1f).rLeg(5, 6, 4, 8).lLeg(-7, 6, 4, 10).tilt(0, 0, 0).ground(1)
                .done());

        // ---- agarre ----
        ALL.put(ClipId.GRAB, new Clip(10, 1.2f, 6)
                .key(0, LINEAR).body(3, 8, 0).rArm(-24, 6, 14, 20, 70, 0.2f)
                .key(1.8f, SMOOTH).head(0, 0, 0).body(2, 17, 0).rArm(-18, 4, 18, 24, 92, 0.3f).lArm(10, 0, 18, 14, 30, 0)
                .key(4.2f, SNAP).head(1, 0, 0).body(11, -30, 0).rArm(-93, 2, 0, 0, 0, 1).lArm(28, -2, 28, 10, 42, 0)
                .key(10, SMOOTH).head(0, 0, 0).body(4, -19, 0).rArm(-91, 2, 1, 4, 8, 1).lArm(17, -4, 25, 12, 38, 0)
                .done());

        ALL.put(ClipId.RELEASE, new Clip(8, 1.5f, 5)
                .key(0, LINEAR).rArm(-90, 2, 1, 4, 8, 0.9f)
                .key(3, OUT).rArm(-70, -12, 14, -10, 14, 0.5f)
                .key(8, SMOOTH).rArm(-6, 2, 14, 22, 26, 0)
                .done());

        // ---- estacas: las jala del suelo ----
        ALL.put(ClipId.RIP, new Clip(24, 3, 8)
                .key(0, LINEAR).body(8, 0, 0).arms(-14, 2, 16, 10, 24, 0).rLeg(4, 8, 6, 12).lLeg(-12, 6, 6, 18).ground(1)
                .key(5, SMOOTH).head(10, 0, 0).body(31, 0, 0).arms(-34, -8, 22, -34, 22, 0).rLeg(-22, 10, 8, 52).lLeg(-38, 8, 8, 64).ground(1)
                .key(8, SMOOTH).head(9, 0, 0).body(33, 0, 0).arms(-36, -9, 23, -34, 30, 0).rLeg(-25, 10, 8, 57).lLeg(-41, 8, 8, 69).ground(1)
                .key(15, BACK).head(-13, 0, 0).body(-11, 0, 0).arms(-102, -30, 24, -42, 44, 0).rLeg(9, 8, 7, 7).lLeg(-9, 6, 7, 11).ground(1)
                .key(19, OUT).head(-11, 0, 0).body(-9, 0, 0).arms(-99, -29, 24, -40, 48, 0).rLeg(9, 8, 7, 8).lLeg(-9, 6, 7, 12).ground(1)
                .key(24, SMOOTH).head(0, 0, 0).body(0, 0, 0).arms(-14, -2, 20, 6, 32, 0).rLeg(5, 6, 5, 8).lLeg(-8, 6, 5, 10).ground(1)
                .done());

        // ---- aterrizaje fuerte: rodilla y puño al suelo ----
        ALL.put(ClipId.SLAM_LAND, new Clip(30, 1, 11)
                .key(0, LINEAR).head(4, 0, 0).body(50, -20, 0).rArm(-62, 10, 4, 0, 8, 0).lArm(48, -6, 44, 0, 20, 0).rLeg(-6, 10, 9, 104).lLeg(-86, 6, 8, 98).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(2, SNAP).head(16, 0, 0).body(65, -26, 0).rArm(-72, 12, 2, 0, 2, 0).lArm(68, -10, 58, 0, 14, 0).rLeg(-9, 12, 10, 118).lLeg(-98, 7, 9, 112).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(14, SMOOTH).head(9, 0, 0).body(61, -23, 0).rArm(-69, 11, 3, 0, 4, 0).lArm(58, -8, 50, 0, 20, 0).rLeg(-8, 12, 10, 114).lLeg(-95, 7, 9, 108).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(23, SMOOTH).head(0, 0, 0).body(22, -8, 0).rArm(-20, 6, 12, 20, 30, 0).lArm(12, 0, 20, 16, 30, 0).rLeg(4, 8, 6, 40).lLeg(-40, 6, 6, 52).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(30, SMOOTH).head(0, 0, 0).body(3, 0, 0).rArm(5, 4, 13, 26, 24, 0).lArm(1, 4, 13, 26, 28, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .done());

        ALL.put(ClipId.LAND, new Clip(15, 1, 8)
                .key(0, LINEAR).body(18, 0, 0).arms(-10, -4, 40, 0, 30, 0).rLeg(-34, 8, 6, 60).lLeg(-46, 6, 6, 74).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(2.4f, OUT).head(4, 0, 0).body(35, 0, 0).arms(24, -6, 46, 0, 24, 0).rLeg(-50, 9, 7, 90).lLeg(-62, 7, 7, 102).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .key(15, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(3, 4, 14, 24, 26, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).move(0, 0, 0).tilt(0, 0, 0).ground(1)
                .done());

        // ---- licuadora: junta las manos, comprime y suelta ----
        ALL.put(ClipId.VORTEX, new Clip(30, 3, 9)
                .key(0, LINEAR).body(3, 0, 0).arms(-46, -10, 26, 0, 40, 0.4f).rLeg(8, 8, 6, 14).lLeg(-14, 6, 6, 24).ground(1)
                .key(5, SMOOTH).head(2, 0, 0).body(-5, 0, 0).arms(-76, -30, 14, -10, 38, 0.7f).rLeg(12, 9, 7, 22).lLeg(-17, 6, 7, 30).ground(1)
                .key(13, SMOOTH).head(9, 0, 0).body(13, 0, 0).arms(-52, 29, 2, 30, 78, 0.6f).rLeg(10, 9, 7, 28).lLeg(-26, 6, 7, 44).ground(1)
                .key(16, SMOOTH).head(9, 0, 0).body(15, 0, 0).arms(-50, 32, 1, 32, 84, 0.6f).rLeg(9, 9, 7, 30).lLeg(-28, 6, 7, 47).ground(1)
                .key(18.6f, SNAP).head(-2, 0, 0).body(19, 0, 0).arms(-93, 7, 0, 0, 2, 1).rLeg(32, 9, 7, 9).lLeg(-38, 5, 7, 47).ground(1)
                .key(23, OUT).head(-2, 0, 0).body(17, 0, 0).arms(-91, 5, 1, 0, 6, 1).rLeg(31, 9, 7, 11).lLeg(-37, 5, 7, 46).ground(1)
                .key(30, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(-10, 4, 14, 22, 32, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).ground(1)
                .done());

        // ---- arranque del turbo ----
        ALL.put(ClipId.BOOST, new Clip(12, 1.5f, 6)
                .key(0, LINEAR).body(6, 0, 0).arms(-20, 8, 16, 20, 80, 0)
                .key(3, SMOOTH).head(6, 0, 0).body(20, 0, 0).arms(-34, 14, 12, 26, 110, 0)
                .key(5.4f, SNAP).head(-8, 0, 0).body(-16, 0, 0).arms(36, -4, 24, 0, 4, 0)
                .key(12, SMOOTH).head(-3, 0, 0).body(-9, 0, 0).arms(20, 6, 12, 8, 9, 0)
                .done());

        // ---- finales de cada esfuerzo: siguen justo donde se quedó la postura ----
        ALL.put(ClipId.THROW_END, new Clip(15, 0.6f, 6)
                .key(0, LINEAR).head(-8, 0, 0).body(-24, 32, -5).rArm(-168, -22, 14, 6, 58, 0.1f).lArm(-138, 8, 14, 10, 48, 0.2f).rLeg(24, 10, 6, 36).lLeg(-14, 5, 6, 14).ground(1)
                .key(3.2f, SNAP).head(8, 0, 0).body(30, -34, 5).rArm(-78, 14, -2, 0, 3, 0.9f).lArm(-66, 6, 8, 6, 10, 0.7f).rLeg(36, 8, 5, 14).lLeg(-42, 5, 5, 50).ground(1)
                .key(6.5f, OUT).head(6, 0, 0).body(36, -42, 6).rArm(-44, 34, -4, 14, 12, 0.4f).lArm(-34, 12, 10, 10, 22, 0.3f).rLeg(38, 8, 5, 18).lLeg(-43, 5, 5, 52).ground(1)
                .key(15, SMOOTH).head(0, 0, 0).body(4, -6, 0).rArm(-10, 8, 11, 26, 34, 0).lArm(4, 4, 13, 26, 30, 0).rLeg(8, 8, 5, 10).lLeg(-11, 5, 5, 14).ground(1)
                .done());

        ALL.put(ClipId.TEAR_END, new Clip(20, 0.5f, 9)
                .key(0, LINEAR).head(10, 0, 0).body(-8, 0, 0).arms(-80, -30, 8, -12, 46, 0.8f).rLeg(20, 10, 10, 24).lLeg(-24, 8, 10, 34).ground(1)
                .key(2.4f, SNAP).head(-14, 0, 0).body(-20, 0, 0).arms(-70, -84, 16, -20, 4, 0.4f).rLeg(22, 10, 11, 20).lLeg(-26, 8, 11, 34).ground(1)
                .key(8, OUT).head(-12, 0, 0).body(-17, 0, 0).arms(-58, -78, 26, -20, 12, 0.2f).rLeg(20, 10, 10, 20).lLeg(-24, 8, 10, 32).ground(1)
                .key(20, SMOOTH).head(2, 0, 0).body(3, 0, 0).arms(2, 0, 17, 16, 30, 0).rLeg(8, 8, 7, 10).lLeg(-11, 6, 7, 14).ground(1)
                .done());

        ALL.put(ClipId.HEAD_END, new Clip(13, 0.5f, 6)
                .key(0, LINEAR).head(6, 0, -3).body(4, -14, 0).rArm(-92, 4, 1, 12, 24, 1).lArm(-95, -34, 5, 8, 120, 0)
                .key(1.8f, SNAP).head(-7, 0, 2).body(-7, 10, 0).rArm(-66, 6, 10, 44, 84, 0.6f).lArm(-88, -34, 8, 8, 116, 0)
                .key(5.5f, OUT).head(-5, 0, 2).body(-5, 8, 0).rArm(-60, 6, 11, 44, 88, 0.5f).lArm(-80, -30, 9, 8, 110, 0)
                .key(13, SMOOTH).head(0, 0, 0).body(3, 0, 0).rArm(-4, 4, 14, 26, 32, 0).lArm(0, 4, 13, 26, 30, 0)
                .done());

        ALL.put(ClipId.CRUSH_END, new Clip(15, 0.5f, 7)
                .key(0, LINEAR).head(10, 0, 0).body(16, 0, 0).arms(-80, 22, 2, 22, 34, 0.8f)
                .key(2, SNAP).head(13, 0, 0).body(24, 0, 0).arms(-62, 30, 0, 44, 66, 0.5f)
                .key(6, OUT).head(10, 0, 0).body(20, 6, 0).arms(-56, 29, 0, 46, 72, 0.4f)
                .key(15, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(-2, 4, 14, 26, 32, 0)
                .done());

        // El corazón: estira la mano, jala, lo mira y lo aprieta.
        ALL.put(ClipId.HEART, new Clip(38, 1.2f, 8)
                .key(0, LINEAR).head(0, 0, 0).body(3, 10, 0).rArm(-30, 4, 14, 0, 70, 0.3f).lArm(8, 2, 18, 16, 34, 0).rLeg(10, 8, 6, 14).lLeg(-14, 6, 6, 20).ground(1)
                .key(4, SNAP).head(4, 0, 0).body(13, -32, 0).rArm(-93, 2, 0, -46, 6, 1).lArm(30, -2, 26, 10, 44, 0).rLeg(24, 8, 6, 14).lLeg(-30, 6, 6, 38).ground(1)
                .key(11, SMOOTH).head(7, 0, 0).body(9, -27, 0).rArm(-91, 4, 1, -52, 22, 1).lArm(26, -2, 26, 10, 50, 0).rLeg(22, 8, 6, 16).lLeg(-28, 6, 6, 38).ground(1)
                .key(14, SNAP).head(-6, 0, 0).body(-14, 26, 0).rArm(-34, 12, 10, -20, 118, 0.4f).lArm(-26, 0, 28, 10, 40, 0).rLeg(6, 8, 6, 34).lLeg(-20, 6, 6, 18).ground(1)
                .key(20, SMOOTH).head(16, -8, 0).body(4, 6, 0).rArm(-58, 24, 2, -60, 92, 0.2f).lArm(4, 2, 18, 16, 30, 0).rLeg(8, 8, 6, 12).lLeg(-12, 6, 6, 16).ground(1)
                .key(27, SMOOTH).head(17, -8, 0).body(5, 6, 0).rArm(-60, 25, 2, -60, 94, 0.2f).lArm(4, 2, 18, 16, 30, 0).rLeg(8, 8, 6, 12).lLeg(-12, 6, 6, 16).ground(1)
                .key(29, SNAP).head(12, -6, 0).body(10, 4, 0).rArm(-54, 26, 0, -30, 104, 0.2f).lArm(8, 2, 22, 16, 38, 0).rLeg(8, 8, 6, 16).lLeg(-12, 6, 6, 20).ground(1)
                .key(38, SMOOTH).head(0, 0, 0).body(3, 0, 0).rArm(4, 4, 13, 26, 26, 0).lArm(1, 4, 13, 26, 28, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).ground(1)
                .done());

        // Onda: se encoge y revienta hacia todos lados.
        ALL.put(ClipId.WAVE, new Clip(26, 1.5f, 9)
                .key(0, LINEAR).head(0, 0, 0).body(4, 0, 0).arms(-30, 14, 10, 22, 70, 0).rLeg(4, 8, 7, 12).lLeg(-10, 6, 7, 18).move(0, 0, 0).ground(1)
                .key(5.5f, SMOOTH).head(24, 0, 0).body(40, 0, 0).arms(-66, 40, 3, 34, 112, 0).rLeg(-34, 10, 9, 72).lLeg(-46, 8, 9, 86).move(0, 0, 0).ground(1)
                .key(7.2f, SMOOTH).head(26, 0, 0).body(42, 0, 0).arms(-67, 42, 3, 34, 115, 0).rLeg(-36, 10, 9, 75).lLeg(-48, 8, 9, 89).move(0, 0, 0).ground(1)
                .key(9.4f, SNAP).head(-26, 0, 0).body(-26, 0, 0).arms(-10, -34, 88, -34, 6, 0).rLeg(12, 10, 13, 12).lLeg(-14, 9, 13, 22).move(0, 2, 0).ground(1)
                .key(16, OUT).head(-22, 0, 0).body(-22, 0, 0).arms(-8, -30, 80, -32, 12, 0).rLeg(11, 10, 12, 13).lLeg(-13, 9, 12, 22).move(0, 1, 0).ground(1)
                .key(26, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(3, 4, 14, 24, 28, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).move(0, 0, 0).ground(1)
                .done());

        // Tajo de ida y tajo de regreso, con todo el torso.
        ALL.put(ClipId.SLASH_RIGHT, new Clip(14, 1, 6)
                .key(0, LINEAR).head(0, 0, 0).body(4, 26, 0).rArm(-62, -24, 34, 0, 60, 0.3f).lArm(-20, 6, 18, 16, 50, 0).rLeg(12, 8, 6, 16).lLeg(-14, 5, 6, 18).ground(1)
                .key(2.4f, SMOOTH).head(0, 0, 0).body(2, 44, 0).rArm(-86, -66, 18, -18, 46, 0.3f).lArm(-34, 10, 14, 18, 62, 0).rLeg(16, 8, 6, 26).lLeg(-10, 5, 6, 14).ground(1)
                .key(5, SNAP).head(0, 0, 0).body(14, -46, 0).rArm(-88, 54, 0, 14, 6, 0.5f).lArm(32, -4, 30, 10, 40, 0).rLeg(26, 8, 6, 12).lLeg(-32, 5, 6, 42).ground(1)
                .key(8, OUT).head(0, 0, 0).body(14, -50, 0).rArm(-80, 62, 0, 18, 18, 0.4f).lArm(34, -4, 30, 10, 42, 0).rLeg(26, 8, 6, 14).lLeg(-32, 5, 6, 42).ground(1)
                .key(14, SMOOTH).head(0, 0, 0).body(4, -6, 0).rArm(-20, 14, 10, 26, 44, 0).lArm(3, 4, 14, 26, 30, 0).rLeg(8, 8, 5, 10).lLeg(-11, 5, 5, 14).ground(1)
                .done());

        ALL.put(ClipId.SLASH_LEFT, new Clip(14, 1, 6)
                .key(0, LINEAR).head(0, 0, 0).body(6, -30, 0).rArm(-78, 50, 0, 20, 50, 0.3f).lArm(10, 0, 22, 14, 40, 0).rLeg(20, 8, 6, 14).lLeg(-24, 5, 6, 30).ground(1)
                .key(2.4f, SMOOTH).head(0, 0, 0).body(6, -46, 0).rArm(-84, 66, 0, 30, 66, 0.3f).lArm(20, -2, 26, 12, 44, 0).rLeg(22, 8, 6, 14).lLeg(-28, 5, 6, 38).ground(1)
                .key(5, SNAP).head(0, 0, 0).body(6, 40, 0).rArm(-88, -58, 12, -20, 4, 0.5f).lArm(-20, 10, 16, 18, 60, 0).rLeg(4, 8, 6, 26).lLeg(-16, 5, 6, 14).ground(1)
                .key(8, OUT).head(0, 0, 0).body(5, 44, 0).rArm(-80, -64, 18, -20, 12, 0.4f).lArm(-18, 10, 16, 18, 58, 0).rLeg(4, 8, 6, 26).lLeg(-16, 5, 6, 14).ground(1)
                .key(14, SMOOTH).head(0, 0, 0).body(4, 6, 0).rArm(-12, 0, 18, 20, 36, 0).lArm(3, 4, 14, 26, 30, 0).rLeg(8, 8, 5, 10).lLeg(-11, 5, 5, 14).ground(1)
                .done());

        // Despegue: se agacha un instante y sale disparado con los brazos atrás.
        ALL.put(ClipId.TAKEOFF, new Clip(18, 0.8f, 8)
                .key(0, LINEAR).head(8, 0, 0).body(28, 0, 0).arms(34, -6, 26, 0, 24, 0).rLeg(-30, 6, 5, 70).lLeg(-42, 6, 5, 84)
                .key(3.4f, SNAP).head(-26, 0, 0).body(-14, 0, 0).arms(24, -2, 15, 0, 3, 0).rLeg(5, 2, 2, 4).lLeg(-4, 2, 2, 10)
                .key(10, OUT).head(-18, 0, 0).body(-10, 0, 0).arms(20, -2, 14, 0, 5, 0).rLeg(5, 2, 2, 5).lLeg(-4, 2, 2, 14)
                .key(18, SMOOTH).head(0, 0, 0).body(-3, 0, 0).arms(6, 0, 24, -10, 16, 0).rLeg(5, 3, 3, 12).lLeg(-9, 4, 3, 30)
                .done());

        // ================================================================== magnetismo

        // Cambia de apartado: las palmas llaman al metal de los dos lados y se cierran en puño.
        ALL.put(ClipId.ATTRACT, new Clip(24, 2.5f, 9)
                .key(0, LINEAR).head(0, 0, 0).body(2, 0, 0).arms(-8, 0, 20, 0, 30, 0).rLeg(6, 7, 5, 8).lLeg(-9, 6, 5, 12).ground(1)
                .key(5, SMOOTH).head(-8, 0, 0).body(-9, 0, 0).arms(-34, -46, 44, -50, 14, 0).rLeg(9, 8, 6, 8).lLeg(-11, 6, 6, 14).ground(1)
                .key(9, SNAP).head(5, 0, 0).body(9, 0, 0).arms(-58, 22, 8, 34, 104, 0.2f).rLeg(12, 8, 6, 18).lLeg(-16, 6, 6, 26).ground(1)
                .key(14, OUT).head(4, 0, 0).body(7, 0, 0).arms(-55, 21, 9, 32, 108, 0.2f).rLeg(11, 8, 6, 17).lLeg(-15, 6, 6, 25).ground(1)
                .key(24, SMOOTH).head(-3, 0, 0).body(-2, 0, 0).arms(-27, -8, 26, -46, 44, 0.1f).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).ground(1)
                .done());

        // Aventar una cuchilla: la muñeca hace todo, primero una mano y luego la otra.
        ALL.put(ClipId.FLICK_RIGHT, new Clip(11, 0.7f, 5)
                .key(0, LINEAR).body(2, 14, 0).rArm(-74, -22, 14, -20, 98, 0.5f)
                .key(1.9f, SNAP).head(1, 0, 0).body(8, -24, 0).rArm(-94, 8, 0, 20, 3, 1).lArm(-34, 2, 24, -20, 66, 0.2f)
                .key(4.5f, OUT).body(7, -21, 0).rArm(-88, 14, 1, 34, 14, 0.9f).lArm(-34, 2, 24, -20, 66, 0.2f)
                .key(11, SMOOTH).head(0, 0, 0).body(2, 0, 0).rArm(-56, 6, 13, -24, 62, 0.4f).lArm(-56, 4, 13, -24, 62, 0.4f)
                .done());

        ALL.put(ClipId.FLICK_LEFT, new Clip(11, 0.7f, 5)
                .key(0, LINEAR).body(2, -14, 0).lArm(-74, -22, 14, -20, 98, 0.5f)
                .key(1.9f, SNAP).head(1, 0, 0).body(8, 24, 0).lArm(-94, 8, 0, 20, 3, 1).rArm(-34, 2, 24, -20, 66, 0.2f)
                .key(4.5f, OUT).body(7, 21, 0).lArm(-88, 14, 1, 34, 14, 0.9f).rArm(-34, 2, 24, -20, 66, 0.2f)
                .key(11, SMOOTH).head(0, 0, 0).body(2, 0, 0).lArm(-56, 6, 13, -24, 62, 0.4f).rArm(-56, 4, 13, -24, 62, 0.4f)
                .done());

        // El pico gigante: se echa hacia atrás con todo el cuerpo y lo suelta como jabalina.
        ALL.put(ClipId.SPEAR, new Clip(24, 1.5f, 9)
                .key(0, LINEAR).head(0, 0, 0).body(-3, -10, 0).rArm(-158, 4, 10, -12, 24, 0.2f).lArm(-40, -8, 30, -20, 40, 0.3f).rLeg(13, 9, 7, 16).lLeg(-19, 7, 7, 27).ground(1)
                .key(4.5f, SMOOTH).head(-4, 0, 0).body(-22, 34, -6).rArm(-150, -34, 24, -20, 68, 0.1f).lArm(-92, 6, 8, 0, 8, 0.8f).rLeg(28, 10, 7, 40).lLeg(-16, 6, 7, 8).ground(1)
                .key(7.6f, SNAP).head(8, 0, 0).body(30, -40, 6).rArm(-84, 10, -2, 10, 1, 1).lArm(34, -4, 34, 10, 40, 0).rLeg(36, 8, 6, 12).lLeg(-46, 5, 6, 54).ground(1)
                .key(12, OUT).head(6, 0, 0).body(36, -46, 6).rArm(-50, 30, -4, 24, 10, 0.5f).lArm(38, -4, 32, 10, 42, 0).rLeg(38, 8, 6, 16).lLeg(-47, 5, 6, 56).ground(1)
                .key(24, SMOOTH).head(0, 0, 0).body(2, 0, 0).rArm(-24, -4, 22, -30, 44, 0.1f).lArm(-20, -6, 24, -34, 40, 0.1f).rLeg(6, 7, 5, 8).lLeg(-9, 6, 5, 12).ground(1)
                .done());

        // El escudo sale de cruzar los brazos y abrirlos de golpe.
        ALL.put(ClipId.SHIELD_ON, new Clip(22, 1.5f, 9)
                .key(0, LINEAR).head(0, 0, 0).body(3, 0, 0).arms(-30, 6, 16, 0, 50, 0.2f).rLeg(6, 7, 6, 10).lLeg(-9, 6, 6, 14).ground(1)
                .key(4.6f, SMOOTH).head(10, 0, 0).body(17, 0, 0).arms(-84, 40, 4, 30, 82, 0.2f).rLeg(-12, 9, 8, 40).lLeg(-24, 7, 8, 50).ground(1)
                .key(7.6f, SNAP).head(-6, 0, 0).body(-11, 0, 0).arms(-74, -58, 20, -30, 6, 0.3f).rLeg(15, 10, 11, 10).lLeg(-18, 8, 11, 22).ground(1)
                .key(13, OUT).head(-5, 0, 0).body(-9, 0, 0).arms(-70, -54, 22, -30, 12, 0.3f).rLeg(14, 10, 10, 11).lLeg(-17, 8, 10, 22).ground(1)
                .key(22, SMOOTH).head(-2, 0, 0).body(-1, 0, 0).rArm(-30, -8, 25, -46, 46, 0.1f).lArm(-62, 14, 9, 30, 64, 0.3f).rLeg(5, 6, 5, 7).lLeg(-8, 6, 5, 9).ground(1)
                .done());

        ALL.put(ClipId.SHIELD_OFF, new Clip(14, 1.5f, 7)
                .key(0, LINEAR).arms(-66, 0, 16, 10, 50, 0.3f)
                .key(4, SNAP).head(4, 0, 0).body(6, 0, 0).arms(-18, -14, 30, -40, 12, 0)
                .key(14, SMOOTH).head(0, 0, 0).body(0, 0, 0).arms(-24, -8, 25, -46, 42, 0.1f)
                .done());

        // Lluvia: se agacha, arranca el metal del suelo, lo sube y se queda aguantándolo arriba.
        ALL.put(ClipId.RAIN_UP, new Clip(52, 2, 6)
                .key(0, LINEAR).head(2, 0, 0).body(6, 0, 0).arms(-14, 0, 18, -40, 26, 0).rLeg(4, 9, 7, 12).lLeg(-10, 7, 7, 18).ground(1)
                .key(5.5f, SMOOTH).head(16, 0, 0).body(38, 0, 0).arms(-22, -10, 30, -60, 12, 0).rLeg(-36, 11, 10, 74).lLeg(-48, 9, 10, 88).ground(1)
                .key(7, SMOOTH).head(17, 0, 0).body(40, 0, 0).arms(-24, -10, 31, -60, 16, 0).rLeg(-38, 11, 10, 77).lLeg(-50, 9, 10, 91).ground(1)
                .key(14, BACK).head(-24, 0, 0).body(-16, 0, 0).arms(-160, 0, -22, -40, 6, 0).rLeg(11, 9, 9, 8).lLeg(-12, 7, 9, 14).ground(1)
                .key(24, SMOOTH).head(-26, 0, 0).body(-18, 0, 0).arms(-166, 0, -30, -40, 4, 0).rLeg(12, 9, 9, 9).lLeg(-13, 7, 9, 15).ground(1)
                .key(34, SMOOTH).head(-23, 0, 0).body(-15, 2, 0).arms(-160, 0, -20, -20, 10, 0).rLeg(11, 9, 9, 9).lLeg(-12, 7, 9, 15).ground(1)
                .key(43, SMOOTH).head(-26, 0, 0).body(-21, 0, 0).arms(-176, 0, -26, 0, 20, 0).rLeg(13, 9, 9, 11).lLeg(-13, 7, 9, 13).ground(1)
                .key(52, SMOOTH).head(-10, 0, 0).body(-8, 0, 0).arms(-120, -10, 20, -10, 30, 0).rLeg(8, 8, 7, 9).lLeg(-10, 6, 7, 13).ground(1)
                .done());

        ALL.put(ClipId.RAIN_DOWN, new Clip(26, 0.6f, 10)
                .key(0, LINEAR).head(-24, 0, 0).body(-21, 0, 0).arms(-176, 0, -26, 0, 20, 0).rLeg(13, 9, 9, 11).lLeg(-13, 7, 9, 13).ground(1)
                .key(3.6f, SNAP).head(14, 0, 0).body(40, 0, 0).arms(-38, -6, 16, 20, 4, 0).rLeg(-28, 11, 10, 66).lLeg(-42, 9, 10, 82).ground(1)
                .key(12, OUT).head(10, 0, 0).body(36, 0, 0).arms(-34, -8, 19, 16, 10, 0).rLeg(-25, 11, 10, 61).lLeg(-39, 9, 10, 77).ground(1)
                .key(26, SMOOTH).head(0, 0, 0).body(2, 0, 0).arms(-20, -6, 23, -34, 38, 0.1f).rLeg(5, 6, 5, 7).lLeg(-8, 6, 5, 9).ground(1)
                .done());

        // Prisión: la mano sube los barrotes y se cierra en garra.
        ALL.put(ClipId.CAGE, new Clip(20, 1.5f, 8)
                .key(0, LINEAR).head(0, 0, 0).body(4, 6, 0).rArm(-16, 4, 18, -50, 40, 0.2f).lArm(-10, 0, 22, 0, 34, 0).rLeg(10, 8, 6, 14).lLeg(-13, 6, 6, 20).ground(1)
                .key(2.6f, SMOOTH).head(4, 0, 0).body(13, 14, 0).rArm(-26, 0, 24, -64, 20, 0.4f).lArm(-20, 0, 26, 0, 44, 0).rLeg(4, 8, 6, 26).lLeg(-20, 6, 6, 34).ground(1)
                .key(6.6f, SNAP).head(0, 0, 0).body(3, -28, 0).rArm(-96, 4, 1, 40, 22, 1).lArm(22, -4, 30, 0, 44, 0).rLeg(24, 8, 6, 12).lLeg(-28, 6, 6, 36).ground(1)
                .key(11, OUT).head(1, 0, 0).body(4, -25, 0).rArm(-90, 6, 2, 62, 40, 0.9f).lArm(20, -4, 29, 0, 44, 0).rLeg(22, 8, 6, 13).lLeg(-26, 6, 6, 35).ground(1)
                .key(20, SMOOTH).head(0, 0, 0).body(1, 0, 0).rArm(-28, -6, 24, -44, 46, 0.1f).lArm(-22, -8, 26, -44, 42, 0.1f).rLeg(5, 6, 5, 7).lLeg(-8, 6, 5, 9).ground(1)
                .done());

        // Jala el metal hacia él: mano abierta, y de regreso ya trae la cuchilla.
        ALL.put(ClipId.YANK, new Clip(16, 1.2f, 7)
                .key(0, LINEAR).body(3, 6, 0).rArm(-40, 4, 14, -10, 60, 0.4f).lArm(-14, 0, 22, 0, 34, 0)
                .key(2.4f, SNAP).head(1, 0, 0).body(12, -30, 0).rArm(-94, 2, 0, -46, 0, 1).lArm(26, -4, 28, 10, 40, 0)
                .key(3.8f, SMOOTH).head(2, 0, 0).body(11, -28, 0).rArm(-92, 2, 0, -56, 6, 1).lArm(25, -4, 28, 10, 42, 0)
                .key(6, SNAP).head(-3, 0, 0).body(-9, 30, 0).rArm(-38, -14, 16, -20, 116, 0.4f).lArm(-34, 6, 18, 0, 44, 0.2f)
                .key(16, SMOOTH).head(0, 0, 0).body(1, 2, 0).rArm(-34, -4, 22, -40, 54, 0.2f).lArm(-24, -8, 25, -44, 42, 0.1f)
                .done());

        // El pedazo de piso: lo trae arriba, lo lleva atrás y lo avienta con los dos brazos.
        ALL.put(ClipId.HEAVE, new Clip(26, 1.5f, 10)
                .key(0, LINEAR).head(-14, 0, 0).body(-9, 0, 0).arms(-160, 0, -19, -12, 9, 0.15f).rLeg(13, 9, 7, 16).lLeg(-19, 7, 7, 27).move(0, 0, 0).ground(1)
                .key(5, SMOOTH).head(-20, 0, 0).body(-27, 0, 0).arms(-186, 0, -14, -12, 44, 0).rLeg(26, 9, 8, 44).lLeg(-8, 7, 8, 12).move(0, 0, 0).ground(1)
                .key(8.6f, SNAP).head(6, 0, 0).body(34, 0, 0).arms(-84, 4, 4, 0, 2, 0.7f).rLeg(34, 9, 7, 12).lLeg(-46, 6, 7, 58).move(0, 1, 0).ground(1)
                .key(14, OUT).head(5, 0, 0).body(37, 0, 0).arms(-58, 2, 8, 0, 10, 0.4f).rLeg(35, 9, 7, 16).lLeg(-47, 6, 7, 60).move(0, 0, 0).ground(1)
                .key(26, SMOOTH).head(0, 0, 0).body(2, 0, 0).arms(-22, -6, 23, -34, 40, 0.1f).rLeg(6, 7, 5, 8).lLeg(-9, 6, 5, 11).move(0, 0, 0).ground(1)
                .done());

        // El meteoro: baja los brazos como quien tira una montaña.
        ALL.put(ClipId.METEOR_THROW, new Clip(34, 2, 12)
                .key(0, LINEAR).head(-20, 0, 0).body(-10, 0, 0).arms(-160, 0, -19, -20, 9, 0).rLeg(15, 11, 10, 17).lLeg(-20, 8, 10, 29).ground(1)
                .key(6.5f, SMOOTH).head(-28, 0, 0).body(-28, 0, 0).arms(-194, 0, -20, -20, 32, 0).rLeg(24, 11, 11, 42).lLeg(-10, 8, 11, 14).ground(1)
                .key(10, SNAP).head(6, 0, 0).body(36, 0, 0).arms(-88, 6, 3, 10, 0, 0.6f).rLeg(30, 10, 9, 14).lLeg(-48, 7, 9, 62).ground(1)
                .key(20, OUT).head(3, 0, 0).body(39, 0, 0).arms(-74, 4, 6, 10, 6, 0.5f).rLeg(31, 10, 9, 18).lLeg(-50, 7, 9, 65).ground(1)
                .key(34, SMOOTH).head(0, 0, 0).body(2, 0, 0).arms(-22, -6, 23, -34, 40, 0.1f).rLeg(6, 7, 5, 8).lLeg(-9, 6, 5, 11).ground(1)
                .done());

        // El muro: lo levanta desde el suelo con las dos palmas.
        ALL.put(ClipId.WALL, new Clip(24, 1.5f, 9)
                .key(0, LINEAR).head(2, 0, 0).body(8, 0, 0).arms(-20, 2, 16, -40, 24, 0.1f).rLeg(4, 8, 6, 14).lLeg(-12, 6, 6, 20).ground(1)
                .key(4.4f, SMOOTH).head(10, 0, 0).body(33, 0, 0).arms(-46, 4, 10, -64, 6, 0.1f).rLeg(-24, 10, 8, 58).lLeg(-40, 8, 8, 74).ground(1)
                .key(8.6f, SNAP).head(-8, 0, 0).body(-9, 0, 0).arms(-108, -4, 8, -70, 24, 0.3f).rLeg(16, 8, 7, 10).lLeg(-18, 6, 7, 24).ground(1)
                .key(14, OUT).head(-6, 0, 0).body(-7, 0, 0).arms(-104, -4, 9, -66, 28, 0.3f).rLeg(15, 8, 7, 11).lLeg(-17, 6, 7, 23).ground(1)
                .key(24, SMOOTH).head(0, 0, 0).body(1, 0, 0).arms(-24, -7, 24, -44, 42, 0.1f).rLeg(5, 6, 5, 7).lLeg(-8, 6, 5, 9).ground(1)
                .done());

        ALL.put(ClipId.WALL_DOWN, new Clip(16, 1.2f, 8)
                .key(0, LINEAR).body(-2, 0, 0).arms(-96, 0, 8, 20, 40, 0.3f)
                .key(4, SNAP).head(8, 0, 0).body(17, 0, 0).arms(-34, 0, 14, 40, 8, 0.1f)
                .key(16, SMOOTH).head(0, 0, 0).body(1, 0, 0).arms(-24, -7, 24, -40, 42, 0.1f)
                .done());

        // Sepultar: con las palmas lo termina de meter al suelo.
        ALL.put(ClipId.BURY_END, new Clip(24, 0.5f, 10)
                .key(0, LINEAR).head(14, 0, 0).body(34, 0, 0).arms(-52, 15, 3, 34, 40, 0.7f).rLeg(-14, 10, 9, 58).lLeg(-40, 8, 9, 72).ground(1)
                .key(3, SNAP).head(18, 0, 0).body(50, 0, 0).arms(-40, 6, 8, 50, 2, 0.3f).rLeg(-32, 11, 10, 78).lLeg(-56, 9, 10, 94).ground(1)
                .key(12, OUT).head(16, 0, 0).body(47, 0, 0).arms(-37, 5, 9, 50, 5, 0.3f).rLeg(-30, 11, 10, 75).lLeg(-54, 9, 10, 91).ground(1)
                .key(24, SMOOTH).head(0, 0, 0).body(2, 0, 0).arms(-22, -7, 24, -40, 42, 0.1f).rLeg(5, 6, 5, 7).lLeg(-8, 6, 5, 9).ground(1)
                .done());
    }
}
