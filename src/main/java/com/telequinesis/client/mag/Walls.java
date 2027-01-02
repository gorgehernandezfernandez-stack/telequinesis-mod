package com.telequinesis.client.mag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.ModRegistry;
import com.telequinesis.client.CameraFx;
import com.telequinesis.client.ClientFx;
import com.telequinesis.fx.MetalFx;
import com.telequinesis.fx.MetalPath;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CMetal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;

/** El muro de hierro mientras sale del piso o se mete: una sola pieza que se desliza, con los mismos bloques que quedan al final. */
public final class Walls {
    private static final class Wall {
        final List<BlockPos> cells = new ArrayList<>();
        /** El bloque más bajo de cada columna: por ahí revienta el piso. */
        final List<BlockPos> feet = new ArrayList<>();
        boolean up;
        int age, tall, done;
    }

    private static final List<Wall> ALL = new ArrayList<>();
    private static final RandomSource RND = RandomSource.create();

    private Walls() {}

    static void clear() {
        ALL.clear();
    }

    /** Para las pruebas: cuántos muros se están moviendo. */
    public static int moving() {
        return ALL.size();
    }

    static void add(ClientLevel level, S2CMetal m) {
        BlockPos o = BlockPos.containing(m.at().add(0.01, 0.01, 0.01));
        Wall w = new Wall();
        w.up = m.a() == 1;
        Map<Long, BlockPos> low = new HashMap<>();
        int top = Integer.MIN_VALUE, bottom = Integer.MAX_VALUE;
        for (int k : m.ids()) {
            BlockPos p = o.offset((k >> 10 & 31) - 16, (k >> 5 & 31) - 16, (k & 31) - 16);
            w.cells.add(p);
            low.merge(BlockPos.asLong(p.getX(), 0, p.getZ()), p, (a, b) -> a.getY() <= b.getY() ? a : b);
            top = Math.max(top, p.getY());
            bottom = Math.min(bottom, p.getY());
        }
        if (w.cells.isEmpty()) return;
        w.feet.addAll(low.values());
        w.tall = top - bottom + 1;
        ALL.add(w);
        V3 at = new V3(m.at().x, m.at().y, m.at().z);
        CameraFx.shake(at, w.up ? 1.6f : 0.7f, 14, 24);
        for (BlockPos p : w.feet) MetalFx.burst(ClientFx.INSTANCE, new V3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), w.up ? 3 : 1);
    }

    static void tick(ClientLevel level) {
        ALL.removeIf(w -> {
            w.age++;
            int len = w.up ? MetalPath.WALL_UP : MetalPath.WALL_DOWN;
            if (w.age < len) {
                for (BlockPos p : w.feet) if (RND.nextInt(w.up ? 2 : 4) == 0) MetalFx.burst(ClientFx.INSTANCE, new V3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), 1);
                return false;
            }
            if (!w.up) return true;
            if (w.age == len) {
                BlockPos p = w.feet.get(w.feet.size() / 2);
                CameraFx.shake(new V3(p.getX(), p.getY(), p.getZ()), 1.3f, 10, 20);
            }
            // se deja de dibujar hasta que los bloques de verdad ya se ven, para que no parpadee
            boolean there = level.getBlockState(w.cells.get(0)).is(ModRegistry.PLATE.get());
            return there ? ++w.done > 10 : w.age > len + 30;
        });
    }

    /** Cuánto le falta para salir, en bloques. */
    private static float depth(Wall w, float pt) {
        float t = w.age + pt;
        if (w.up) {
            float x = Mth.clamp(t / MetalPath.WALL_UP, 0f, 1f);
            return (w.tall + 0.1f) * (1 - x) * (1 - x);
        }
        float x = Mth.clamp(t / MetalPath.WALL_DOWN, 0f, 1f);
        return (w.tall + 0.1f) * x * x;
    }

    public static void render(PoseStack ps, Vec3 eye, ClientLevel level, float pt) {
        if (ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.solid());
        BlockState s = ModRegistry.PLATE.get().defaultBlockState();
        for (Wall w : ALL) {
            float d = depth(w, pt), t = w.age + pt, shake = d > 0.02f ? 0.03f : 0f;
            ps.pushPose();
            ps.translate(-eye.x + Mth.sin(t * 5.1f) * shake, -eye.y - d, -eye.z + Mth.cos(t * 4.3f) * shake);
            for (BlockPos p : w.cells) {
                ps.pushPose();
                ps.translate(p.getX(), p.getY(), p.getZ());
                RND.setSeed(s.getSeed(p));
                mc.getBlockRenderer().renderBatched(s, p, level, ps, vc, false, RND, ModelData.EMPTY, RenderType.solid());
                ps.popPose();
            }
            ps.popPose();
        }
        buffers.endBatch(RenderType.solid());
    }
}
