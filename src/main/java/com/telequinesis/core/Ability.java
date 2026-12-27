package com.telequinesis.core;

/**
 * Los poderes. Los primeros diez salen en el cuadro, en este orden, y cada uno tiene su propia tecla;
 * los últimos tres se usan con clics (dos solo mientras se tiene a alguien agarrado).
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
    PUNCH("golpe", 1, 0);

    public static final Ability[] ALL = values();
    /** Cuántos salen en la lista. */
    public static final int LISTED = 10;

    public final String id;
    public final int cost;
    /** Ticks de espera entre usos. */
    public final int cooldown;

    Ability(String id, int cost, int cooldown) {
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
