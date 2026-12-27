package com.telequinesis.core;

/**
 * Las 13 habilidades. Las primeras ocho se eligen en la rueda y se usan con una tecla;
 * las demás son innatas: siempre están listas mientras el poder esté encendido.
 */
public enum Ability {
    PUSH("empuje", 14, 24, true),
    PULL("atraccion", 11, 22, true),
    SHIELD("escudo", 4, 12, true),
    DEBRIS("escombros", 20, 9, true),
    SLAM("impacto", 24, 50, true),
    ZERO_G("gravedad", 28, 60, true),
    SINGULARITY("singularidad", 46, 260, true),
    SENSE("sentido", 8, 90, true),
    GRAB("agarre", 3, 6, false),
    THROW("lanzamiento", 5, 0, false),
    CRUSH("compresion", 0, 0, false),
    FLIGHT("vuelo", 2, 8, false),
    PUNCH("golpe", 1, 0, false);

    public static final Ability[] ALL = values();
    public static final int WHEEL = 8;

    public final String id;
    public final int cost;
    /** Ticks de espera entre usos. */
    public final int cooldown;
    public final boolean wheel;

    Ability(String id, int cost, int cooldown, boolean wheel) {
        this.id = id;
        this.cost = cost;
        this.cooldown = cooldown;
        this.wheel = wheel;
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
