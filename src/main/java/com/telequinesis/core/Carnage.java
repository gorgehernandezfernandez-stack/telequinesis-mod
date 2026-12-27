package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.net.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Aplica el daño y, si alguien muere, avisa a los clientes de qué forma terminó. */
public final class Carnage {
    private Carnage() {}

    /**
     * @param dir   hacia dónde sale todo (o la normal de la superficie contra la que se embarró)
     * @param power 1 = normal; más = más lejos y más pedazos
     * @return true si murió
     */
    public static boolean hit(ServerPlayer owner, LivingEntity v, Gore how, double damage, Vec3 dir, float power) {
        return hit(owner, v, how, damage, dir, power, how.dry());
    }

    /** @param dry con poca sangre: los golpes del metal */
    public static boolean hit(ServerPlayer owner, LivingEntity v, Gore how, double damage, Vec3 dir, float power, boolean dry) {
        if (!v.isAlive() || v.isRemoved()) return false;
        ServerLevel level = (ServerLevel) v.level();
        v.invulnerableTime = 0;
        boolean hurt = v.hurt(ModRegistry.damage(level, null, owner), (float) (damage * Config.DAMAGE.get()));
        if (!v.isDeadOrDying()) {
            if (hurt && !v.isRemoved()) Net.gore(level, Gore.BLEED, v, owner, dir, (float) Mth.clamp(damage / 20.0, 0.25, 1.6), dry);
            return false;
        }
        Net.gore(level, how, v, owner, dir, power, dry);
        // sin la caída de siempre: del cuerpo se encargan los efectos (lo que tira al morir ya salió)
        if (!(v instanceof Player) && !(v instanceof WitherBoss) && !v.isRemoved()) v.remove(Entity.RemovalReason.KILLED);
        scare(level, v.position(), owner);
        return true;
    }

    /** Los aldeanos y los animales que lo ven salen corriendo. */
    private static void scare(ServerLevel level, Vec3 at, ServerPlayer owner) {
        for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, AABB.ofSize(at, 30, 12, 30),
                x -> x.isAlive() && !(x instanceof Enemy) && !(x instanceof AbstractGolem) && !(x instanceof NeutralMob) && !Grip.isHeld(x))) {
            if (m instanceof Villager w) w.getBrain().setMemoryWithExpiry(MemoryModuleType.NEAREST_HOSTILE, owner, 200L);
            else if (m instanceof Animal) m.setLastHurtByMob(owner);
            Vec3 away = DefaultRandomPos.getPosAway(m, 15, 6, at);
            if (away != null) m.getNavigation().moveTo(away.x, away.y, away.z, 1.5);
        }
    }
}
