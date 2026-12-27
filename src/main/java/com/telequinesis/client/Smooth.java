package com.telequinesis.client;

/** Valor que persigue a otro sin saltos, con interpolación entre ticks. */
final class Smooth {
    private float v, o;

    void to(float target, float rate) {
        o = v;
        v += (target - v) * rate;
        if (Math.abs(target - v) < 0.002f) v = target;
    }

    /** Subida y bajada con ritmos distintos. */
    void to(float target, float up, float down) {
        to(target, target > v ? up : down);
    }

    float get(float pt) {
        return o + (v - o) * pt;
    }

    float now() {
        return v;
    }
}
