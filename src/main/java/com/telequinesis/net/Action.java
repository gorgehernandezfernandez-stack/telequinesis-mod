package com.telequinesis.net;

/** Lo que el jugador puede pedirle al servidor. */
public enum Action {
    TOGGLE_POWER,
    /** Abre el apartado de un poder: 0 telequinesis, 1 magnetismo, 2 el último que se usó. */
    OPEN_MENU,
    /** Usar un poder; el dato es cuál (y +100 si estaba agachado). */
    CAST,
    /** Soltó la tecla de ese poder. */
    LIFT,
    FLIGHT, TURBO, LANDED, SCROLL, PUNCH,
    /** Enciende el magnetismo, o pasa a su otro apartado. */
    SECT,
    /** Clics con metal en las manos: 0 y 1, izquierdo abajo y arriba; 2, derecho. */
    TRIGGER,
    /** Arranca un pedazo de piso; el dato es el radio por diez. */
    UPROOT;

    private static final Action[] VALUES = values();

    public static Action byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
