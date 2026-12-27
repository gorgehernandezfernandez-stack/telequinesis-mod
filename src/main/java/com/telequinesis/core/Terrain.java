package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.entity.DebrisEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

/** Arrancar y romper bloques respetando protecciones, modo aventura y la configuración. */
public final class Terrain {
    private Terrain() {}

    public static boolean allowed(ServerPlayer p, BlockPos pos) {
        if (!Config.BREAK_BLOCKS.get() || !p.mayBuild() || !p.level().mayInteract(p, pos)) return false;
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(p.level(), pos, p.level().getBlockState(pos), p));
    }

    /** ¿Se puede poner algo ahí? (muros propios: no rompen nada, así que no dependen del ajuste) */
    public static boolean free(ServerPlayer p, BlockPos pos) {
        return p.mayBuild() && p.level().mayInteract(p, pos) && p.level().isInWorldBounds(pos);
    }

    /** Solo cubos completos, sin inventario y que no sean irrompibles. */
    public static boolean rippable(ServerLevel level, BlockPos pos, BlockState s, float maxHardness) {
        if (s.isAir() || s.hasBlockEntity() || !s.getFluidState().isEmpty()) return false;
        float h = s.getDestroySpeed(level, pos);
        return h >= 0f && h <= maxHardness && s.isCollisionShapeFullBlock(level, pos);
    }

    public static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.getBlockState(n).isCollisionShapeFullBlock(level, n)) return true;
        }
        return false;
    }

    /**
     * Convierte un bloque en una entidad que se puede mover.
     *
     * @param remove false = se usa una copia y el terreno queda intacto
     */
    @Nullable
    public static DebrisEntity rip(ServerPlayer p, BlockPos pos, boolean remove) {
        ServerLevel level = p.serverLevel();
        BlockState s = level.getBlockState(pos);
        DebrisEntity d = ModRegistry.DEBRIS.get().create(level);
        if (d == null) return null;
        d.setup(s, remove, p);
        d.setPos(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);
        if (remove) level.removeBlock(pos, false);
        level.addFreshEntity(d);
        return d;
    }

    /** Rompe cosas frágiles (vidrio, hojas, plantas) alrededor de un punto. Devuelve cuántas. */
    public static int shatter(ServerPlayer p, Vec3 c, double radius, float maxHardness, int limit) {
        if (!Config.BREAK_BLOCKS.get()) return 0;
        ServerLevel level = p.serverLevel();
        int n = 0;
        int r = (int) Math.ceil(radius);
        BlockPos o = BlockPos.containing(c);
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -r, -r), o.offset(r, r, r))) {
            if (n >= limit) break;
            if (Vec3.atCenterOf(q).distanceTo(c) > radius) continue;
            BlockState s = level.getBlockState(q);
            if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) continue;
            if (s.is(BlockTags.FIRE)) {
                level.removeBlock(q.immutable(), false);
                continue;
            }
            float h = s.getDestroySpeed(level, q);
            if (h < 0f || h > maxHardness) continue;
            BlockPos at = q.immutable();
            if (!allowed(p, at)) continue;
            level.destroyBlock(at, true, p);
            n++;
        }
        return n;
    }
}
