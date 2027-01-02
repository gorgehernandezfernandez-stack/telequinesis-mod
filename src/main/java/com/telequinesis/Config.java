package com.telequinesis;

import net.minecraftforge.common.ForgeConfigSpec;

/** Ajustes en config/telequinesis-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue GRAB_PLAYERS;
    public static final ForgeConfigSpec.DoubleValue MAX_HOLE;
    public static final ForgeConfigSpec.BooleanValue AUTO_AIM;
    public static final ForgeConfigSpec.BooleanValue FREE_CORE;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;
    public static final ForgeConfigSpec.DoubleValue ENERGY_COST;
    public static final ForgeConfigSpec.DoubleValue FLY_SPEED;
    public static final ForgeConfigSpec.BooleanValue TOUGH;
    public static final ForgeConfigSpec.DoubleValue HEALTH;
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.BooleanValue FIRST_PERSON_ARMS;
    public static final ForgeConfigSpec.BooleanValue AIR_WARP;
    public static final ForgeConfigSpec.BooleanValue BLOOD;
    public static final ForgeConfigSpec.DoubleValue BLOOD_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue FLOOR_SECONDS;
    public static final ForgeConfigSpec.BooleanValue SCREEN_BLOOD;
    public static final ForgeConfigSpec.BooleanValue LIST;
    public static final ForgeConfigSpec.BooleanValue LIST_LEFT;
    public static final ForgeConfigSpec.DoubleValue LIST_SIZE;

    private Config() {}

    /** Lo que dura algo tirado en el piso, en ticks. */
    public static int floorTicks() {
        return (int) Math.round(FLOOR_SECONDS.get() * 20);
    }

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("poder");
        BREAK_BLOCKS = b.comment("Permite arrancar y romper bloques del mundo con la mente").define("romperBloques", true);
        GRAB_PLAYERS = b.comment("Permite agarrar a otros jugadores").define("agarrarJugadores", true);
        MAX_HOLE = b.comment("Lo mas grande que puede ser el hoyo del meteoro, en bloques del centro a la orilla. Bajalo si se traba").defineInRange("hoyoMaximo", 24.0, 4.0, 64.0);
        AUTO_AIM = b.comment("Al golpear, la mira se va sola hacia el enemigo con el que peleas").define("autoapuntado", true);
        FREE_CORE = b.comment("El apartado de poderes ya trae un nucleo listo para agarrar").define("nucleoGratis", true);
        DAMAGE = b.comment("Multiplicador de dano de todas las habilidades").defineInRange("dano", 1.0, 0.0, 20.0);
        ENERGY_COST = b.comment("Multiplicador del gasto de energia psiquica (0 = infinita)").defineInRange("gastoDeEnergia", 1.0, 0.0, 10.0);
        FLY_SPEED = b.comment("Multiplicador de velocidad de vuelo").defineInRange("velocidadDeVuelo", 1.0, 0.2, 4.0);
        TOUGH = b.comment("Con el poder encendido recibes menos dano y las flechas rebotan").define("cuerpoResistente", true);
        HEALTH = b.comment("Vida que tienes con el nucleo equipado (500 = la de un warden, 20 = la normal)").defineInRange("vida", 500.0, 20.0, 1024.0);
        b.pop();
        b.push("sangre");
        BLOOD = b.comment("Sangre y pedazos. En false los mobs mueren sin nada de eso").define("mostrarSangre", true);
        BLOOD_AMOUNT = b.comment("Cantidad de sangre. Bajalo si el juego va lento, subelo si quieres mas").defineInRange("cantidadDeSangre", 1.0, 0.1, 3.0);
        FLOOR_SECONDS = b.comment("Segundos que duran la sangre, los pedazos y las grietas despues de tocar el piso").defineInRange("segundosEnElPiso", 2.0, 0.5, 600.0);
        SCREEN_BLOOD = b.comment("Salpicaduras en la pantalla").define("salpicarPantalla", true);
        b.pop();
        b.push("cuadro");
        LIST = b.comment("Muestra el cuadro con la lista de poderes y sus letras").define("mostrarCuadro", true);
        LIST_LEFT = b.comment("Pone el cuadro del lado izquierdo").define("cuadroALaIzquierda", false);
        LIST_SIZE = b.comment("Tamano del cuadro").defineInRange("tamanoDelCuadro", 1.0, 0.5, 2.0);
        b.pop();
        b.push("visual");
        CAMERA_SHAKE = b.comment("Temblor de camara en golpes e impactos").define("temblorDeCamara", true);
        FIRST_PERSON_ARMS = b.comment("Brazos animados en primera persona").define("brazosPrimeraPersona", true);
        AIR_WARP = b.comment("El aire se deforma con el poder. Apagalo si ves cosas raras con shaders").define("deformarElAire", true);
        b.pop();
        SPEC = b.build();
    }
}
