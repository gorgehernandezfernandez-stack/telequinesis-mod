package com.telequinesis.anim;

/**
 * Movimientos de una sola vez. El orden viaja por la red: agregar siempre al final.
 * {@code speed}: qué tan rápido se reproduce. {@code strike}: ticks hasta el momento del golpe;
 * el servidor aplica el efecto justo ahí para que el movimiento y el resultado coincidan.
 */
public enum ClipId {
    AWAKEN(1.10f, 14), SLEEP(1f, 1),
    PUNCH_RIGHT(1.55f, 3), PUNCH_LEFT(1.55f, 3), UPPERCUT(1.55f, 4), KICK(1.5f, 4),
    GRAB(1.5f, 2), THROW(1.5f, 4), RELEASE(1.2f, 1),
    PUSH(1.35f, 5), PULL(1.35f, 6),
    SHIELD_UP(1.5f, 4), SHIELD_BURST(1.35f, 4),
    RIP(1.25f, 8), LAUNCH_RIGHT(1.35f, 3), LAUNCH_LEFT(1.35f, 3),
    SLAM_LAND(1f, 0), LAND(1f, 0),
    LEVITATE(1.2f, 7), GROUND_THEM(1.2f, 5),
    SINGULARITY(1.25f, 15), SENSE(1.1f, 6), BOOST(1.3f, 4);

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
