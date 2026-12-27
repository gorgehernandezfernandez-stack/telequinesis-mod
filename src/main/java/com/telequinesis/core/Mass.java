package com.telequinesis.core;

import com.telequinesis.entity.DebrisEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Masa en kilogramos. Es lo que hace que la telequinesis se sienta real:
 * una gallina sale volando, un gólem de hierro cuesta trabajo y arrastra.
 */
public final class Mass {
    private static final Map<EntityType<?>, Double> KNOWN = new HashMap<>();

    private Mass() {}

    static {
        KNOWN.put(EntityType.BAT, 0.2);
        KNOWN.put(EntityType.BEE, 0.5);
        KNOWN.put(EntityType.PARROT, 1.0);
        KNOWN.put(EntityType.CHICKEN, 3.0);
        KNOWN.put(EntityType.RABBIT, 2.5);
        KNOWN.put(EntityType.CAT, 5.0);
        KNOWN.put(EntityType.OCELOT, 12.0);
        KNOWN.put(EntityType.FOX, 8.0);
        KNOWN.put(EntityType.WOLF, 40.0);
        KNOWN.put(EntityType.SILVERFISH, 2.0);
        KNOWN.put(EntityType.ENDERMITE, 2.0);
        KNOWN.put(EntityType.VEX, 4.0);
        KNOWN.put(EntityType.ALLAY, 1.0);
        KNOWN.put(EntityType.SHEEP, 80.0);
        KNOWN.put(EntityType.PIG, 120.0);
        KNOWN.put(EntityType.COW, 600.0);
        KNOWN.put(EntityType.MOOSHROOM, 600.0);
        KNOWN.put(EntityType.HORSE, 480.0);
        KNOWN.put(EntityType.DONKEY, 250.0);
        KNOWN.put(EntityType.MULE, 380.0);
        KNOWN.put(EntityType.LLAMA, 150.0);
        KNOWN.put(EntityType.CAMEL, 550.0);
        KNOWN.put(EntityType.POLAR_BEAR, 450.0);
        KNOWN.put(EntityType.PANDA, 110.0);
        KNOWN.put(EntityType.PLAYER, 75.0);
        KNOWN.put(EntityType.VILLAGER, 70.0);
        KNOWN.put(EntityType.WANDERING_TRADER, 70.0);
        KNOWN.put(EntityType.ZOMBIE, 70.0);
        KNOWN.put(EntityType.HUSK, 68.0);
        KNOWN.put(EntityType.DROWNED, 82.0);
        KNOWN.put(EntityType.SKELETON, 14.0);
        KNOWN.put(EntityType.STRAY, 14.0);
        KNOWN.put(EntityType.WITHER_SKELETON, 28.0);
        KNOWN.put(EntityType.CREEPER, 60.0);
        KNOWN.put(EntityType.SPIDER, 45.0);
        KNOWN.put(EntityType.CAVE_SPIDER, 18.0);
        KNOWN.put(EntityType.ENDERMAN, 90.0);
        KNOWN.put(EntityType.WITCH, 65.0);
        KNOWN.put(EntityType.BLAZE, 35.0);
        KNOWN.put(EntityType.PHANTOM, 20.0);
        KNOWN.put(EntityType.GHAST, 60.0);
        KNOWN.put(EntityType.PIGLIN, 95.0);
        KNOWN.put(EntityType.PIGLIN_BRUTE, 130.0);
        KNOWN.put(EntityType.HOGLIN, 420.0);
        KNOWN.put(EntityType.ZOGLIN, 400.0);
        KNOWN.put(EntityType.RAVAGER, 1800.0);
        KNOWN.put(EntityType.IRON_GOLEM, 2700.0);
        KNOWN.put(EntityType.SNOW_GOLEM, 180.0);
        KNOWN.put(EntityType.WARDEN, 3200.0);
        KNOWN.put(EntityType.WITHER, 2200.0);
        KNOWN.put(EntityType.ARMOR_STAND, 4.0);
        KNOWN.put(EntityType.TNT, 300.0);
        KNOWN.put(EntityType.BOAT, 90.0);
        KNOWN.put(EntityType.ARROW, 0.05);
    }

    public static double of(Entity e) {
        if (e instanceof DebrisEntity d) return d.isBall() ? 2700 : of(d.getState());
        if (e instanceof ItemEntity) return 1.0;
        Double known = KNOWN.get(e.getType());
        double m = known != null ? known : Mth.clamp(e.getBbWidth() * e.getBbWidth() * e.getBbHeight() * 240.0, 0.2, 30000.0);
        if (e instanceof LivingEntity l && l.isBaby()) m *= 0.3;
        return m;
    }

    /** Un bloque es un metro cúbico, así que su masa es la densidad real del material. */
    public static double of(BlockState s) {
        if (s.is(Blocks.GOLD_BLOCK) || s.is(Blocks.RAW_GOLD_BLOCK)) return 19300;
        if (s.is(Blocks.NETHERITE_BLOCK)) return 21000;
        if (s.is(Blocks.DIAMOND_BLOCK) || s.is(Blocks.EMERALD_BLOCK)) return 3500;
        if (s.is(BlockTags.LEAVES)) return 90;
        if (s.is(BlockTags.WOOL)) return 120;
        if (s.is(BlockTags.LOGS)) return 750;
        if (s.is(BlockTags.PLANKS)) return 650;
        if (s.is(BlockTags.SAND)) return 1600;
        if (s.is(BlockTags.ICE)) return 917;
        SoundType t = s.getSoundType();
        if (t == SoundType.WOOD) return 650;
        if (t == SoundType.GRAVEL || t == SoundType.GRASS) return 1500;
        if (t == SoundType.SAND) return 1600;
        if (t == SoundType.SNOW) return 300;
        if (t == SoundType.GLASS) return 2500;
        if (t == SoundType.METAL) return 7800;
        if (t == SoundType.DEEPSLATE) return 2850;
        if (t == SoundType.STONE) return 2600;
        return 1400;
    }

    /** 0 = pluma, 1 = casi imposible. Escala logarítmica. */
    public static float strain(double kg) {
        return (float) Mth.clamp(Math.log10(Math.max(1.0, kg)) / 4.0, 0.0, 1.0);
    }
}
