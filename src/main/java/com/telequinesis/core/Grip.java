package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
    public boolean crushing;
    double dist;
    int ticks;
    /** Ticks de impulso antes de lanzar: lo jala hacia atrás. */
    int windup;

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
        return 2.1 + target.getBbWidth() * 0.6;
    }

    void scroll(int dir) {
        dist = Mth.clamp(dist + dir * (0.7 + dist * 0.06), minDist(), 26.0);
    }

    /** @return false si ya no se puede sostener. */
    boolean tick(PsiData data) {
        if (!target.isAlive() || target.isRemoved() || target.level() != owner.level()) return false;
        if (target.distanceToSqr(owner) > 60 * 60 || !HELD.contains(target)) return false;
        ticks++;
        sinceHit++;

        Vec3 look = owner.getLookAngle();
        double want = Math.max(dist, minDist());
        if (windup > 0) want = Math.max(minDist(), want - 1.6);
        Vec3 goal = owner.getEyePosition().add(look.scale(want)).add(0, -target.getBbHeight() * 0.5, 0);
        Vec3 diff = goal.subtract(target.position());

        // golpear contra el terreno mientras se balancea
        double speed = vel.length();
        travelled += speed;
        if (sinceHit > 8 && travelled > 1.4 && speed > 0.62 && (target.horizontalCollision || target.verticalCollision && Math.abs(vel.y) > 0.45)) {
            smash(speed);
        } else if (target.horizontalCollision || target.verticalCollision) {
            vel = vel.scale(0.55);
        }

        double damp = Mth.lerp(strain, 0.45, 0.80);
        double pull = Mth.lerp(strain, 0.34, 0.055);
        double max = Mth.lerp(strain, 2.3, 0.85);
        vel = vel.scale(damp).add(diff.scale(pull));
        if (vel.length() > max) vel = vel.normalize().scale(max);

        target.setDeltaMovement(vel);
        target.hurtMarked = true;
        target.hasImpulse = true;
        target.fallDistance = 0f;
        if (target instanceof Mob m) {
            m.getNavigation().stop();
            m.setTarget(null);
        }
        if (crushing) crush(data);
        return target.isAlive();
    }

    private void smash(double speed) {
        sinceHit = 0;
        travelled = 0;
        Vec3 at = Aim.center(target);
        float force = (float) Mth.clamp((speed - 0.4) * 1.5, 0.2, 2.0);
        if (target instanceof LivingEntity l) {
            l.invulnerableTime = 0;
            l.hurt(ModRegistry.damage(l.level(), null, owner), (float) ((speed - 0.35) * 8.0 * Config.DAMAGE.get()));
        }
        Net.fx(owner, FxType.IMPACT, at, vel, force, palette());
        owner.level().playSound(null, at.x, at.y, at.z, ModRegistry.S_HIT.get(), SoundSource.PLAYERS, 0.8f + force * 0.4f, 1.1f - force * 0.15f);
        Terrain.shatter(owner, at, 1.3 + target.getBbWidth() * 0.5, 0.45f, 12);
        vel = vel.scale(-0.22);
    }

    private void crush(PsiData data) {
        if (target instanceof LivingEntity l) {
            if (ticks % 5 == 0) {
                l.invulnerableTime = 0;
                l.hurt(ModRegistry.damage(l.level(), null, owner), (float) (2.0 * Config.DAMAGE.get()));
            }
        } else if (target instanceof DebrisEntity d && ticks % 4 == 0 && d.crumble()) {
            Net.fx(owner, FxType.IMPACT, Aim.center(d), Vec3.ZERO, 0.6f, palette());
        }
        if (ticks % 15 == 0) {
            owner.level().playSound(null, target.getX(), target.getY(), target.getZ(), ModRegistry.S_CRUSH.get(), SoundSource.PLAYERS, 0.8f, 0.9f + owner.getRandom().nextFloat() * 0.2f);
        }
    }

    private int palette() {
        PsiData d = PsiData.of(owner);
        return d == null ? 0 : d.palette;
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
        if (vel.length() > 0.55) Thrown.add(target, owner, vel, 45, false);
    }

    /** Lanza con fuerza hacia donde mira. */
    void launch() {
        HELD.remove(target);
        if (target.isRemoved()) return;
        Vec3 look = owner.getLookAngle();
        double v = Mth.lerp(strain, 3.4, 1.25);
        Vec3 out = look.scale(v).add(0, 0.10, 0);
        if (target instanceof DebrisEntity d) {
            d.release(owner, out, true);
        } else {
            target.setDeltaMovement(out);
            target.hurtMarked = true;
            target.hasImpulse = true;
            Thrown.add(target, owner, out, 70, true);
        }
        Net.fx(owner.serverLevel(), FxType.THROWN, target.getId(), target.position(), out, 0f, palette());
    }
}
