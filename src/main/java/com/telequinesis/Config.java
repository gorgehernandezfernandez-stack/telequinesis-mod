package com.telequinesis;

import net.minecraftforge.common.ForgeConfigSpec;

/** Ajustes en config/telequinesis-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue GRAB_PLAYERS;
    public static final ForgeConfigSpec.BooleanValue FREE_CORE;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;
    public static final ForgeConfigSpec.DoubleValue ENERGY_COST;
    public static final ForgeConfigSpec.DoubleValue FLY_SPEED;
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.BooleanValue FIRST_PERSON_ARMS;

    private Config() {}

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("poder");
        BREAK_BLOCKS = b.comment("Permite arrancar y romper bloques del mundo con la mente").define("romperBloques", true);
        GRAB_PLAYERS = b.comment("Permite agarrar a otros jugadores").define("agarrarJugadores", true);
        FREE_CORE = b.comment("El apartado de poderes ya trae un nucleo listo para agarrar").define("nucleoGratis", true);
        DAMAGE = b.comment("Multiplicador de dano de todas las habilidades").defineInRange("dano", 1.0, 0.0, 20.0);
        ENERGY_COST = b.comment("Multiplicador del gasto de energia psiquica (0 = infinita)").defineInRange("gastoDeEnergia", 1.0, 0.0, 10.0);
        FLY_SPEED = b.comment("Multiplicador de velocidad de vuelo").defineInRange("velocidadDeVuelo", 1.0, 0.2, 4.0);
        b.pop();
        b.push("visual");
        CAMERA_SHAKE = b.comment("Temblor de camara en golpes e impactos").define("temblorDeCamara", true);
        FIRST_PERSON_ARMS = b.comment("Brazos animados en primera persona").define("brazosPrimeraPersona", true);
        b.pop();
        SPEC = b.build();
    }
}
