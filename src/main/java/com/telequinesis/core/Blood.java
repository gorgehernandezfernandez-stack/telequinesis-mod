package com.telequinesis.core;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;

/** De qué está hecho cada quien por dentro. */
public enum Blood {
    ROJA(0xA80F14, 0x4A0D0C, true),
    OSCURA(0x6B0E12, 0x2C0A0A, true),
    VERDE(0x74C94A, 0x3F7A2C, true),
    MORADA(0x9A35D6, 0x43185F, true),
    LAVA(0xFF8A2A, 0x5A1D08, true),
    HUESO(0xDDD5BD, 0xA79E86, false),
    HIERRO(0x9B9893, 0x5E5B57, false),
    NIEVE(0xF3F7FB, 0xD5E0EA, false),
    NADA(0xE8E8E8, 0xBDBDBD, false);

    /** Color recién salida y color ya seca. */
    public final int fresh, dry;
    /** Los que no son líquidos sueltan polvo y astillas en lugar de chorros. */
    public final boolean liquid;

    private static final Blood[] VALUES = values();
    private static final Map<EntityType<?>, Blood> KNOWN = new HashMap<>();

    static {
        KNOWN.put(EntityType.SLIME, VERDE);
        KNOWN.put(EntityType.MAGMA_CUBE, LAVA);
        KNOWN.put(EntityType.BLAZE, LAVA);
        KNOWN.put(EntityType.STRIDER, LAVA);
        KNOWN.put(EntityType.ENDERMAN, MORADA);
        KNOWN.put(EntityType.ENDERMITE, MORADA);
        KNOWN.put(EntityType.SHULKER, MORADA);
        KNOWN.put(EntityType.ENDER_DRAGON, MORADA);
        KNOWN.put(EntityType.SKELETON, HUESO);
        KNOWN.put(EntityType.STRAY, HUESO);
        KNOWN.put(EntityType.WITHER_SKELETON, HUESO);
        KNOWN.put(EntityType.SKELETON_HORSE, HUESO);
        KNOWN.put(EntityType.WITHER, HUESO);
        KNOWN.put(EntityType.IRON_GOLEM, HIERRO);
        KNOWN.put(EntityType.SNOW_GOLEM, NIEVE);
        KNOWN.put(EntityType.ARMOR_STAND, NADA);
        KNOWN.put(EntityType.ALLAY, NADA);
        KNOWN.put(EntityType.VEX, NADA);
    }

    Blood(int fresh, int dry, boolean liquid) {
        this.fresh = fresh;
        this.dry = dry;
        this.liquid = liquid;
    }

    public static Blood of(Entity e) {
        Blood b = KNOWN.get(e.getType());
        if (b != null) return b;
        return e instanceof LivingEntity l && l.getMobType() == MobType.UNDEAD ? OSCURA : ROJA;
    }

    public static Blood byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
