package com.telequinesis.net;

/** Lo que el jugador puede pedirle al servidor. */
public enum Action {
    TOGGLE_POWER, TOGGLE_FLIGHT, TURBO,
    GRAB, RELEASE, THROW, CRUSH, SCROLL,
    PUNCH, USE, SELECT, PALETTE, OPEN_MENU, LANDED;

    private static final Action[] VALUES = values();

    public static Action byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
