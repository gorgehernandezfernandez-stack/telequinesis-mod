package com.telequinesis.core;

import com.telequinesis.ModRegistry;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sigue a lo que se lanzó para que, al chocar, el daño dependa de la velocidad. */
public final class Thrown {
    private static final List<Thrown> ALL = new ArrayList<>();
    private static final List<Thrown> NEW = new ArrayList<>();

    private final Entity e;
    private final ServerPlayer owner;
    private final Set<Integer> hit = new HashSet<>();
    private final boolean ballistic;
    /** Lo aventaron con ganas: el choque es a matar. */
    private final boolean smash;
    private Vec3 vel;
    private int left;
    private int age;

    private Thrown(Entity e, ServerPlayer owner, Vec3 vel, int ticks, boolean ballistic, boolean smash) {
        this.e = e;
        this.owner = owner;
        this.vel = vel;
        this.left = ticks;
        this.ballistic = ballistic;
        this.smash = smash;
    }

    /** @param ballistic true = vuela en parábola limpia, sin el frenado exagerado que el juego da a las criaturas. */
    public static void add(Entity e, ServerPlayer owner, Vec3 vel, int ticks, boolean ballistic, boolean smash) {
        // se puede llamar en medio de tickAll: aquí solo se marca, no se borra de la lista
        for (Thrown t : ALL) if (t.e == e) t.left = 0;
        NEW.removeIf(t -> t.e == e);
        NEW.add(new Thrown(e, owner, vel, ticks, ballistic, smash));
    }

    public static void tickAll() {
        ALL.removeIf(t -> !t.tick());
        ALL.addAll(NEW);
        NEW.clear();
    }

    public static void clear() {
        ALL.clear();
        NEW.clear();
    }

    private boolean tick() {
        if (e.isRemoved() || !e.isAlive() || --left <= 0 || Grip.isHeld(e)) return false;
        age++;
        double side = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        double impact = 0;
        if (e.horizontalCollision) impact = side;
        if (e.verticalCollision && Math.abs(vel.y) > 0.38) impact = Math.max(impact, Math.abs(vel.y));
        if (smash && impact > 0.3) impact = Math.max(impact, vel.length() * 0.85);
        if (impact > 0.40) {
            // las cosas frágiles se rompen y no lo detienen
            Vec3 c = Aim.center(e), way = vel.normalize();
            int broken = Terrain.shatter(owner, c.add(way.scale(0.7)), 1.2 + e.getBbWidth() * 0.5, 0.45f, 14);
            effect(c.add(way.scale(e.getBbWidth() * 0.5)), impact);
            boolean gone = hurt(e, impact, Gore.SPLAT, wall(c, way));
            if (gone || broken == 0 || impact < 0.9) return false;
            vel = vel.scale(0.62);
        } else if (e.onGround() && age > 2 && side < 0.3) {
            return false;
        }

        double speed = vel.length();
        if (speed > 0.55) {
            for (Entity o : e.level().getEntities(e, e.getBoundingBox().inflate(0.35).expandTowards(vel.scale(0.5)),
                    x -> x instanceof LivingEntity && x != owner && x.isAlive() && Aim.movable(x, owner))) {
                if (!hit.add(o.getId())) continue;
                Vec3 way = vel.normalize();
                effect(Aim.center(o), speed);
                if (!hurt(o, speed, Gore.BURST, way)) {
                    o.setDeltaMovement(o.getDeltaMovement().add(vel.scale(0.55)).add(0, 0.18, 0));
                    o.hurtMarked = true;
                    add(o, owner, o.getDeltaMovement(), 30, false, false);
                }
                vel = vel.scale(0.6);
                if (hurt(e, speed * 0.7, Gore.BURST, way)) return false;
            }
        }

        if (ballistic) {
            vel = new Vec3(vel.x * 0.985, vel.y * 0.985 - 0.045, vel.z * 0.985);
            e.setDeltaMovement(vel);
            e.hurtMarked = true;
            e.hasImpulse = true;
            e.fallDistance = 0f;
        } else {
            vel = e.getDeltaMovement();
        }
        return true;
    }

    /** Normal de lo que tiene enfrente, para embarrarlo ahí. */
    private Vec3 wall(Vec3 c, Vec3 way) {
        BlockHitResult hit = e.level().clip(new ClipContext(c, c.add(way.scale(2.0 + e.getBbWidth())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        return hit.getType() == HitResult.Type.MISS ? way.scale(-1) : Vec3.atLowerCornerOf(hit.getDirection().getNormal());
    }

    private boolean hurt(Entity who, double speed, Gore how, Vec3 dir) {
        if (!(who instanceof LivingEntity l)) return false;
        double dmg = Mth.clamp((speed - 0.32) * (smash ? 13.0 : 9.0), 0.5, 60.0);
        return Carnage.hit(owner, l, how, dmg, dir, (float) Mth.clamp(0.5 + speed * 0.35, 0.7, 1.9));
    }

    private void effect(Vec3 at, double speed) {
        float force = (float) Mth.clamp(speed * 0.9, 0.3, 2.4);
        Net.fx(owner.serverLevel(), FxType.IMPACT, e.getId(), at, vel, force);
        e.level().playSound(null, at.x, at.y, at.z, ModRegistry.S_HIT.get(), SoundSource.PLAYERS, 0.7f + force * 0.5f, 1.15f - force * 0.18f);
    }
}
