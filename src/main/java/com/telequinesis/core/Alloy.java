package com.telequinesis.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** De qué metal es cada cosa del juego. Lo que no es de metal no se puede mover con el imán. */
public enum Alloy {
    HIERRO(0xD6DBE2), ORO(0xF6CF57), COBRE(0xE0916A), NETHERITE(0x77707A), GOLEM(0xE3DACD);

    /** Color con el que se tiñe el acero. */
    public final int tint;

    private static final Alloy[] VALUES = values();
    public static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Set<String> IRON = Set.of("iron", "steel", "anvil", "chain", "chainmail", "hopper", "cauldron", "rail", "lantern", "bucket", "shears",
            "minecart", "piston", "compass", "stonecutter", "tripwire", "smithing", "blast", "heavy", "crossbow", "shield", "spyglass");
    private static final Set<String> GOLD = Set.of("gold", "golden", "gilded", "bell", "powered", "clock", "light");
    private static final Set<String> COPPER = Set.of("copper", "lightning");
    private static final Set<String> NETHER = Set.of("netherite", "debris", "lodestone");
    /** Nombres que se parecen, pero no son de metal: linterna del mar, calabaza, luz invisible... */
    private static final Set<String> NOT = Set.of("sea", "jack", "froglight", "moving", "head", "gray", "blue", "apple", "carrot", "template", "candle", "concrete", "wool", "carpet", "terracotta", "glass", "bed", "banner", "dye", "shulker");

    Alloy(int tint) {
        this.tint = tint;
    }

    public static Alloy byId(int i) {
        return VALUES[Math.floorMod(i, VALUES.length)];
    }

    /** Por el nombre: así también sirve con las cosas de hierro que agregan otros mods. */
    @Nullable
    private static Alloy named(@Nullable ResourceLocation id) {
        if (id == null) return null;
        Set<String> w = new HashSet<>(Arrays.asList(id.getPath().split("[_/]")));
        for (String s : NOT) if (w.contains(s)) return null;
        // "light" solo cuenta en la placa de presión de oro
        if (w.contains("light") && !w.contains("weighted")) return null;
        for (String s : w) {
            if (NETHER.contains(s)) return NETHERITE;
            if (COPPER.contains(s)) return COBRE;
        }
        for (String s : w) if (GOLD.contains(s)) return ORO;
        for (String s : w) if (IRON.contains(s)) return HIERRO;
        return null;
    }

    @Nullable
    public static Alloy of(BlockState s) {
        return s.isAir() ? null : named(ForgeRegistries.BLOCKS.getKey(s.getBlock()));
    }

    @Nullable
    public static Alloy of(ItemStack s) {
        return s.isEmpty() ? null : named(ForgeRegistries.ITEMS.getKey(s.getItem()));
    }

    /** Lo que se le podría quitar o jalar a esa cosa. */
    @Nullable
    public static Alloy of(Entity e) {
        if (e instanceof IronGolem) return GOLEM;
        if (e instanceof AbstractMinecart) return HIERRO;
        if (e instanceof ItemEntity i) return of(i.getItem());
        if (e instanceof LivingEntity l) {
            Alloy a = of(l.getMainHandItem());
            return a != null ? a : of(l.getOffhandItem());
        }
        return null;
    }

    /** Armadura de metal (la de cuero, diamante o tortuga no cuenta). */
    @Nullable
    public static Alloy armor(ItemStack s) {
        return s.getItem() instanceof ArmorItem ? of(s) : null;
    }

    /** Cuántas piezas de armadura de metal trae puestas. */
    public static int armored(Entity e) {
        if (!(e instanceof LivingEntity l)) return 0;
        int n = 0;
        for (EquipmentSlot s : ARMOR) if (armor(l.getItemBySlot(s)) != null) n++;
        return n;
    }
}
