package com.telequinesis.client;

import com.telequinesis.fx.Fx;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.FxWorld;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lista de efectos vivos y su contacto con el mundo real (suelo, luz). */
public final class ClientFx implements FxWorld {
    public static final ClientFx INSTANCE = new ClientFx();
    private static final int MAX = 5000;

    private final List<Fx> list = new ArrayList<>();
    private final List<Fx> incoming = new ArrayList<>();
    private final Random random = new Random();

    private ClientFx() {}

    @Override
    public void add(Fx fx) {
        if (list.size() + incoming.size() < MAX) incoming.add(fx);
    }

    @Override
    public Random random() {
        return random;
    }

    void tick() {
        list.addAll(incoming);
        incoming.clear();
        for (Iterator<Fx> it = list.iterator(); it.hasNext(); ) if (!it.next().tick()) it.remove();
    }

    void render(FxCanvas c, float pt) {
        for (Fx f : list) f.render(c, pt);
    }

    void clear() {
        list.clear();
        incoming.clear();
    }

    boolean isEmpty() {
        return list.isEmpty();
    }

    private static BlockPos ground(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y + 0.5), Mth.floor(z));
        for (int i = 0; i < 9; i++) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.getCollisionShape(level, p).isEmpty()) return p.immutable();
            p.move(Direction.DOWN);
        }
        return null;
    }

    @Override
    public int groundMaterial(double x, double y, double z) {
        BlockPos p = ground(x, y, z);
        return p == null ? -1 : Block.getId(Minecraft.getInstance().level.getBlockState(p));
    }

    @Override
    public double groundY(double x, double y, double z) {
        BlockPos p = ground(x, y, z);
        if (p == null) return y - 8;
        ClientLevel level = Minecraft.getInstance().level;
        VoxelShape shape = level.getBlockState(p).getCollisionShape(level, p);
        return p.getY() + (shape.isEmpty() ? 1.0 : Math.min(1.0, shape.max(Direction.Axis.Y)));
    }

    @Override
    public float light(double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return 1f;
        BlockPos p = BlockPos.containing(x, y, z);
        float sky = level.getBrightness(LightLayer.SKY, p) / 15f * level.getSkyDarken(1f);
        float block = level.getBrightness(LightLayer.BLOCK, p) / 15f;
        float l = Math.max(sky, block);
        return 0.10f + 0.90f * (l / (4f - 3f * l));
    }
}
