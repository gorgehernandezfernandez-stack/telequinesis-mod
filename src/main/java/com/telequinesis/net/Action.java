package com.telequinesis.net;

/** Lo que el jugador puede pedirle al servidor. */
public enum Action {
    TOGGLE_POWER, OPEN_MENU,
    /** Usar un poder; el dato es cuál (y +100 si estaba agachado). */
    CAST,
    /** Soltó la tecla de ese poder. */
    LIFT,
    FLIGHT, TURBO, LANDED, SCROLL, PUNCH;

    private static final Action[] VALUES = values();

    public static Action byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
