package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CMetal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Donde cae el meteoro no queda nada. */
final class Crater {
    static final double HOLE = 5.6, HURT = 13;

    private Crater() {}

    static void blow(ServerPlayer owner, ServerLevel level, Vec3 at) {
        Net.metal(level, at, S2CMetal.of(S2CMetal.Kind.METEOR, owner.getId(), 0, 0, 0, at, Vec3.ZERO, (float) HOLE, 0f));
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_CRASH.get(), SoundSource.PLAYERS, 5f, 0.85f);
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_BOOM.get(), SoundSource.PLAYERS, 3f, 0.6f);
        for (Entity e : level.getEntities(owner, AABB.ofSize(at, HURT * 2, HURT * 2, HURT * 2), x -> Aim.movable(x, owner) && !Grip.isHeld(x))) {
            double d = Aim.center(e).distanceTo(at), k = 1 - d / HURT;
            if (k <= 0) continue;
            Vec3 out = Aim.center(e).subtract(at).add(0, 1.2, 0).normalize();
            if (e instanceof LivingEntity l && Carnage.hit(owner, l, d < 5 ? Gore.MIST : Gore.BURST, 8 + 190 * k * k, out, (float) (0.8 + k), true)) continue;
            Vec3 v = out.scale(0.5 + 2.4 * k * (1.2 - Mass.strain(Mass.of(e)) * 0.8));
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            e.hasImpulse = true;
            if (e instanceof LivingEntity) Thrown.add(e, owner, v, 34, true, false);
        }
        if (Config.BREAK_BLOCKS.get()) dig(owner, level, at);
    }

    private static void dig(ServerPlayer owner, ServerLevel level, Vec3 at) {
        int r = (int) Math.ceil(HOLE) + 1;
        BlockPos o = BlockPos.containing(at);
        List<BlockPos> rim = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -r, -r), o.offset(r, r, r))) {
            // la orilla queda dispareja
            double d = Vec3.atCenterOf(q).distanceTo(at) + (q.hashCode() * 31 >>> 4 & 7) * 0.11;
            if (d > HOLE + 1.6 || !level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            BlockPos p = q.immutable();
            if (d > HOLE) {
                rim.add(p);
                continue;
            }
            float h = s.getDestroySpeed(level, p);
            if (h < 0f || h >= 50f || !Terrain.allowed(owner, p)) continue;
            // cofres y hornos sueltan lo que traen; lo demás solo desaparece, para no llenar el piso de objetos
            if (s.hasBlockEntity()) level.destroyBlock(p, true, owner);
            else level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : rim) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (!s.canSurvive(level, p)) level.destroyBlock(p, false, owner);
            else if (s.getBlock() instanceof FallingBlock) level.scheduleTick(p, s.getBlock(), 2);
        }
    }
}
