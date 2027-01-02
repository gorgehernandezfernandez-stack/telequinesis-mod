package com.telequinesis.core;

import com.telequinesis.ModRegistry;
import com.telequinesis.fx.MetalPath;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CMetal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Metal en vuelo. Va derecho, así que al salir ya se sabe contra qué bloque va a dar; en el camino solo se buscan criaturas. */
final class MetalShot {
    private static final List<MetalShot> ALL = new ArrayList<>();
    private static final List<MetalShot> NEW = new ArrayList<>();
    /** Lo que tarda en soltar el objeto del que estaba hecha. */
    private static final int REST = 60;

    private final ServerPlayer owner;
    private final ServerLevel level;
    private final int id, shape;
    private final Vec3 from, dir;
    private final double len;
    private final boolean wall;
    private final float size;
    private final ItemStack item;
    /** A quién iba: sirve para no aventarle de más al mismo. */
    private final int target;
    private final Set<Integer> hit = new HashSet<>();
    private int age, rest = -1;
    private Vec3 end;

    private MetalShot(ServerPlayer owner, int id, int shape, float size, Vec3 from, Vec3 dir, double len, boolean wall, ItemStack item, int target) {
        this.owner = owner;
        this.level = owner.serverLevel();
        this.id = id;
        this.shape = shape;
        this.size = size;
        this.from = from;
        this.dir = dir;
        this.len = len;
        this.wall = wall;
        this.item = item;
        this.target = target;
    }

