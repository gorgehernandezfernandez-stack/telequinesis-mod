package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.fx.Fx;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.FxWorld;
import com.telequinesis.fx.Palette;
import com.telequinesis.fx.Shapes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lista de efectos vivos y su contacto con el mundo real (suelo, luz). */
public final class ClientFx implements FxWorld {
    public static final ClientFx INSTANCE = new ClientFx();
    private static final int MAX = 5000;

    private final List<Fx> list = new ArrayList<>();
    private final List<Fx> incoming = new ArrayList<>();
    private final Random random = new Random();
    /** Grietas abiertas, por el número con que se le piden al juego. */
    private final Map<Integer, Crack> cracks = new HashMap<>();

    private static final class Crack {
        BlockPos at;
        int stage, left;
    }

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
        Shapes.Chunk.floorLife = Config.floorTicks();
        list.addAll(incoming);
        incoming.clear();
        for (Iterator<Fx> it = list.iterator(); it.hasNext(); ) if (!it.next().tick()) it.remove();
        mend();
    }

    /** El juego deja las grietas 20 segundos; aquí se cierran junto con todo lo demás. */
    private void mend() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || cracks.isEmpty()) return;
        for (Iterator<Map.Entry<Integer, Crack>> it = cracks.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Crack> e = it.next();
            Crack c = e.getValue();
            c.left--;
            if (c.left <= 0) {
                level.destroyBlockProgress(e.getKey(), c.at, -1);
                it.remove();
            } else if (c.left < 9 && c.stage > c.left) {
                c.stage = c.left;
                level.destroyBlockProgress(e.getKey(), c.at, c.stage);
            }
        }
    }

    /** Para las pruebas: cuántos bloques están agrietados. */
    public int crackCount() {
        return cracks.size();
    }

    void render(FxCanvas c, float pt) {
        for (Fx f : list) f.render(c, pt);
    }

    void clear() {
        list.clear();
        incoming.clear();
        cracks.clear();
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

    @Override
    public int groundColor(double x, double y, double z) {
        BlockPos p = ground(x, y, z);
        ClientLevel level = Minecraft.getInstance().level;
        if (p == null || level == null) return 0xB8AEA2;
        int c = level.getBlockState(p).getMapColor(level, p).col;
        // el pasto levanta tierra, no polvo verde
        if (level.getBlockState(p).is(Blocks.GRASS_BLOCK)) c = 0x8A6A4A;
        return c == 0 ? 0xB8AEA2 : Palette.mix(c, 0xD8D2C8, 0.32f);
    }

    @Override
    public void crack(double x, double y, double z, double radius, float force) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        int r = (int) Math.ceil(radius), cx = Mth.floor(x), cy = Mth.floor(y), cz = Mth.floor(z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = -r; i <= r; i++) {
            for (int j = -Math.min(r, 2); j <= Math.min(r, 2); j++) {
                for (int k = -r; k <= r; k++) {
                    p.set(cx + i, cy + j, cz + k);
                    double dx = p.getX() + 0.5 - x, dy = p.getY() + 0.5 - y, dz = p.getZ() + 0.5 - z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > radius + 0.4) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || s.getCollisionShape(level, p).isEmpty() || s.getDestroySpeed(level, p) < 0) continue;
                    int stage = Math.round((float) (9 * force * (1 - 0.72 * d / (radius + 0.4)) + random.nextFloat() * 2 - 1));
                    if (stage < 1 || !exposed(level, p)) continue;
                    // las grietas del juego, con un número propio por bloque para que no se borren entre sí
                    int id = -1 - (p.hashCode() & 0x3FFFFFFF);
                    Crack c = cracks.computeIfAbsent(id, q -> new Crack());
                    c.at = p.immutable();
                    c.stage = Math.min(9, stage);
                    c.left = Config.floorTicks();
                    level.destroyBlockProgress(id, c.at, c.stage);
                }
            }
        }
    }

    /** Los que están tapados por todos lados no se ven: agrietarlos solo haría más lento el juego. */
    private static boolean exposed(ClientLevel level, BlockPos p) {
        for (Direction d : Direction.values()) {
            BlockPos q = p.relative(d);
            if (!level.getBlockState(q).isSolidRender(level, q)) return true;
        }
        return false;
    }
}
