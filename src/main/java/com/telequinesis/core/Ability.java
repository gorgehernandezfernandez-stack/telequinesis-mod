package com.telequinesis.core;

/**
 * Todos los poderes. En qué apartado sale cada uno y con qué letra lo dice {@link Sect};
 * algunos se usan con clics y solo mientras se tiene algo en las manos.
 */
public enum Ability {
    GRAB("agarrar", 2, 5),
    HEAD("cabeza", 7, 10),
    CRUSH("triturar", 10, 24),
    SLAM("azotar", 12, 34),
    HEART("corazon", 9, 24),
    WAVE("onda", 16, 60),
    SPIKES("empalar", 14, 56),
    SLICE("rebanar", 8, 14),
    BLENDER("licuadora", 24, 160),
    FLIGHT("volar", 0, 6),
    TEAR("abrir", 5, 8),
    HURL("estrellar", 3, 6),
    PUNCH("golpe", 1, 0),

    // magnetismo, primer apartado
    BLADES("cuchillas", 8, 12),
    SHIELD("escudo", 4, 10),
    RAIN("lluvia", 16, 90),
    CAGE("prision", 6, 12),
    FORGE("hierro", 1.0f, 4),
    UPROOT("piso", 6, 12),
    // magnetismo, segundo apartado
    STRIP("armadura", 3, 6),
    METEOR("meteoro", 26, 160),
    WALL("muro", 6, 14),
    DOME("blindaje", 3, 8),
    BURY("sepultar", 12, 30),
    // con un gólem agarrado
    SPLINTER("picos", 6, 16),
    BALL("bola", 6, 16),
    DISMANTLE("piezas", 6, 16),
    // con las cuchillas flotando
    GATHER("juntar", 2, 0);

    public static final Ability[] ALL = values();

    public final String id;
    public final float cost;
    /** Ticks de espera entre usos. */
    public final int cooldown;

    Ability(String id, float cost, int cooldown) {
        this.id = id;
        this.cost = cost;
        this.cooldown = cooldown;
    }

    public static Ability byId(int i) {
        return ALL[Math.floorMod(i, ALL.length)];
    }

    public String nameKey() {
        return "ability.telequinesis." + id;
    }

    public String descKey() {
        return "ability.telequinesis." + id + ".desc";
    }
}
