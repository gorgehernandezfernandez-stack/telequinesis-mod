package com.telequinesis.core;

/** Las formas en que alguien puede terminar mal. Viaja por la red. */
public enum Gore {
    /** Solo sangra: sobrevivió. */
    BLEED,
    /** Abierto a la mitad hasta explotar. */
    TEAR,
    /** Le truena la cabeza y el cuerpo se desploma. */
    HEAD,
    /** Comprimido hasta quedar hecho bola. */
    CRUSH,
    /** El corazón sale por el pecho. */
    HEART,
    /** Embarrado contra lo que chocó. */
    SPLAT,
    /** Reventado por un golpe. */
    BURST,
    /** Hecho niebla. */
    MIST,
    /** Partido limpio por un plano. */
    SLICE,
    /** Muerto en la estaca. */
    IMPALE,
    /** Molido. */
    SHRED,
    /** Atravesado por metal: cae entero y casi no sangra. */
    STAB,
    /** Prensado entre las láminas y llevado bajo tierra. */
    BURY,
    /** El gólem se vuelve picos. */
    SPLINTER,
    /** El gólem se vuelve una bola. */
    BALL,
    /** El gólem, desarmado pieza por pieza. */
    DISMANTLE;

    private static final Gore[] VALUES = values();

    /** Las del metal ensucian poco. */
    public boolean dry() {
        return ordinal() >= STAB.ordinal();
    }

    public static Gore byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
