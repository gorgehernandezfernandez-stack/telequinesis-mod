package com.telequinesis.entity;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.core.Aim;
import com.telequinesis.core.Carnage;
import com.telequinesis.core.Gore;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Un bloque arrancado del mundo: flota, gira, orbita, se lanza y, si cae despacio, vuelve a ser bloque. */
public class DebrisEntity extends Entity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(DebrisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(DebrisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(DebrisEntity.class, EntityDataSerializers.INT);

    public static final int FREE = 0, HELD = 1;

    /** true = salió del terreno, así que nunca debe perderse: se vuelve a colocar o suelta su objeto. */
    private boolean real;
    private boolean thrown;
    private int freeTicks;
    private int stress;
    @Nullable
    private ServerPlayer user;

    // giro solo visual (cliente)
    public float spin, spinO;

    public DebrisEntity(EntityType<? extends DebrisEntity> type, Level level) {
        super(type, level);
    }

    public void setup(BlockState s, boolean real, ServerPlayer user) {
        entityData.set(STATE, Block.getId(s));
        this.real = real;
        this.user = user;
    }

    public BlockState getState() {
        return Block.stateById(entityData.get(STATE));
    }

    public int getMode() {
        return entityData.get(MODE);
    }

    public int getOwnerId() {
        return entityData.get(OWNER);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STATE, Block.getId(Blocks.STONE.defaultBlockState()));
        entityData.define(MODE, FREE);
        entityData.define(OWNER, -1);
    }

    // ------------------------------------------------------------------ control

    public void hold(ServerPlayer p) {
        user = p;
        thrown = false;
        entityData.set(OWNER, p.getId());
        entityData.set(MODE, HELD);
        setNoGravity(true);
    }

    public void release(@Nullable ServerPlayer p, Vec3 vel, boolean hard) {
        user = p;
        thrown = hard;
        freeTicks = 0;
        noPhysics = false;
        setNoGravity(false);
        entityData.set(MODE, FREE);
        setDeltaMovement(vel);
        hurtMarked = true;
    }

    public boolean isReal() {
        return real;
    }

    /** Comprimir un bloque lo hace polvo poco a poco. */
    public boolean crumble() {
        if (++stress < 5) {
            level().levelEvent(2001, blockPosition(), Block.getId(getState()));
            return false;
        }
        shatter();
        return true;
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            spinO = spin;
            float rate = getMode() == HELD ? 1.6f : (float) Math.min(26, getDeltaMovement().length() * 15);
            spin += rate;
        }
        if (getMode() == HELD) {
            if (level().isClientSide) return;
            if (user == null || user.isRemoved()) release(null, Vec3.ZERO, false);
            move(MoverType.SELF, getDeltaMovement());
        } else {
            tickFree();
        }
    }

    private void tickFree() {
        freeTicks++;
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.045, 0));
        Vec3 before = getDeltaMovement();
        move(MoverType.SELF, before);
        setDeltaMovement(getDeltaMovement().scale(0.99));
        if (level().isClientSide) return;

        double speed = before.length();
        if (speed > 0.45 && (thrown || before.y < -0.5) && strike(before, speed)) return;

        if (horizontalCollision || verticalCollision) {
            if (thrown && speed > 0.8) {
                Vec3 at = position().add(0, getBbHeight() * 0.5, 0);
                effect(at, before, speed);
                shatter();
            } else if (onGround() || freeTicks > 60) {
                settle();
            }
        } else if (freeTicks > 500) {
            settle();
        }
    }

    /** Golpea criaturas en el camino. */
    private boolean strike(Vec3 vel, double speed) {
        AABB box = getBoundingBox().expandTowards(vel).inflate(0.15);
        boolean any = false;
        for (Entity e : level().getEntities(this, box, x -> x instanceof LivingEntity && x != user && x.isAlive() && !x.isSpectator() && (user == null || Aim.movable(x, user)))) {
            LivingEntity l = (LivingEntity) e;
            any = true;
            float hard = Mth.clamp(getState().getDestroySpeed(level(), blockPosition()), 0.3f, 6f);
            double dmg = 4 + speed * (5.0 + hard * 1.4);
            if (user != null) {
                if (Carnage.hit(user, l, Gore.BURST, dmg, vel.normalize(), 1.2f)) continue;
            } else {
                l.hurt(ModRegistry.damage(level(), this, null), (float) (dmg * Config.DAMAGE.get()));
            }
            l.setDeltaMovement(l.getDeltaMovement().add(vel.scale(0.45)).add(0, 0.16, 0));
            l.hurtMarked = true;
        }
        if (any && thrown) {
            effect(position().add(0, getBbHeight() * 0.5, 0), vel, speed);
            shatter();
            return true;
        }
        return false;
    }

    private void effect(Vec3 at, Vec3 vel, double speed) {
        float force = (float) Mth.clamp(speed * 0.6, 0.3, 1.7);
        Net.fx((ServerLevel) level(), FxType.IMPACT, getId(), at, vel, force);
        level().playSound(null, at.x, at.y, at.z, ModRegistry.S_HIT.get(), SoundSource.BLOCKS, 1f, 0.75f + random.nextFloat() * 0.2f);
    }

    /** Se hace pedazos; si era un bloque real, suelta su objeto. */
    private void shatter() {
        level().levelEvent(2001, blockPosition(), Block.getId(getState()));
        dropBlock();
        discard();
    }

    /** Vuelve a colocarse en el mundo. */
    private void settle() {
        if (real) {
            BlockPos pos = blockPosition();
            BlockState s = getState();
            for (int i = 0; i < 3 && !level().getBlockState(pos).canBeReplaced(); i++) pos = pos.above();
            if (level().getBlockState(pos).canBeReplaced() && s.canSurvive(level(), pos) && level().setBlock(pos, s, 3)) {
                level().levelEvent(2001, pos, Block.getId(s));
                real = false;
            } else {
                dropBlock();
            }
        } else {
            level().levelEvent(2001, blockPosition(), Block.getId(getState()));
        }
        discard();
    }

    private void dropBlock() {
        if (!real) return;
        real = false;
        ItemStack stack = new ItemStack(getState().getBlock());
        if (!stack.isEmpty()) Block.popResource(level(), blockPosition(), stack);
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
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("State", Block.getId(getState()));
        tag.putBoolean("Real", real);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(STATE, tag.getInt("State"));
        real = tag.getBoolean("Real");
        entityData.set(MODE, FREE);
        setNoGravity(false);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
