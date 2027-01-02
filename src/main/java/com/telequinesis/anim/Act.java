package com.telequinesis.anim;

/** Cada movimiento: su pista, desde que segundo de la pista empieza y cuando pasa el efecto (en ticks). */
public enum Act {
    GRAB(Tracks.GRAB, 0.25, 18),
    RELEASE(Tracks.RELEASE, 0.72, 5),
    THROW(Tracks.THROW, 0.30, 46),
    RIP(Tracks.RIP, 0.30, 51),
    WAVE(Tracks.WAVE, 0.10, 52);

    public final double[][] track;
    public final double offset;
    public final int hitTick;

    Act(double[][] track, double offset, int hitTick) { this.track = track; this.offset = offset; this.hitTick = hitTick; }

    public double length() { return this == GRAB ? Double.MAX_VALUE : track[track.length - 1][0] - offset; }
    public double hitTime() { return hitTick / 20.0; }
    public Pose pose(double seconds) { return Pose.sample(track, seconds + offset); }
}
