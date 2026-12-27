package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.entity.DebrisEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Qué hay frente al jugador. */
public final class Aim {
    private Aim() {}

    /** Cosas que la mente puede mover. */
    public static boolean movable(Entity e, Player user) {
        if (e == user || e.isRemoved() || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof Player p) {
            return Config.GRAB_PLAYERS.get() && !p.getAbilities().instabuild && user.canHarmPlayer(p);
        }
        if (e instanceof EnderDragon) return false;
        // con los niños aldeanos no
        if (e instanceof Villager v && v.isBaby()) return false;
        return e instanceof LivingEntity || e instanceof ItemEntity || e instanceof Projectile || e instanceof PrimedTnt
                || e instanceof FallingBlockEntity || e instanceof Boat || e instanceof AbstractMinecart || e instanceof DebrisEntity;
    }

    public static Vec3 center(Entity e) {
        return new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ());
    }

    public static BlockHitResult block(Player p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return p.level().clip(new ClipContext(eye, eye.add(look.scale(loaded(p.level(), eye, look, range))), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
    }

    /**
     * Hasta dónde llega una línea sin salirse del terreno cargado.
     * Preguntar más lejos obligaría al servidor a crear ese terreno ahí mismo, y el juego se congelaría.
     */
    static double loaded(Level level, Vec3 from, Vec3 dir, double range) {
        if (level.isClientSide || range <= 16) return range;
        for (double t = 0; t < range; ) {
            double next = Math.min(range, t + 6);
            Vec3 q = from.add(dir.scale(next));
            if (!level.getChunkSource().hasChunk(Mth.floor(q.x) >> 4, Mth.floor(q.z) >> 4)) return t;
            t = next;
        }
        return range;
    }

    /** Punto del mundo al que se está mirando. */
    public static Vec3 point(Player p, double range) {
        return block(p, range).getLocation();
    }

    /**
     * Entidad a la que apunta. Primero la que toca la mira; si no hay, la más cercana al centro
     * dentro de un margen pequeño, para que agarrar algo en movimiento no sea frustrante.
     */
    @Nullable
    public static Entity entity(Player p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        BlockHitResult wall = block(p, range);
        double limit = wall.getType() == HitResult.Type.MISS ? range : wall.getLocation().distanceTo(eye) + 0.6;
        AABB area = new AABB(eye, eye.add(look.scale(limit))).inflate(2.0);
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, area, x -> movable(x, p) && !x.isPassengerOfSameVehicle(p))) {
            Vec3 to = center(e).subtract(eye);
            double along = to.dot(look);
            if (along < 0.2 || along > limit + e.getBbWidth()) continue;
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.12).clip(eye, eye.add(look.scale(limit)));
            double score;
            if (hit.isPresent()) {
                score = hit.get().distanceTo(eye);
            } else {
                double off = to.subtract(look.scale(along)).length() - e.getBbWidth() * 0.5;
                double allowed = 0.35 + along * 0.045;
                if (off > allowed || !p.hasLineOfSight(e)) continue;
                score = 100 + along + off * 12;
            }
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    /** Entidades dentro de un cono frente al jugador, de la más cercana a la más lejana. */
    public static List<Entity> cone(Player p, double range, double cos, Predicate<Entity> filter) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        List<Entity> out = new ArrayList<>();
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(range), filter)) {
            Vec3 to = center(e).subtract(eye);
            double d = to.length();
            if (d > range + e.getBbWidth()) continue;
            if (d > 1.6 && to.normalize().dot(look) < cos) continue;
            if (!p.hasLineOfSight(e)) continue;
            out.add(e);
        }
        out.sort((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p)));
        return out;
    }

    /**
     * A quién se le va a hacer algo: el que toca la mira o, si no, el visible más cercano a ella.
     * Es generoso a propósito: apuntar con precisión a algo que corre no tiene chiste.
     */
    @Nullable
    public static LivingEntity victim(Player p, double range, double cos) {
        if (entity(p, range) instanceof LivingEntity l) return l;
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(range), x -> x instanceof LivingEntity && movable(x, p))) {
            Vec3 to = center(e).subtract(eye);
            double d = to.length();
            if (d > range) continue;
            double c = to.dot(look) / Math.max(d, 1.0e-4);
            // de cerca se perdona más
            if (c < cos - Math.min(0.25, 0.5 / Math.max(d, 1)) || !p.hasLineOfSight(e)) continue;
            double score = (1 - c) * 60 + d * 0.05;
            if (score < bestScore) {
                bestScore = score;
                best = (LivingEntity) e;
            }
        }
        return best;
    }

    /** Altura del suelo debajo de un punto, o la misma si no hay suelo cerca. */
    public static double ground(Entity who, Vec3 at, double depth) {
        BlockHitResult hit = who.level().clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
        return hit.getType() == HitResult.Type.MISS ? at.y : hit.getLocation().y;
    }
}
