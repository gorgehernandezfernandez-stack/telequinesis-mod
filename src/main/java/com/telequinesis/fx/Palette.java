package com.telequinesis.fx;

/** Colores del aura. Se eligen en el apartado de poderes. */
public enum Palette {
    VIOLETA(0x8A54FF, 0x3BD2FF, 0xF1EAFF),
    CIAN(0x18B9FF, 0x6BFFE4, 0xE8FBFF),
    CARMESI(0xFF2C49, 0xFF8E36, 0xFFECE4),
    DORADO(0xFFA922, 0xFFE866, 0xFFF9E4),
    ESMERALDA(0x22DE83, 0xA8FF52, 0xEDFFF2),
    ESPECTRO(0x9DB6FF, 0xE9F0FF, 0xFFFFFF);

    public final int main;
    public final int alt;
    public final int core;

    Palette(int main, int alt, int core) {
        this.main = main;
        this.alt = alt;
        this.core = core;
    }

    private static final Palette[] VALUES = values();

    public static Palette byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public static int mix(int a, int b, float t) {
        t = t < 0f ? 0f : (t > 1f ? 1f : t);
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int l = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | l;
    }
}