    static void launch(ServerPlayer owner, int id, int shape, Alloy metal, float size, Vec3 from, Vec3 to, ItemStack item, @Nullable Entity target) {
        Vec3 d = to.subtract(from);
        d = d.lengthSqr() < 0.01 ? owner.getLookAngle() : d.normalize();
        double range = Aim.loaded(owner.level(), from, d, shape == MetalPath.METEOR ? 110 + MetalPath.METEOR_RADIUS * size * 2 : 72);
        BlockHitResult hit = owner.level().clip(new ClipContext(from, from.add(d.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        boolean wall = hit.getType() == HitResult.Type.BLOCK;
        double len = wall ? hit.getLocation().distanceTo(from) : range;
        if (shape == MetalPath.METEOR) len = Math.max(0.5, len - MetalPath.METEOR_RADIUS * size * 0.45);
        MetalShot s = new MetalShot(owner, id, shape, size, from, d, len, wall, item, target == null ? -1 : target.getId());
        NEW.add(s);
        Net.metal(s.level, from, new S2CMetal(S2CMetal.Kind.SHOT, owner.getId(), id, metal.ordinal(), shape, from, d, size, (float) len, new int[]{wall ? 1 : 0}));
    }

    static void tickAll() {
        ALL.addAll(NEW);
        NEW.clear();
        ALL.removeIf(s -> !s.tick());
        Crater.tickAll();
    }

    /** Suelta de una vez todos los objetos que siguen en el aire o clavados. */
    static void flush() {
        ALL.addAll(NEW);
        NEW.clear();
        for (MetalShot s : ALL) {
            if (s.item.isEmpty()) continue;
            if (s.end == null) s.end = s.from.add(s.dir.scale(Math.min(s.len, MetalPath.travelled(s.shape, s.age))));
            s.give();
        }
        ALL.clear();
    }

    static void clear() {
        Crater.clear();
        ALL.clear();
        NEW.clear();
    }

    /** Daño que ya va en camino hacia alguien. */
    static double pending(Entity e) {
        double sum = 0;
        for (List<MetalShot> l : List.of(ALL, NEW)) for (MetalShot s : l) if (s.target == e.getId() && s.rest < 0 && !s.hit.contains(e.getId())) sum += s.damage();
        return sum;
    }

    private double damage() {
        return switch (shape) {
            case MetalPath.LANCE -> 60 + 90 * size;
            case MetalPath.METEOR -> 260 * size;
            case MetalPath.SPIKE -> 24;
            default -> 17 * size;
        };
    }

    private double reach() {
        return switch (shape) {
            case MetalPath.LANCE -> 0.55;
            case MetalPath.METEOR -> MetalPath.METEOR_RADIUS * size;
            default -> 0.28;
        };
    }

    private boolean tick() {
        if (rest >= 0) {
            if (++rest < REST) return true;
            give();
            return false;
        }
        double a = Math.min(len, MetalPath.travelled(shape, age)), b = Math.min(len, MetalPath.travelled(shape, ++age));
        Vec3 p = from.add(dir.scale(a)), q = from.add(dir.scale(b));
        double r = reach();
        List<Entity> near = level.getEntities(owner, new AABB(p, q).inflate(r + 0.6), x -> x instanceof LivingEntity && Aim.movable(x, owner) && !Grip.isHeld(x) && !hit.contains(x.getId()));
        near.sort((x, y) -> Double.compare(x.distanceToSqr(p), y.distanceToSqr(p)));
        for (Entity e : near) {
            AABB box = e.getBoundingBox().inflate(r);
            Optional<Vec3> at = box.contains(p) ? Optional.of(p) : box.clip(p, q);
            if (at.isEmpty()) continue;
            hit.add(e.getId());
            if (strike((LivingEntity) e, at.get())) return finish(at.get());
        }
        if (b < len) return true;
        land(q);
        return finish(q);
    }

    /** @return true si ahí se quedó clavada. */
    private boolean strike(LivingEntity v, Vec3 at) {
        boolean big = shape >= MetalPath.LANCE;
        boolean dead = Carnage.hit(owner, v, shape == MetalPath.METEOR ? Gore.MIST : Gore.STAB, damage(), dir, big ? 1.4f : 1f, true);
        sound(at, ModRegistry.S_STICK.get(), big ? 1.4f : 0.8f, big ? 0.7f : 0.95f + level.random.nextFloat() * 0.25f);
        if (big) {
            if (!dead) push(v, dir.scale(1.3).add(0, 0.25, 0));
            return false;
        }
        // si lo mata, sigue de largo hasta la pared
        if (dead) return false;
        push(v, dir.scale(0.32).add(0, 0.06, 0));
        Net.metal(level, at, S2CMetal.of(S2CMetal.Kind.HIT, owner.getId(), id, v.getId(), 0, at, dir, size, 0f));
        return true;
    }

    private static void push(Entity e, Vec3 v) {
        if (e.isRemoved()) return;
        e.setDeltaMovement(e.getDeltaMovement().scale(0.4).add(v));
        e.hurtMarked = true;
        e.hasImpulse = true;
    }

    /** Llegó hasta donde iba. */
    private void land(Vec3 at) {
        if (!wall) return;
        switch (shape) {
            case MetalPath.LANCE -> {
                Terrain.shatter(owner, at, 2.4, 0.7f, 40);
                Net.fx(level, FxType.IMPACT, -1, at, dir, 1.7f);
                sound(at, ModRegistry.S_CLANG.get(), 1.8f, 0.6f);
                sound(at, ModRegistry.S_SLAM.get(), 1.2f, 0.9f);
                for (Entity e : level.getEntities(owner, AABB.ofSize(at, 6, 5, 6), x -> x instanceof LivingEntity && Aim.movable(x, owner) && !hit.contains(x.getId()))) {
                    double k = 1 - Aim.center(e).distanceTo(at) / 4.5;
                    if (k > 0 && !Carnage.hit(owner, (LivingEntity) e, Gore.STAB, 45 * k, dir, 1f)) push(e, Aim.center(e).subtract(at).normalize().scale(0.7).add(0, 0.3, 0));
                }
            }
            case MetalPath.METEOR -> Crater.blow(owner, level, at, size);
            default -> {
                Terrain.shatter(owner, at.add(dir.scale(0.3)), 0.8, 0.35f, 3);
                sound(at, ModRegistry.S_STICK.get(), 0.7f, 1.1f + level.random.nextFloat() * 0.35f);
            }
        }
    }

    private boolean finish(Vec3 at) {
        end = at;
        if (item.isEmpty()) return false;
        rest = 0;
        return true;
    }

    /** Lo que se hizo cuchilla no se pierde: al final cae como objeto. */
    private void give() {
        Vec3 p = end.subtract(dir.scale(0.3));
        level.addFreshEntity(new ItemEntity(level, p.x, p.y, p.z, item, 0, 0.1, 0));
    }

    private void sound(Vec3 p, SoundEvent s, float vol, float pitch) {
        level.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch);
    }
}
