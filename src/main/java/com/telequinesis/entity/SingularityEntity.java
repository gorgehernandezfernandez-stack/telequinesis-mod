package com.telequinesis.entity;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.core.Aim;
import com.telequinesis.core.Grip;
import com.telequinesis.core.Mass;
import com.telequinesis.core.Terrain;
import com.telequinesis.core.Thrown;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Un agujero negro en miniatura: atrae todo, se traga bloques sueltos y al final colapsa. */
public class SingularityEntity extends Entity {
    private static final EntityDataAccessor<Integer> PALETTE = SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> END = SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);

    public static final int LIFE = 150;
    public static final int CLOSING = 12;
    private static final double REACH = 13.0;
    private static final int MAX_BLOCKS = 42;

    @Nullable
    private ServerPlayer owner;
    private int eaten;

    public SingularityEntity(EntityType<? extends SingularityEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void setup(ServerPlayer owner, int palette) {
        this.owner = owner;
        entityData.set(PALETTE, palette);
    }

    public int getPalette() {
        return entityData.get(PALETTE);
    }

    /** Termina antes de tiempo. */
    public void collapseNow() {
        if (entityData.get(END) > tickCount + CLOSING) entityData.set(END, tickCount + CLOSING);
    }

    /** Radio del horizonte: nace, late y se encoge justo antes de reventar. */
    public float radius(float pt) {
        float t = tickCount + pt;
        float in = Math.min(1f, t / 16f);
        in = 1f - (1f - in) * (1f - in) * (1f - in);
        float left = Math.max(0f, entityData.get(END) - t);
        float out = Math.min(1f, left / CLOSING);
        return 0.85f * in * (0.12f + 0.88f * out * out) * (1f + 0.035f * (float) Math.sin(t * 0.55));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(PALETTE, 0);
        entityData.define(END, LIFE);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (owner == null || owner.isRemoved() || owner.level() != level()) {
            discard();
            return;
        }
        Vec3 c = Aim.center(this);
        if (tickCount >= entityData.get(END)) {
            collapse(c);
            return;
        }
        if (tickCount < 6) return;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(REACH), x -> Aim.movable(x, owner) && !Grip.isHeld(x))) {
            if (e instanceof DebrisEntity d && (d.getMode() == DebrisEntity.ORBIT || d.getMode() == DebrisEntity.HELD)) continue;
            Vec3 to = c.subtract(Aim.center(e));
            double dist = to.length();
            if (dist > REACH) continue;
            Vec3 n = to.scale(1 / Math.max(0.2, dist));
            // la gravedad crece al acercarse y todo cae girando
            double g = (0.035 + 0.62 / (dist + 1.3)) * (1.2 - Mass.strain(Mass.of(e)) * 0.62);
            Vec3 swirl = new Vec3(-n.z, 0, n.x).scale(g * 0.55);
            Vec3 v = e.getDeltaMovement().scale(0.90).add(n.scale(g)).add(swirl);
            if (dist < 1.4) v = v.scale(0.6);
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            e.fallDistance = 0f;
            if (dist < 1.9 && e instanceof LivingEntity l && tickCount % 8 == 0) {
                l.invulnerableTime = 0;
                l.hurt(ModRegistry.damage(level(), this, owner), (float) (4.0 * Config.DAMAGE.get()));
            } else if (dist < 1.2 && e instanceof DebrisEntity) {
                e.discard();
            }
        }
        if (tickCount % 3 == 0 && eaten < MAX_BLOCKS && tickCount < entityData.get(END) - 20) eatBlock(c);
    }

    private void eatBlock(Vec3 c) {
        if (owner == null || !Config.BREAK_BLOCKS.get()) return;
        ServerLevel level = (ServerLevel) level();
        for (int i = 0; i < 14; i++) {
            BlockPos p = BlockPos.containing(c.x + random.nextGaussian() * 3.4, c.y + random.nextGaussian() * 3.0 - 1.2, c.z + random.nextGaussian() * 3.4);
            BlockState s = level.getBlockState(p);
            if (!Terrain.rippable(level, p, s, 3f) || !Terrain.exposed(level, p) || !Terrain.allowed(owner, p)) continue;
            DebrisEntity d = Terrain.rip(owner, p, true);
            if (d != null) {
                d.suck();
                d.setDeltaMovement(c.subtract(d.position()).normalize().scale(0.12));
                eaten++;
            }
            return;
        }
    }

    private void collapse(Vec3 c) {
        ServerLevel level = (ServerLevel) level();
        Net.fx(level, FxType.COLLAPSE, getId(), c, Vec3.ZERO, 0.85f, getPalette());
        level.playSound(null, c.x, c.y, c.z, ModRegistry.S_COLLAPSE.get(), SoundSource.PLAYERS, 3f, 1f);
        double reach = 10;
        for (Entity e : level.getEntities(this, getBoundingBox().inflate(reach), x -> Aim.movable(x, owner))) {
            Vec3 out = Aim.center(e).subtract(c);
            double dist = out.length();
            if (dist > reach) continue;
            double k = 1 - dist / (reach + 2);
            Vec3 v = (dist < 0.3 ? new Vec3(0, 1, 0) : out.scale(1 / dist)).scale(2.6 * k * (1.15 - Mass.strain(Mass.of(e)) * 0.6)).add(0, 0.35 * k, 0);
            if (e instanceof DebrisEntity d) {
                if (d.getMode() != DebrisEntity.ORBIT && d.getMode() != DebrisEntity.HELD) d.release(owner, v, true);
                continue;
            }
            if (e instanceof LivingEntity l) {
                l.invulnerableTime = 0;
                l.hurt(ModRegistry.damage(level, this, owner), (float) (26 * k * Config.DAMAGE.get()));
            }
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            if (e instanceof LivingEntity && owner != null) Thrown.add(e, owner, v, 50, true);
        }
        if (owner != null) Terrain.shatter(owner, c, 7, 0.35f, 120);
        discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    /** No se guarda: si se cierra el mundo, desaparece. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
