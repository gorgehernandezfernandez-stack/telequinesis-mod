package com.telequinesis.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Lámina del muro de hierro. No se puede guardar ni suelta nada: cuando se le acaba el tiempo se mete otra vez al piso. */
public class PlateBlock extends Block {
    /** Ticks que aguanta un muro. */
    public static final int LIFE = 800;

    public PlateBlock(Properties p) {
        super(p);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
    }
}
