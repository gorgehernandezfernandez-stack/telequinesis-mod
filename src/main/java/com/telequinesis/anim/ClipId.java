package com.telequinesis.anim;

/**
 * Movimientos de una sola vez. El orden viaja por la red.
 * {@code speed}: qué tan rápido se reproduce. {@code strike}: ticks hasta el momento del golpe;
 * el servidor aplica el efecto justo ahí para que el movimiento y el resultado coincidan.
 */
public enum ClipId {
    AWAKEN(1.25f, 13), SLEEP(1f, 1),
    PUNCH_RIGHT(1.55f, 3), PUNCH_LEFT(1.55f, 3), UPPERCUT(1.55f, 4), KICK(1.5f, 4),
    GRAB(1.5f, 2), RELEASE(1.2f, 1), THROW_END(1.4f, 1),
    TEAR_END(1.1f, 0), HEAD_END(1.2f, 0), CRUSH_END(1.2f, 0), HEART(1f, 14),
    WAVE(1.15f, 7), RIP(1.25f, 8), SLASH_RIGHT(1.35f, 3), SLASH_LEFT(1.35f, 3), VORTEX(1.35f, 13),
    SLAM_LAND(1f, 0), LAND(1f, 0), TAKEOFF(1.1f, 0), BOOST(1.3f, 4);

    private static final ClipId[] VALUES = values();

    public final float speed;
    public final int strike;

    ClipId(float speed, int strike) {
        this.speed = speed;
        this.strike = strike;
    }

    public static ClipId byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : AWAKEN;
    }

    public Clip clip() {
        return Clips.get(this);
    }
}
