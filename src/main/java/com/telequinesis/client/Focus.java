package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.core.Aim;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sabe contra quién se está peleando a golpes y le mantiene la mira encima. */
final class Focus {
    private static final double REACH = 6;
    /** Ticks que aguanta sin otro golpe, y los que recuerda que hay pelea. */
    private static final int HOLD = 30, FIGHT = 70;

    @Nullable
    private static LivingEntity target;
    private static int hold, fight, free;
    private static long last;
    private static float yaw, pitch, dragged;

    private Focus() {}

    static void clear() {
        target = null;
        hold = fight = free = 0;
    }

    @Nullable
    static LivingEntity target() {
        return hold > 0 ? target : null;
    }

    static void tick(LocalPlayer p) {
        if (hold > 0) hold--;
        if (fight > 0) fight--;
        if (free > 0) free--;
        if (target != null && (!target.isAlive() || target.isRemoved() || target.level() != p.level() || gap(p, target) > 9)) target = null;
        if (hold == 0) target = null;
    }

    private static double gap(LocalPlayer p, LivingEntity e) {
        return Aim.center(e).distanceTo(p.getEyePosition()) - e.getBbWidth() * 0.5;
    }

    private static boolean foe(LivingEntity e) {
        return e instanceof Enemy || e instanceof Mob m && m.isAggressive();
    }

    /** Va a golpear: escoge a quién y se queda con él. null = no hay nadie, que el clic haga lo de siempre. */
    @Nullable
    static LivingEntity strike(LocalPlayer p, boolean fists) {
        if (!Config.AUTO_AIM.get()) return null;
        HitResult hit = Minecraft.getInstance().hitResult;
        LivingEntity best = null;
        // si la mira ya toca a alguien, es él
        if (hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity l && Aim.movable(l, p)) best = l;
        if (best == null && target() != null && gap(p, target) < REACH + 1) best = target;
        if (best == null && free == 0) {
            boolean block = hit != null && hit.getType() == HitResult.Type.BLOCK;
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            double score = Double.MAX_VALUE;
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(REACH + 2), x -> Aim.movable(x, p))) {
                double d = gap(p, e);
                if (d > REACH || e instanceof Player || e instanceof TamableAnimal t && t.isOwnedBy(p)) continue;
                boolean foe = foe(e);
                // a los mansos solo si les está apuntando, y nunca cuando lo que quiere es picar un bloque
                if (!foe && (block || !fists)) continue;
                double c = Aim.center(e).subtract(eye).normalize().dot(look), need = !foe ? 0.85 : fight > 0 ? -1 : 0.35;
                if (c < need || !p.hasLineOfSight(e)) continue;
                double s = d + (1 - c) * 2.5;
                if (s < score) {
                    score = s;
                    best = e;
                }
            }
        }
        if (best == null) return null;
        if (best != target || hold == 0) {
            yaw = p.getYRot();
            pitch = p.getXRot();
            dragged = 0;
            last = System.nanoTime();
        }
        target = best;
        hold = HOLD;
        fight = FIGHT;
        // un paso hacia él si quedó lejos
        double d = gap(p, best);
        if (d > 2.2 && p.onGround() && !p.isShiftKeyDown()) {
            Vec3 to = best.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(Math.min(0.5, 0.16 * d));
            p.setDeltaMovement(to.x, p.getDeltaMovement().y, to.z);
        }
        return best;
    }

    /** Cada cuadro: gira la vista hacia él, rápido pero sin brincos. */
    static void turn(Minecraft mc) {
        LocalPlayer p = mc.player;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        LivingEntity e = target();
        if (p == null || e == null || mc.screen != null || mc.isPaused()) return;
        // lo que se movió desde el cuadro pasado lo movió él con el dedo; si jala fuerte hacia otro lado, se le suelta
        dragged = dragged * (float) Math.exp(-dt * 3) + Mth.wrapDegrees(p.getYRot() - yaw);
        if (Math.abs(dragged) > 45 || Math.abs(p.getXRot() - pitch) > 45) {
            clear();
            free = 12;
            return;
        }
        float pt = mc.getFrameTime();
        Vec3 to = e.getPosition(pt).add(0, e.getBbHeight() * 0.62, 0).subtract(p.getEyePosition(pt));
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        float k = 1 - (float) Math.exp(-dt * 13);
        // encimado no hay hacia dónde girar
        float dy = flat < 0.35 ? 0 : Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - p.getYRot()) * k;
        float dx = flat < 0.35 ? 0 : (Mth.clamp((float) -Math.toDegrees(Math.atan2(to.y, flat)), -75, 75) - p.getXRot()) * k;
        p.turn(dy / 0.15, dx / 0.15);
        yaw = p.getYRot();
        pitch = p.getXRot();
    }
}
