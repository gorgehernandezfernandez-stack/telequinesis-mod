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

        ALL.put(ClipId.THROW, new Clip(15, 1.2f, 6)
                .key(0, LINEAR).body(3, -14, 0).rArm(-90, 2, 1, 4, 10, 0.9f).lArm(14, 0, 24, 12, 40, 0).rLeg(12, 8, 5, 12).lLeg(-16, 5, 5, 22).ground(1)
                .key(3.6f, SMOOTH).head(-4, 0, 0).body(-11, 40, -5).rArm(-150, -26, 24, 6, 74, 0.1f).lArm(-68, 6, 16, 10, 20, 0.5f).rLeg(20, 10, 6, 34).lLeg(-10, 5, 6, 12).ground(1)
                .key(6.4f, SNAP).head(4, 0, 0).body(21, -39, 5).rArm(-84, 12, -2, 0, 3, 0.9f).lArm(36, 4, 24, 14, 54, 0).rLeg(34, 8, 5, 14).lLeg(-38, 5, 5, 46).ground(1)
                .key(9, OUT).head(4, 0, 0).body(26, -46, 6).rArm(-52, 32, -4, 14, 12, 0.4f).lArm(40, 4, 24, 14, 56, 0).rLeg(36, 8, 5, 18).lLeg(-39, 5, 5, 48).ground(1)
                .key(15, SMOOTH).head(0, 0, 0).body(4, -6, 0).rArm(-10, 8, 11, 26, 34, 0).lArm(4, 4, 13, 26, 30, 0).rLeg(8, 8, 5, 10).lLeg(-11, 5, 5, 14).ground(1)
                .done());

        ALL.put(ClipId.RELEASE, new Clip(8, 1.5f, 5)
                .key(0, LINEAR).rArm(-90, 2, 1, 4, 8, 0.9f)
                .key(3, OUT).rArm(-70, -12, 14, -10, 14, 0.5f)
                .key(8, SMOOTH).rArm(-6, 2, 14, 22, 26, 0)
                .done());

        // ---- empuje / atracción ----
        ALL.put(ClipId.PUSH, new Clip(18, 1.5f, 7)
                .key(0, LINEAR).head(0, 0, 0).body(2, 0, 0).arms(-34, 14, 10, 20, 88, 0.3f).rLeg(6, 8, 5, 12).lLeg(-8, 5, 5, 14).ground(1)
                .key(4.4f, SMOOTH).head(-3, 0, 0).body(-13, 0, 0).arms(-22, 12, 19, 18, 126, 0.3f).rLeg(17, 9, 6, 38).lLeg(-9, 5, 6, 14).move(0, 0, 1.5f).ground(1)
                .key(6.6f, SNAP).head(3, 0, 0).body(23, 0, 0).arms(-91, 5, 1, 0, 1, 1).rLeg(36, 9, 6, 9).lLeg(-43, 5, 6, 53).move(0, 0, -2.5f).ground(1)
                .key(11, OUT).head(3, 0, 0).body(21, 0, 0).arms(-90, 3, 2, 0, 5, 1).rLeg(35, 9, 6, 11).lLeg(-41, 5, 6, 51).move(0, 0, -2.2f).ground(1)
                .key(18, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(-8, 5, 13, 24, 34, 0).rLeg(6, 8, 5, 8).lLeg(-8, 5, 5, 10).move(0, 0, 0).ground(1)
                .done());

        ALL.put(ClipId.PULL, new Clip(18, 1.5f, 7)
                .key(0, LINEAR).body(4, 0, 0).rArm(-60, 4, 8, 10, 40, 0.6f).lArm(-60, 4, 8, 10, 40, 0.6f).rLeg(8, 8, 5, 10).lLeg(-10, 5, 5, 16).ground(1)
                .key(3.8f, SNAP).head(1, 0, 0).body(19, 0, 0).arms(-92, -9, 4, -10, 2, 1).rLeg(27, 9, 6, 10).lLeg(-33, 5, 6, 42).move(0, 0, -1.5f).ground(1)
                .key(7, SMOOTH).head(1, 0, 0).body(20, 0, 0).arms(-91, -5, 4, 10, 8, 1).rLeg(27, 9, 6, 11).lLeg(-33, 5, 6, 43).move(0, 0, -1.6f).ground(1)
                .key(10, BACK).head(-6, 0, 0).body(-17, 0, 0).arms(26, 8, 20, 30, 118, 0).rLeg(-4, 9, 6, 38).lLeg(-19, 5, 6, 16).move(0, 0, 2).ground(1)
                .key(18, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(4, 5, 13, 24, 34, 0).rLeg(6, 8, 5, 8).lLeg(-8, 5, 5, 10).move(0, 0, 0).ground(1)
                .done());

        // ---- escudo ----
        ALL.put(ClipId.SHIELD_UP, new Clip(12, 1.5f, 6)
                .key(0, LINEAR).body(6, 0, 0).arms(-40, 24, 6, 30, 96, 0.3f)
                .key(3.4f, SMOOTH).head(6, 0, 0).body(17, 0, 0).arms(-68, 42, 2, 26, 108, 0.5f)
                .key(6.4f, SNAP).head(0, 0, 0).body(5, 0, 0).arms(-85, -34, 10, 8, 14, 0.8f)
                .key(12, SMOOTH).head(0, 0, 0).body(11, 0, 0).arms(-82, -20, 6, 20, 33, 0.75f)
                .done());

        ALL.put(ClipId.SHIELD_BURST, new Clip(15, 1, 7)
                .key(0, LINEAR).body(11, 0, 0).arms(-82, -6, 6, 20, 60, 0.75f)
                .key(2.6f, SMOOTH).head(4, 0, 0).body(16, 0, 0).arms(-70, 34, 2, 28, 112, 0.6f)
                .key(5, SNAP).head(-7, 0, 0).body(-13, 0, 0).arms(-74, -58, 14, -12, 4, 0.5f)
                .key(9, OUT).head(-5, 0, 0).body(-10, 0, 0).arms(-68, -60, 16, -12, 10, 0.4f)
                .key(15, SMOOTH).head(0, 0, 0).body(2, 0, 0).arms(0, 2, 15, 18, 28, 0)
                .done());

        // ---- escombros ----
        ALL.put(ClipId.RIP, new Clip(24, 3, 8)
                .key(0, LINEAR).body(8, 0, 0).arms(-14, 2, 16, 10, 24, 0).rLeg(4, 8, 6, 12).lLeg(-12, 6, 6, 18).ground(1)
                .key(5, SMOOTH).head(10, 0, 0).body(31, 0, 0).arms(-34, -8, 22, -34, 22, 0).rLeg(-22, 10, 8, 52).lLeg(-38, 8, 8, 64).ground(1)
                .key(8, SMOOTH).head(9, 0, 0).body(33, 0, 0).arms(-36, -9, 23, -34, 30, 0).rLeg(-25, 10, 8, 57).lLeg(-41, 8, 8, 69).ground(1)
                .key(15, BACK).head(-13, 0, 0).body(-11, 0, 0).arms(-102, -30, 24, -42, 44, 0).rLeg(9, 8, 7, 7).lLeg(-9, 6, 7, 11).ground(1)
                .key(19, OUT).head(-11, 0, 0).body(-9, 0, 0).arms(-99, -29, 24, -40, 48, 0).rLeg(9, 8, 7, 8).lLeg(-9, 6, 7, 12).ground(1)
                .key(24, SMOOTH).head(0, 0, 0).body(0, 0, 0).arms(-14, -2, 20, 6, 32, 0).rLeg(5, 6, 5, 8).lLeg(-8, 6, 5, 10).ground(1)
                .done());

        ALL.put(ClipId.LAUNCH_RIGHT, new Clip(9, 1, 4)
                .key(0, LINEAR).body(2, 14, 0).rArm(-104, -30, 22, -20, 64, 0.4f)
                .key(1.6f, SMOOTH).body(-3, 22, 0).rArm(-122, -34, 24, -20, 78, 0.4f)
                .key(3.6f, SNAP).head(1, 0, 0).body(12, -27, 0).rArm(-88, 8, 0, 0, 3, 1)
                .key(9, SMOOTH).head(0, 0, 0).body(3, -4, 0).rArm(-40, 0, 14, 10, 36, 0.3f)
                .done());

        ALL.put(ClipId.LAUNCH_LEFT, new Clip(9, 1, 4)
                .key(0, LINEAR).body(2, -14, 0).lArm(-104, -30, 22, -20, 64, 0.4f)
                .key(1.6f, SMOOTH).body(-3, -22, 0).lArm(-122, -34, 24, -20, 78, 0.4f)
                .key(3.6f, SNAP).head(1, 0, 0).body(12, 27, 0).lArm(-88, 8, 0, 0, 3, 1)
                .key(9, SMOOTH).head(0, 0, 0).body(3, 4, 0).lArm(-40, 0, 14, 10, 36, 0.3f)
                .done());

        // ---- impacto sísmico: rodilla y puño al suelo ----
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

        // ---- gravedad cero ----
        ALL.put(ClipId.LEVITATE, new Clip(26, 3, 9)
                .key(0, LINEAR).body(5, 0, 0).arms(-10, 0, 14, 0, 20, 0).rLeg(4, 6, 5, 10).lLeg(-8, 6, 5, 14).move(0, 0, 0).ground(1)
                .key(6, SMOOTH).head(9, 0, 0).body(19, 0, 0).arms(-26, 0, 22, -40, 18, 0).rLeg(-14, 8, 6, 36).lLeg(-26, 7, 6, 46).move(0, 0, 0).ground(1)
                .key(17, SMOOTH).head(-19, 0, 0).body(-15, 0, 0).arms(-48, -26, 74, -40, 26, 0).rLeg(8, 5, 5, 16).lLeg(-12, 6, 5, 36).move(0, 7.5f, 0).ground(1)
                .key(26, SMOOTH).head(-9, 0, 0).body(-8, 0, 0).arms(-34, -18, 58, -30, 30, 0).rLeg(7, 4, 4, 17).lLeg(-11, 6, 5, 34).move(0, 6.5f, 0).ground(1)
                .done());

        ALL.put(ClipId.GROUND_THEM, new Clip(17, 1.5f, 7)
                .key(0, LINEAR).body(-6, 0, 0).arms(-60, -16, 50, -20, 30, 0)
                .key(4, SMOOTH).head(-13, 0, 0).body(-19, 0, 0).arms(-164, 4, 16, 0, 38, 0)
                .key(6.6f, SNAP).head(13, 0, 0).body(33, 0, 0).arms(-42, 6, 10, 10, 6, 0).rLeg(-20, 9, 7, 48).lLeg(-34, 7, 7, 58).move(0, 0, 0).ground(1)
                .key(10, OUT).head(11, 0, 0).body(31, 0, 0).arms(-34, 6, 12, 10, 10, 0).rLeg(-19, 9, 7, 47).lLeg(-33, 7, 7, 57).move(0, 0, 0).ground(1)
                .key(17, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(3, 4, 13, 25, 26, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).move(0, 0, 0).ground(1)
                .done());

        // ---- singularidad: junta las manos, comprime y suelta ----
        ALL.put(ClipId.SINGULARITY, new Clip(30, 3, 9)
                .key(0, LINEAR).body(3, 0, 0).arms(-46, -10, 26, 0, 40, 0.4f).rLeg(8, 8, 6, 14).lLeg(-14, 6, 6, 24).ground(1)
                .key(5, SMOOTH).head(2, 0, 0).body(-5, 0, 0).arms(-76, -30, 14, -10, 38, 0.7f).rLeg(12, 9, 7, 22).lLeg(-17, 6, 7, 30).ground(1)
                .key(13, SMOOTH).head(9, 0, 0).body(13, 0, 0).arms(-52, 29, 2, 30, 78, 0.6f).rLeg(10, 9, 7, 28).lLeg(-26, 6, 7, 44).ground(1)
                .key(16, SMOOTH).head(9, 0, 0).body(15, 0, 0).arms(-50, 32, 1, 32, 84, 0.6f).rLeg(9, 9, 7, 30).lLeg(-28, 6, 7, 47).ground(1)
                .key(18.6f, SNAP).head(-2, 0, 0).body(19, 0, 0).arms(-93, 7, 0, 0, 2, 1).rLeg(32, 9, 7, 9).lLeg(-38, 5, 7, 47).ground(1)
                .key(23, OUT).head(-2, 0, 0).body(17, 0, 0).arms(-91, 5, 1, 0, 6, 1).rLeg(31, 9, 7, 11).lLeg(-37, 5, 7, 46).ground(1)
                .key(30, SMOOTH).head(0, 0, 0).body(3, 0, 0).arms(-10, 4, 14, 22, 32, 0).rLeg(5, 6, 5, 6).lLeg(-7, 6, 5, 7).ground(1)
                .done());

        // ---- sentido psíquico: dos dedos a la sien ----
        ALL.put(ClipId.SENSE, new Clip(28, 3, 9)
                .key(0, LINEAR).head(0, 0, 0).body(3, 0, 0).rArm(-20, 4, 16, 22, 60, 0)
                .key(6, SMOOTH).head(13, 0, 4).body(7, 9, 0).rArm(-95, -34, 5, 8, 120, 0).lArm(10, 0, 19, 14, 22, 0)
                .key(18, SMOOTH).head(9, 0, 4).body(6, 9, 0).rArm(-97, -33, 6, 8, 121, 0).lArm(12, 0, 22, 14, 20, 0)
                .key(28, SMOOTH).head(0, 0, 0).body(3, 0, 0).rArm(4, 4, 13, 26, 26, 0).lArm(1, 4, 13, 26, 28, 0)
                .done());

        // ---- arranque del turbo ----
        ALL.put(ClipId.BOOST, new Clip(12, 1.5f, 6)
                .key(0, LINEAR).body(6, 0, 0).arms(-20, 8, 16, 20, 80, 0)
                .key(3, SMOOTH).head(6, 0, 0).body(20, 0, 0).arms(-34, 14, 12, 26, 110, 0)
                .key(5.4f, SNAP).head(-8, 0, 0).body(-16, 0, 0).arms(36, -4, 24, 0, 4, 0)
                .key(12, SMOOTH).head(-3, 0, 0).body(-9, 0, 0).arms(20, 6, 12, 8, 9, 0)
                .done());
    }
}
