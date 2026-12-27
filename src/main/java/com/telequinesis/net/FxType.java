package com.telequinesis.net;

/** Efectos visuales que manda el servidor. */
public enum FxType {
    GATHER, AWAKEN, SLEEP, GRAB, LAUNCH, PUNCH, PUSH, PULL, IMPACT, SLAM, LAND,
    SHIELD_BURST, SHIELD_HIT, RIP, LEVITATE, GROUND_THEM, COLLAPSE, SENSE, BOOST, THROWN, EXHAUST;

    private static final FxType[] VALUES = values();

    public static FxType byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
