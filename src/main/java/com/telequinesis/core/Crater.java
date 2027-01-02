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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Donde cae el meteoro no queda nada. */
final class Crater {
    /** Bloques que se quitan por tick: un hoyo enorme se abre de adentro hacia afuera en vez de trabar el juego. */
    private static final int PER_TICK = 1400;
    private static final List<Dig> DIGS = new ArrayList<>();

    private record Dig(ServerPlayer owner, ServerLevel level, Vec3 at, double hole, BlockPos.MutableBlockPos q, long[] order, int[] next, List<BlockPos> edge) {}

    private Crater() {}

    static void blow(ServerPlayer owner, ServerLevel level, Vec3 at, double size) {
        double hole = Math.min(Config.MAX_HOLE.get(), Math.max(2, 5.6 * size)), hurt = hole * 1.3 + 5.7;
        Net.metal(level, at, S2CMetal.of(S2CMetal.Kind.METEOR, owner.getId(), 0, 0, 0, at, Vec3.ZERO, (float) hole, 0f));
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_CRASH.get(), SoundSource.PLAYERS, 5f, 0.85f);
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_BOOM.get(), SoundSource.PLAYERS, 3f, 0.6f);
        for (Entity e : level.getEntities(owner, AABB.ofSize(at, hurt * 2, hurt * 2, hurt * 2), x -> Aim.movable(x, owner) && !Grip.isHeld(x))) {
            double d = Aim.center(e).distanceTo(at), k = 1 - d / hurt;
            if (k <= 0) continue;
            Vec3 out = Aim.center(e).subtract(at).add(0, 1.2, 0).normalize();
            if (e instanceof LivingEntity l && Carnage.hit(owner, l, d < hole * 0.9 ? Gore.MIST : Gore.BURST, 8 + 190 * k * k, out, (float) (0.8 + k), true)) continue;
            Vec3 v = out.scale(0.5 + 2.4 * k * (1.2 - Mass.strain(Mass.of(e)) * 0.8));
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            e.hasImpulse = true;
            if (e instanceof LivingEntity) Thrown.add(e, owner, v, 34, true, false);
        }
        if (Config.BREAK_BLOCKS.get()) dig(owner, level, at, hole);
    }

    private static void dig(ServerPlayer owner, ServerLevel level, Vec3 at, double hole) {
        int r = (int) Math.ceil(hole) + 1;
        BlockPos o = BlockPos.containing(at);
        int low = Math.max(-r, level.getMinBuildHeight() - o.getY()), high = Math.min(r, level.getMaxBuildHeight() - 1 - o.getY());
        List<Long> all = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, low, -r), o.offset(r, high, r))) {
            // la orilla queda dispareja
            double d = Math.sqrt(q.distToCenterSqr(at)) + (q.hashCode() * 31 >>> 4 & 7) * 0.11;
            // en los bits altos va la distancia, para ordenarlos de adentro hacia afuera
            if (d <= hole) all.add((long) (d * 64) << 32 | (q.getX() - o.getX() + 512L) << 20 | (q.getY() - o.getY() + 512L) << 10 | q.getZ() - o.getZ() + 512L);
        }
        long[] order = all.stream().mapToLong(Long::longValue).sorted().toArray();
        Dig job = new Dig(owner, level, at, hole, o.mutable(), order, new int[2], new ArrayList<>());
        if (!step(job)) DIGS.add(job);
    }

    static void tickAll() {
        DIGS.removeIf(Crater::step);
    }

    static void clear() {
        DIGS.clear();
    }

    /** @return true cuando ya terminó */
    private static boolean step(Dig j) {
        BlockPos o = BlockPos.containing(j.at);
        int budget = PER_TICK;
        while (j.next[0] < j.order.length && budget > 0) {
            long k = j.order[j.next[0]++];
            BlockPos q = j.q.set(o.getX() + (int) (k >> 20 & 1023) - 512, o.getY() + (int) (k >> 10 & 1023) - 512, o.getZ() + (int) (k & 1023) - 512);
            if (!j.level.isLoaded(q)) continue;
            BlockState s = j.level.getBlockState(q);
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            BlockPos p = q.immutable();
            float h = s.getDestroySpeed(j.level, p);
            if (h < 0f || h >= 50f || !Terrain.allowed(j.owner, p)) continue;
            budget--;
            // cofres y hornos sueltan lo que traen; lo demás solo desaparece, para no llenar el piso de objetos
            if (s.hasBlockEntity()) j.level.destroyBlock(p, true, j.owner);
            else j.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if ((k >> 32) / 64.0 > j.hole - 1.9) j.edge.add(p);
        }
        while (j.next[0] >= j.order.length && j.next[1] < j.edge.size() && budget > 0) {
            Terrain.settle(j.owner, j.edge.get(j.next[1]++));
            budget--;
        }
        return j.next[0] >= j.order.length && j.next[1] >= j.edge.size();
    }
}
