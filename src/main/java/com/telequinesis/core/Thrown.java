package com.telequinesis.core;

import com.telequinesis.Config;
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
import net.minecraft.world.phys.Vec3;

/** Sigue a lo que se lanzó para que, al chocar, el daño dependa de la velocidad. */
public final class Thrown {
    private static final List<Thrown> ALL = new ArrayList<>();
    private static final List<Thrown> NEW = new ArrayList<>();

    private final Entity e;
    private final ServerPlayer owner;
    private final Set<Integer> hit = new HashSet<>();
    private final boolean ballistic;
    private Vec3 vel;
    private int left;
    private int age;

    private Thrown(Entity e, ServerPlayer owner, Vec3 vel, int ticks, boolean ballistic) {
        this.e = e;
        this.owner = owner;
        this.vel = vel;
        this.left = ticks;
        this.ballistic = ballistic;
    }

    /** @param ballistic true = vuela en parábola limpia, sin el frenado exagerado que el juego da a las criaturas. */
    public static void add(Entity e, ServerPlayer owner, Vec3 vel, int ticks, boolean ballistic) {
        // se puede llamar en medio de tickAll: aquí solo se marca, no se borra de la lista
        for (Thrown t : ALL) if (t.e == e) t.left = 0;
        NEW.removeIf(t -> t.e == e);
        NEW.add(new Thrown(e, owner, vel, ticks, ballistic));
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
        if (impact > 0.40) {
            // las cosas frágiles se rompen y no lo detienen
            int broken = Terrain.shatter(owner, Aim.center(e).add(vel.normalize().scale(0.7)), 1.2 + e.getBbWidth() * 0.5, 0.45f, 14);
            hurt(e, impact);
            effect(Aim.center(e), impact);
            if (broken == 0 || impact < 0.9) return false;
            vel = vel.scale(0.62);
        } else if (e.onGround() && age > 2 && side < 0.3) {
            return false;
        }

        double speed = vel.length();
        if (speed > 0.55) {
            for (Entity o : e.level().getEntities(e, e.getBoundingBox().inflate(0.35).expandTowards(vel.scale(0.5)),
                    x -> x instanceof LivingEntity && x != owner && x.isAlive() && !x.isSpectator())) {
                if (!hit.add(o.getId())) continue;
                hurt(o, speed);
                hurt(e, speed * 0.7);
                o.setDeltaMovement(o.getDeltaMovement().add(vel.scale(0.55)).add(0, 0.18, 0));
                o.hurtMarked = true;
                effect(Aim.center(o), speed);
                add(o, owner, o.getDeltaMovement(), 30, false);
                vel = vel.scale(0.6);
            }
        }

        if (ballistic) {
            vel = new Vec3(vel.x * 0.985, vel.y * 0.985 - 0.055, vel.z * 0.985);
            e.setDeltaMovement(vel);
            e.hurtMarked = true;
            e.hasImpulse = true;
            e.fallDistance = 0f;
        } else {
            vel = e.getDeltaMovement();
        }
        return true;
    }

    private void hurt(Entity who, double speed) {
        if (!(who instanceof LivingEntity l)) return;
        l.invulnerableTime = 0;
        float dmg = (float) (Mth.clamp((speed - 0.32) * 8.5, 0.5, 42.0) * Config.DAMAGE.get());
        l.hurt(ModRegistry.damage(l.level(), null, owner), dmg);
    }

    private void effect(Vec3 at, double speed) {
        float force = (float) Mth.clamp(speed * 0.9, 0.3, 2.2);
        PsiData d = PsiData.of(owner);
        Net.fx(owner.serverLevel(), FxType.IMPACT, e.getId(), at, vel, force, d == null ? 0 : d.palette);
        e.level().playSound(null, at.x, at.y, at.z, ModRegistry.S_HIT.get(), SoundSource.PLAYERS, 0.7f + force * 0.5f, 1.15f - force * 0.18f);
    }
}
