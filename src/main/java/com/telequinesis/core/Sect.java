package com.telequinesis.core;

import java.util.Locale;
import javax.annotation.Nullable;

/** Los apartados del cuadro: en cada uno, las mismas letras hacen otra cosa. */
public enum Sect {
    TELE(Ability.GRAB, Ability.HEAD, Ability.CRUSH, Ability.SLAM, Ability.HEART, Ability.WAVE, Ability.SPIKES, Ability.SLICE, Ability.BLENDER),
    MAG1(Ability.BLADES, Ability.SHIELD, Ability.RAIN, Ability.CAGE, Ability.FORGE, Ability.UPROOT),
    MAG2(Ability.STRIP, Ability.METEOR, Ability.WALL, Ability.DOME, Ability.BURY),
    /** Solo sale mientras se tiene agarrado a un gólem de hierro. */
    GOLEM(Ability.GRAB, Ability.CRUSH, Ability.SPLINTER, Ability.BALL, Ability.DISMANTLE);

    private static final Sect[] VALUES = values();
    /** Los que se recorren con la tecla; el del gólem sale solo. */
    public static final int PICK = 3;
    /** Cuántas letras hay. */
    public static final int SLOTS = 9;

    private final Ability[] slots;

    Sect(Ability... slots) {
        this.slots = slots;
    }

    public static Sect byId(int i) {
        return VALUES[Math.floorMod(i, VALUES.length)];
    }

    /** Lo que hace la letra número {@code i} aquí, o null si no hace nada. */
    @Nullable
    public Ability slot(int i) {
        return i >= 0 && i < slots.length ? slots[i] : null;
    }

    public int size() {
        return slots.length;
    }

    public int slotOf(Ability a) {
        for (int i = 0; i < slots.length; i++) if (slots[i] == a) return i;
        return -1;
    }

    public boolean metal() {
        return this == MAG1 || this == MAG2;
    }

    public String nameKey() {
        return "sect.telequinesis." + name().toLowerCase(Locale.ROOT);
    }
}
