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
    SHRED;

    private static final Gore[] VALUES = values();

    public static Gore byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
