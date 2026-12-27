package com.telequinesis.entity;

import com.telequinesis.ModRegistry;
import com.telequinesis.core.Aim;
import com.telequinesis.core.Carnage;
import com.telequinesis.core.Gore;
import com.telequinesis.core.Terrain;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CMetal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

/** Rueda de terreno arrancada de una sola pieza. Se queda flotando mientras la sostienen y, al soltarla, cae y se deshace. */
public class ClodEntity extends Entity implements IEntityAdditionalSpawnData {
    public static final double MIN = 1.5, MAX = 4.5, GRAVITY = 0.042;

    /** Un bloque del pedazo, medido desde el centro de arriba. */
    public record Cell(byte x, byte y, byte z, BlockState state) {}

    private List<Cell> cells = List.of();
    private float radius = 2f;
    @Nullable
    private ServerPlayer owner;
    private boolean free;
    private int left = 260, alone;
    private Vec3 goal;
    private final Set<Integer> hit = new HashSet<>();

    /** Para el dibujo: lo que ya se calculó de este pedazo. */
    public Object baked;

    public ClodEntity(EntityType<? extends ClodEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    // ------------------------------------------------------------------ cómo se corta

    /** Qué bloque queda al centro si se arranca a donde está mirando. Nunca tan cerca que se quede sin piso bajo los pies. */
    @Nullable
    public static BlockPos aim(Player p, double r) {
        BlockHitResult h = Aim.block(p, 26);
        if (h.getType() != HitResult.Type.BLOCK) return null;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos c = h.getBlockPos();
        double dx = c.getX() + 0.5 - p.getX(), dz = c.getZ() + 0.5 - p.getZ(), d = Math.sqrt(dx * dx + dz * dz), need = r + 1.3;
        if (d >= need || Math.abs(c.getY() + 1 - p.getY()) > r + 2) return c;
        if (d < 0.6) {
            double a = Math.toRadians(p.getYRot());
            dx = -Math.sin(a);
            dz = Math.cos(a);
            d = 1;
        }
        int x = Mth.floor(p.getX() + dx / d * need), z = Mth.floor(p.getZ() + dz / d * need), y = surface(p.level(), m, x, c.getY(), z);
        return y == Integer.MIN_VALUE ? c : new BlockPos(x, y, z);
    }

    /** Los bloques de un tazón redondo alrededor de esa columna; más hondo al centro. */
    public static List<Cell> scoop(Level level, BlockPos c, double r) {
        List<Cell> out = new ArrayList<>();
        int n = (int) Math.ceil(r);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
                double q = Math.sqrt(x * x + z * z) / (r + 0.25);
                if (q > 1) continue;
                int top = surface(level, p, c.getX() + x, c.getY(), c.getZ() + z);
                if (top == Integer.MIN_VALUE) continue;
                int deep = 1 + (int) Math.round((r * 0.62 - 0.1) * (1 - q * q));
                for (int k = -1; k < deep; k++) {
                    p.set(c.getX() + x, top - k, c.getZ() + z);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) continue;
                    // arriba de todo: el pasto y las flores también se van
                    if (k < 0 && !s.getCollisionShape(level, p).isEmpty()) continue;
                    float h = s.getDestroySpeed(level, p);
                    if (h < 0f || h > 50f) continue;
                    out.add(new Cell((byte) x, (byte) (top - k - c.getY()), (byte) z, s));
                }
            }
        }
        return out;
    }

    /** Altura del suelo de esa columna, cerca de {@code y}. */
    private static int surface(Level level, BlockPos.MutableBlockPos p, int x, int y, int z) {
        for (int k = 2; k >= -3; k--) {
            p.set(x, y + k, z);
            if (!level.getBlockState(p).isCollisionShapeFullBlock(level, p)) continue;
            p.set(x, y + k + 1, z);
            if (!level.getBlockState(p).isCollisionShapeFullBlock(level, p)) return y + k;
        }
        return Integer.MIN_VALUE;
    }

    public void setup(ServerPlayer owner, List<Cell> cells, float radius) {
        this.owner = owner;
        this.cells = List.copyOf(cells);
        this.radius = radius;
    }

    public List<Cell> cells() {
        return cells;
    }

    public float radius() {
        return radius;
    }

    // ------------------------------------------------------------------ control

    /** Lo jala hacia ese punto; hay que pedirlo en cada tick. */
    public void pull(Vec3 to) {
        goal = to;
        alone = 0;
    }

    /** Toma vuelo hacia atrás antes de salir. */
    public void wind(ServerPlayer p) {
        goal = position().subtract(p.getLookAngle().scale(1.1)).add(0, 0.5, 0);
        alone = -20;
    }

    public void launch(Vec3 vel) {
        free = true;
        goal = null;
        setDeltaMovement(vel);
        hurtMarked = true;
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (cells.isEmpty() || --left <= 0) {
            smash(position());
            return;
        }
        if (!free) {
            if (owner == null || owner.isRemoved() || ++alone > 12) {
                launch(Vec3.ZERO);
                return;
            }
            left = 260;
            if (goal != null) {
                Vec3 v = getDeltaMovement().scale(0.62).add(goal.subtract(position()).scale(0.085));
                if (v.length() > 1.6) v = v.normalize().scale(1.6);
                setDeltaMovement(v);
            }
            setPos(position().add(getDeltaMovement()));
            return;
        }
        Vec3 v = getDeltaMovement(), p = position();
        double speed = v.length();
        if (speed > 0.05) {
            Vec3 d = v.scale(1 / speed);
            // la orilla llega antes que el centro
            BlockHitResult h = level().clip(new ClipContext(p, p.add(d.scale(speed + radius * 0.55)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            crush(v);
            if (h.getType() == HitResult.Type.BLOCK) {
                smash(h.getLocation());
                return;
            }
        }
        setPos(p.add(v));
        setDeltaMovement(v.x * 0.995, v.y - GRAVITY, v.z * 0.995);
        if (getY() < level().getMinBuildHeight() - 30) discard();
    }

    /** Todo el que esté en el camino. */
    private void crush(Vec3 v) {
        if (owner == null) return;
        AABB box = AABB.ofSize(position(), radius * 2, radius * 1.4, radius * 2).expandTowards(v);
        for (Entity e : level().getEntities(this, box, x -> x instanceof LivingEntity && Aim.movable(x, owner) && !hit.contains(x.getId()))) {
            if (Aim.center(e).distanceTo(position()) > radius + 1.2 + v.length()) continue;
            hit.add(e.getId());
            Vec3 n = v.normalize();
            if (Carnage.hit(owner, (LivingEntity) e, Gore.BURST, 26 + 9 * radius + 14 * v.length(), n, 1.1f, true)) continue;
            e.setDeltaMovement(n.scale(1.2).add(0, 0.35, 0));
            e.hurtMarked = true;
        }
    }

    private void smash(Vec3 at) {
        ServerLevel level = (ServerLevel) level();
        Net.metal(level, at, S2CMetal.of(S2CMetal.Kind.SMASH, owner == null ? -1 : owner.getId(), getId(), 0, 0, at, getDeltaMovement(), radius, 0f));
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_SLAM.get(), SoundSource.BLOCKS, 1.6f + radius * 0.3f, 0.75f);
        level.playSound(null, at.x, at.y, at.z, ModRegistry.S_RIP.get(), SoundSource.BLOCKS, 1.6f, 0.65f);
        if (owner != null) {
            Terrain.shatter(owner, at, radius * 0.8, 0.45f, 40);
            double reach = radius + 2.6;
            for (Entity e : level.getEntities(this, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), x -> x instanceof LivingEntity && Aim.movable(x, owner) && !hit.contains(x.getId()))) {
                double k = 1 - Aim.center(e).distanceTo(at) / (reach + 0.8);
                if (k <= 0) continue;
                Vec3 n = Aim.center(e).subtract(at).add(0, 0.8, 0).normalize();
                if (Carnage.hit(owner, (LivingEntity) e, Gore.BURST, (18 + 11 * radius) * k, n, 1f, true)) continue;
                e.setDeltaMovement(n.scale(0.4 + 0.9 * k));
                e.hurtMarked = true;
            }
        }
        discard();
    }

    // ------------------------------------------------------------------ red y guardado

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeFloat(radius);
        buf.writeVarInt(cells.size());
        for (Cell c : cells) {
            buf.writeByte(c.x);
            buf.writeByte(c.y);
            buf.writeByte(c.z);
            buf.writeVarInt(Block.getId(c.state));
        }
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        radius = buf.readFloat();
        int n = Mth.clamp(buf.readVarInt(), 0, 1024);
        List<Cell> in = new ArrayList<>(n);
        for (int i = 0; i < n; i++) in.add(new Cell(buf.readByte(), buf.readByte(), buf.readByte(), Block.stateById(buf.readVarInt())));
        cells = in;
    }

    @Override
    protected void defineSynchedData() {}

    /** Si el mundo se cierra con el pedazo en el aire, al volver ya no está. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(radius + 1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 128 * 128;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
