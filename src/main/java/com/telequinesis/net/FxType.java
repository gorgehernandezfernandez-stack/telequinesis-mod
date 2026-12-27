package com.telequinesis.net;

/** Efectos visuales que manda el servidor. */
public enum FxType {
    AWAKEN, SLEEP, GRAB, LAUNCH, PUNCH, WAVE, IMPACT, FLAIL, LAND, TAKEOFF, RIP, SPIKE, SLASH, VORTEX_END, BOOST, THROWN, RIPPLE, HEART_SQUEEZE, EMPTY,
    /** Golpe contra metal, con chispas. */
    CLANG,
    /** El suelo se abre para dejar salir metal. */
    BREACH;

    private static final FxType[] VALUES = values();

    public static FxType byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
