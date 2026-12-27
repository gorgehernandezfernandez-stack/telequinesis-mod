package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que el jugador trae agarrado con la mente. Se mueve como un resorte con amortiguación:
 * lo ligero responde al instante; lo pesado tarda, se pasa de largo y arrastra.
 */
public final class Grip {
    private static final Set<Entity> HELD = Collections.newSetFromMap(new WeakHashMap<>());

    public final Entity target;
    public final double mass;
    public final float strain;
    double dist;
    int ticks;
    /** Punto fijo donde se queda mientras se le hace algo; null = sigue la mirada. */
    @Nullable
    Vec3 anchor;
    /** El movimiento lo decide otro (cuando lo azotan). */
    boolean scripted;
    /** Lo acerca para verlo bien mientras lo abre. */
    boolean close;
    /** Ticks jalándolo hacia atrás antes de lanzarlo. */
    int windup;
    /** Lo agarró para quitarle la armadura. */
    boolean strip;

    private final ServerPlayer owner;
    private Vec3 vel;
    private double travelled;
    private int sinceHit = 20;

    Grip(ServerPlayer owner, Entity target, double dist) {
        this.owner = owner;
        this.target = target;
        this.mass = Mass.of(target);
        this.strain = Mass.strain(mass);
        this.dist = dist;
        this.vel = target.getDeltaMovement().scale(0.3);
        target.stopRiding();
        target.ejectPassengers();
        if (target instanceof DebrisEntity d) d.hold(owner);
        HELD.add(target);
    }

    public static boolean isHeld(Entity e) {
        return HELD.contains(e);
    }

    double minDist() {
        return 2.3 + target.getBbWidth() * 0.6;
    }

    void scroll(int dir) {
        dist = Mth.clamp(dist + dir * (0.7 + dist * 0.06), minDist(), 28.0);
    }

    /** Que no ataque, no camine y no explote mientras está agarrado. */
    static void calm(Entity e) {
        if (e instanceof Mob m) {
            m.getNavigation().stop();
            m.setTarget(null);
        }
        if (e instanceof Creeper c) c.setSwellDir(-1);
        e.fallDistance = 0f;
    }

    /** @return false si ya no se puede sostener. */
    boolean tick() {
        if (!target.isAlive() || target.isRemoved() || target.level() != owner.level()) return false;
        if (target.distanceToSqr(owner) > 64 * 64 || !HELD.contains(target)) return false;
        ticks++;
        sinceHit++;
        calm(target);
        if (scripted) return true;

        Vec3 goal;
        if (anchor != null) {
            goal = anchor;
        } else {
            Vec3 look = owner.getLookAngle();
            double want = Math.max(dist, minDist());
            if (close) {
                dist += (2.9 + target.getBbWidth() * 1.2 - dist) * 0.14;
                want = Math.max(dist, minDist());
            }
            if (windup > 0) want = Math.max(minDist(), want * 0.55);
            goal = owner.getEyePosition().add(look.scale(want)).add(0, -target.getBbHeight() * 0.5 + (windup > 0 ? 0.7 : 0), 0);
        }
        Vec3 diff = goal.subtract(target.position());

        // golpear contra el terreno mientras se balancea
        double speed = vel.length();
        travelled += speed;
        if (anchor == null && sinceHit > 8 && travelled > 1.4 && speed > 0.62 && (target.horizontalCollision || target.verticalCollision && Math.abs(vel.y) > 0.45)) {
            if (smash(speed)) return false;
        } else if (target.horizontalCollision || target.verticalCollision) {
            vel = vel.scale(0.55);
        }

        double damp = Mth.lerp(strain, 0.45, 0.80);
        double pull = Mth.lerp(strain, 0.34, 0.075);
        double max = Mth.lerp(strain, 2.3, 0.95);
        if (anchor != null) {
            damp = 0.5;
            pull = 0.22;
        }
        vel = vel.scale(damp).add(diff.scale(pull));
        if (vel.length() > max) vel = vel.normalize().scale(max);

        target.setDeltaMovement(vel);
        target.hurtMarked = true;
        target.hasImpulse = true;
        return target.isAlive();
    }

    /** @return true si se murió del golpe. */
    private boolean smash(double speed) {
        sinceHit = 0;
        travelled = 0;
        Vec3 at = Aim.center(target);
        float force = (float) Mth.clamp((speed - 0.4) * 1.5, 0.3, 2.0);
        Vec3 out = vel.normalize().scale(-1);
        Net.fx(owner, FxType.IMPACT, at, vel, force);
        owner.level().playSound(null, at.x, at.y, at.z, ModRegistry.S_HIT.get(), SoundSource.PLAYERS, 0.8f + force * 0.4f, 1.1f - force * 0.15f);
        Terrain.shatter(owner, at, 1.3 + target.getBbWidth() * 0.5, 0.45f, 12);
        vel = vel.scale(-0.22);
        return target instanceof LivingEntity l && Carnage.hit(owner, l, Gore.SPLAT, (speed - 0.3) * 11.0, out, 1f);
    }

    /** Se quedó sin nada: el agarre termina sin soltarlo con inercia. */
    void drop() {
        HELD.remove(target);
    }

    /** Suelta conservando la inercia que traía. */
    void release() {
        HELD.remove(target);
        if (target.isRemoved()) return;
        if (target instanceof DebrisEntity d) {
            d.release(owner, vel, false);
            return;
        }
        target.setDeltaMovement(vel);
        target.hurtMarked = true;
        if (vel.length() > 0.55) Thrown.add(target, owner, vel, 45, false, false);
    }

    /** Lo avienta con todo hacia donde mira. */
    Vec3 launch() {
        HELD.remove(target);
        Vec3 look = owner.getLookAngle();
        double v = Mth.lerp(strain, 3.9, 1.9);
        Vec3 out = look.scale(v).add(0, 0.05, 0);
        if (target.isRemoved()) return out;
        if (target instanceof DebrisEntity d) {
            d.release(owner, out, true);
        } else {
            target.setDeltaMovement(out);
            target.hurtMarked = true;
            target.hasImpulse = true;
            Thrown.add(target, owner, out, 80, true, true);
        }
        Net.fx(owner.serverLevel(), FxType.THROWN, target.getId(), target.position(), out, 0f);
        return out;
    }
}
