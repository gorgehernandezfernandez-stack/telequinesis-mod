package com.telequinesis.fx;

/** Colores de la energía: aire, luz blanca y nada más. */
public final class Palette {
    /** Blanco apenas azulado, para lo poquito que sí se alcanza a ver. */
    public static final int AIR = 0xDCE7F0, LIGHT = 0xFFFFFF, VAPOR = 0xF2F5F8;

    private Palette() {}

    public static int mix(int a, int b, float t) {
        t = t < 0f ? 0f : (t > 1f ? 1f : t);
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int l = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | l;
    }
}
