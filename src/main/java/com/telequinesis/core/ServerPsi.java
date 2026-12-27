package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.anim.ClipId;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.entity.SingularityEntity;
import com.telequinesis.menu.PowerMenu;
import com.telequinesis.net.Action;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Toda la lógica del poder para un jugador. Corre solo en el servidor. */
public final class ServerPsi {
    public static final double SHIELD_RADIUS = 2.6;
    public static final double ZONE_RADIUS = 8.0;
    public static final double SLAM_RADIUS = 8.0;
    private static final double GRAB_RANGE = 34.0;
    private static final int ZONE_TICKS = 180;
    private static final int MAX_ORBIT = 8;

    public final ServerPlayer player;
    private final PsiData data;
    private final List<Task> tasks = new ArrayList<>();

    private boolean flying, turbo, shield, exhausted;
    private boolean gaveFlight;
    private Grip grip;
    private boolean launching;
    private int slam, slamTicks;
    private Vec3 zone;
    private int zoneTicks;
    private final List<DebrisEntity> orbit = new ArrayList<>();
    private boolean launchLeft;
    private final List<Frozen> frozen = new ArrayList<>();
    private SingularityEntity hole;
    private int combo, comboTimer, punchWait;
    private int idle = 100;
    private S2CState last;
    private int sinceSync;

    private record Task(int[] left, Runnable run) {}

    private record Frozen(Projectile p, Vec3 dir, double speed) {}

    ServerPsi(ServerPlayer player, PsiData data) {
        this.player = player;
        this.data = data;
    }

    // ------------------------------------------------------------------ entrada

    public void handle(Action action, int arg) {
        if (action == Action.OPEN_MENU) {
            openMenu();
            return;
        }
        if (action == Action.SELECT) {
            data.selected = Math.floorMod(arg, Ability.WHEEL);
            return;
        }
        if (action == Action.PALETTE) {
            data.palette = Mth.clamp(arg, 0, 5);
            return;
        }
        if (player.isSpectator()) return;
        if (action == Action.TOGGLE_POWER) {
            toggle();
            return;
        }
        if (!data.active) return;
        switch (action) {
            case TOGGLE_FLIGHT -> toggleFlight(arg);
            case TURBO -> setTurbo(arg != 0);
            case GRAB -> grab();
            case RELEASE -> letGo();
            case THROW -> launchHeld();
            case CRUSH -> {
                if (grip != null) grip.crushing = arg != 0;
            }
            case SCROLL -> {
                if (grip != null) grip.scroll(arg > 0 ? 1 : -1);
            }
            case PUNCH -> punch();
            case USE -> use(Ability.byId(data.selected));
            case LANDED -> landed(arg);
            default -> { }
        }
    }

    private void openMenu() {
        data.fillAltar();
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inv, p) -> new PowerMenu(id, inv, data.items), Component.translatable("screen.telequinesis.title")));
    }

    private void use(Ability a) {
        switch (a) {
            case PUSH -> push();
            case PULL -> pull();
            case SHIELD -> toggleShield();
            case DEBRIS -> debris();
            case SLAM -> slam();
            case ZERO_G -> zeroG();
            case SINGULARITY -> singularity();
            case SENSE -> sense();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ energía

    private boolean creative() {
        return player.getAbilities().instabuild;
    }

    private boolean spend(double amount) {
        idle = 0;
        double cost = creative() ? 0 : amount * Config.ENERGY_COST.get();
        if (cost <= 0) return true;
        data.energy -= (float) cost;
        if (data.energy <= 0f) {
            data.energy = 0f;
            exhaust();
            return false;
        }
        return true;
    }

    /** Se agotó la mente: todo se suelta y hay que esperar a recuperarse. */
    private void exhaust() {
        if (exhausted) return;
        exhausted = true;
        stopAll();
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1, false, false));
        fx(FxType.EXHAUST, chest(), Vec3.ZERO, 1f);
        sound(ModRegistry.S_SLEEP.get(), 0.9f, 0.7f);
    }

    private boolean ready(Ability a) {
        if (exhausted || data.cooldown[a.ordinal()] > 0) return false;
        double cost = creative() ? 0 : a.cost * Config.ENERGY_COST.get();
        if (data.energy < cost) {
            player.displayClientMessage(Component.translatable("message.telequinesis.no_energy"), true);
            return false;
        }
        spend(a.cost);
        data.cooldown[a.ordinal()] = creative() ? Math.min(a.cooldown, 12) : a.cooldown;
        return !exhausted;
    }

    // ------------------------------------------------------------------ encender / apagar

    private void toggle() {
        if (data.active) {
            deactivate();
            return;
        }
        if (!data.hasPower()) {
            player.displayClientMessage(Component.translatable("message.telequinesis.no_power"), true);
            return;
        }
        data.active = true;
        anim(ClipId.AWAKEN);
        fx(FxType.GATHER, player.position(), Vec3.ZERO, 1f);
        sound(ModRegistry.S_AWAKEN.get(), 1.2f, 1f);
        later(ClipId.AWAKEN.strike, () -> {
            if (!data.active) return;
            fx(FxType.AWAKEN, player.position(), Vec3.ZERO, 1f);
            for (Entity e : around(4.5)) knock(e, 0.75, 0.3);
        });
    }

    public void deactivate() {
        if (!data.active) return;
        stopAll();
        data.active = false;
        anim(ClipId.SLEEP);
        fx(FxType.SLEEP, player.position(), Vec3.ZERO, 1f);
        sound(ModRegistry.S_SLEEP.get(), 1f, 1f);
    }

    private void stopAll() {
        letGo();
        dropOrbit();
        if (shield) breakShield(false);
        endZone(false);
        setFlying(false);
        slam = 0;
    }

    /** El jugador se fue o cambió de cuerpo. */
    public void shutdown() {
        stopAll();
        tasks.clear();
        data.active = false;
    }

    // ------------------------------------------------------------------ cada tick

    public void tick() {
        for (int i = 0; i < data.cooldown.length; i++) if (data.cooldown[i] > 0) data.cooldown[i]--;
        if (punchWait > 0) punchWait--;
        if (comboTimer > 0 && --comboTimer == 0) combo = 0;
        if (data.active && (!data.hasPower() || player.isSpectator() || !player.isAlive())) deactivate();

        for (Iterator<Task> it = new ArrayList<>(tasks).iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (--t.left[0] <= 0) {
                tasks.remove(t);
                t.run.run();
            }
        }

        if (data.active) {
            tickGrip();
            tickFlight();
            tickShield();
            tickSlam();
            tickZone();
            orbit.removeIf(d -> d.isRemoved() || !d.isOrbiting(player));
        }
        idle++;
        if (idle > 24) data.energy = Math.min(PsiData.MAX_ENERGY, data.energy + (data.active ? 0.42f : 0.6f));
        if (exhausted && data.energy >= 30f) exhausted = false;
        sync();
    }

    private void later(int ticks, Runnable r) {
        if (ticks <= 0) r.run();
        else tasks.add(new Task(new int[]{ticks}, r));
    }

    // ------------------------------------------------------------------ agarre

    private void grab() {
        if (grip != null || slam != 0 || !player.getMainHandItem().isEmpty()) return;
        if (data.cooldown[Ability.GRAB.ordinal()] > 0 || exhausted) return;
        Entity e = Aim.entity(player, GRAB_RANGE);
        if (e != null && Grip.isHeld(e)) return;
        if (e == null) e = ripAimed();
        anim(ClipId.GRAB);
        if (e == null) {
            data.cooldown[Ability.GRAB.ordinal()] = 6;
            return;
        }
        if (!ready(Ability.GRAB)) return;
        if (e instanceof DebrisEntity d) orbit.remove(d);
        grip = new Grip(player, e, Mth.clamp(e.distanceTo(player), 3.0, 22.0));
        launching = false;
        fx(FxType.GRAB, Aim.center(e), Vec3.ZERO, (float) Math.max(e.getBbWidth(), e.getBbHeight() * 0.6));
        soundAt(e.position(), ModRegistry.S_GRAB.get(), 1f, 1.15f - grip.strain * 0.4f);
    }

    @Nullable
    private Entity ripAimed() {
        BlockHitResult hit = Aim.block(player, 24);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        ServerLevel level = player.serverLevel();
        if (!Terrain.rippable(level, pos, level.getBlockState(pos), 30f) || !Terrain.allowed(player, pos)) return null;
        return Terrain.rip(player, pos, true);
    }

    private void tickGrip() {
        if (grip == null) return;
        boolean ok = player.getMainHandItem().isEmpty() && grip.tick(data);
        if (grip.windup > 0) grip.windup--;
        double cost = 0.035 + grip.strain * grip.strain * 0.34 + (grip.crushing ? 0.30 : 0);
        if (!spend(cost)) return;
        if (!ok) letGo();
    }

    private void letGo() {
        if (grip == null) return;
        Grip g = grip;
        grip = null;
        launching = false;
        g.release();
        anim(ClipId.RELEASE);
    }

    private void launchHeld() {
        if (grip == null || launching) return;
        launching = true;
        grip.windup = ClipId.THROW.strike;
        anim(ClipId.THROW);
        Grip mine = grip;
        later(ClipId.THROW.strike, () -> {
            if (grip != mine) return;
            grip = null;
            launching = false;
            spend(Ability.THROW.cost + mine.strain * 8);
            Vec3 at = Aim.center(mine.target);
            fx(FxType.LAUNCH, at, player.getLookAngle(), (float) Math.max(0.8, mine.target.getBbWidth() * 1.2));
            sound(ModRegistry.S_THROW.get(), 1.1f, 1.1f - mine.strain * 0.35f);
            mine.launch();
        });
    }

    // ------------------------------------------------------------------ golpes

    private static final ClipId[] COMBO = {ClipId.PUNCH_RIGHT, ClipId.PUNCH_LEFT, ClipId.UPPERCUT, ClipId.PUNCH_LEFT, ClipId.KICK};

    private void punch() {
        if (punchWait > 0 || grip != null || slam != 0 || !player.getMainHandItem().isEmpty()) return;
        ClipId clip = COMBO[combo];
        boolean heavy = clip == ClipId.UPPERCUT || clip == ClipId.KICK;
        combo = (combo + 1) % COMBO.length;
        comboTimer = 24;
        punchWait = heavy ? 9 : 6;
        anim(clip);
        later(clip.strike, () -> {
            if (!data.active) return;
            boolean strong = spend(heavy ? 2.2 : 1.0);
            double speed = player.getDeltaMovement().length();
            float base = (heavy ? 9f : 5.5f) * (strong ? 1f : 0.4f) + (float) Math.min(10, flying && turbo ? 8 : speed * 6);
            Vec3 look = player.getLookAngle();
            List<Entity> list = Aim.cone(player, 5.2, 0.74, e -> Aim.movable(e, player) && !(e instanceof DebrisEntity));
            Vec3 at = player.getEyePosition().add(look.scale(1.7)).add(0, -0.25, 0);
            int n = 0;
            for (Entity e : list) {
                if (n++ >= (heavy ? 4 : 2)) break;
                if (n == 1) at = Aim.center(e).subtract(look.scale(e.getBbWidth() * 0.6));
                if (e instanceof LivingEntity l) {
                    l.invulnerableTime = 0;
                    l.hurt(player.damageSources().playerAttack(player), (float) (base * Config.DAMAGE.get()));
                }
                double f = (heavy ? 1.75 : 0.85) * (1.15 - Mass.strain(Mass.of(e)) * 0.75);
                Vec3 push = clip == ClipId.UPPERCUT ? new Vec3(look.x * 0.35, 1.05, look.z * 0.35).scale(f * 0.75) : look.scale(f).add(0, 0.22 * f, 0);
                shove(e, push, heavy);
            }
            fx(FxType.PUNCH, at, clip == ClipId.UPPERCUT ? new Vec3(look.x * 0.4, 1, look.z * 0.4) : look, heavy ? 1.5f : 1f);
            sound(ModRegistry.S_PUNCH.get(), heavy ? 1.2f : 0.9f, heavy ? 0.8f : 1f + player.getRandom().nextFloat() * 0.15f);
        });
    }

    // ------------------------------------------------------------------ empuje y atracción

    private void push() {
        if (!ready(Ability.PUSH)) return;
        anim(ClipId.PUSH);
        later(ClipId.PUSH.strike, () -> {
            Vec3 look = player.getLookAngle();
            double range = 14;
            sound(ModRegistry.S_PUSH.get(), 1.4f, 1f);
            fx(FxType.PUSH, player.getEyePosition().add(look.scale(0.9)).add(0, -0.25, 0), look, (float) range);
            for (Entity e : Aim.cone(player, range, 0.70, x -> Aim.movable(x, player))) {
                double d = e.distanceTo(player);
                double k = (1 - d / (range + 3)) * 2.7 * (1.2 - Mass.strain(Mass.of(e)) * 0.85);
                if (e instanceof LivingEntity l) l.hurt(ModRegistry.damage(l.level(), null, player), (float) (4.0 * (1 - d / (range + 4)) * Config.DAMAGE.get()));
                if (e instanceof Projectile p) p.setOwner(player);
                shove(e, look.scale(k).add(0, 0.18 + k * 0.10, 0), true);
            }
            // el frente revienta lo frágil
            int budget = 90;
            for (int i = 1; i <= 7 && budget > 0; i++) {
                budget -= Terrain.shatter(player, player.getEyePosition().add(look.scale(i * 1.5)), 0.9 + i * 0.42, 0.35f, budget);
            }
            // reacción: si lo haces en el aire, te empuja hacia atrás
            if (!player.onGround() && !flying) nudge(look.scale(-0.75));
        });
    }

    private void pull() {
        if (!ready(Ability.PULL)) return;
        anim(ClipId.PULL);
        later(ClipId.PULL.strike, () -> {
            Vec3 look = player.getLookAngle();
            double range = 20;
            sound(ModRegistry.S_PULL.get(), 1.2f, 1f);
            fx(FxType.PULL, player.getEyePosition().add(look.scale(0.9)).add(0, -0.3, 0), look, (float) range);
            Vec3 hand = player.getEyePosition().add(look.scale(1.4)).add(0, -0.7, 0);
            for (Entity e : Aim.cone(player, range, 0.78, x -> Aim.movable(x, player))) {
                Vec3 to = hand.subtract(e.position());
                double d = to.length();
                if (d < 1.2) continue;
                double k = Math.min(2.6, 0.45 + d * 0.13) * (1.15 - Mass.strain(Mass.of(e)) * 0.7);
                if (e instanceof ItemEntity item) item.setNoPickUpDelay();
                Vec3 v = to.scale(k / d).add(0, 0.12 + d * 0.012, 0);
                e.setDeltaMovement(v);
                e.hurtMarked = true;
                e.fallDistance = 0f;
            }
        });
    }

    // ------------------------------------------------------------------ escudo

    private void toggleShield() {
        if (shield) {
            anim(ClipId.SHIELD_BURST);
            later(ClipId.SHIELD_BURST.strike, () -> {
                if (shield) breakShield(true);
            });
            return;
        }
        if (!ready(Ability.SHIELD)) return;
        shield = true;
        anim(ClipId.SHIELD_UP);
        sound(ModRegistry.S_SHIELD.get(), 1f, 1f);
    }

    private void tickShield() {
        if (!shield) return;
        if (!spend(0.10)) return;
        Vec3 c = chest();
        AABB box = AABB.ofSize(c, 8.5, 8.5, 8.5), wide = AABB.ofSize(c, 16, 16, 16);
        // los proyectiles se congelan al tocar la barrera
        for (Projectile p : player.level().getEntitiesOfClass(Projectile.class, wide, x -> x.getOwner() != player)) {
            if (frozen.size() >= 60) break;
            if (frozen.stream().anyMatch(f -> f.p == p)) continue;
            Vec3 v = p.getDeltaMovement();
            if (v.length() < 0.08) continue;
            // punto más cercano de su trayecto en este tick: una flecha rápida podría brincarse la barrera
            double t = Mth.clamp(c.subtract(p.position()).dot(v) / v.lengthSqr(), 0.0, 1.2);
            if (p.position().add(v.scale(t)).distanceTo(c) > SHIELD_RADIUS + 0.6) continue;
            frozen.add(new Frozen(p, v.normalize(), v.length()));
            Vec3 n = p.position().subtract(c).normalize();
            p.setPos(c.add(n.scale(SHIELD_RADIUS + 0.12)));
            p.setNoGravity(true);
            hitShield(n);
        }
        for (Iterator<Frozen> it = frozen.iterator(); it.hasNext(); ) {
            Frozen f = it.next();
            if (f.p.isRemoved()) {
                it.remove();
                continue;
            }
            f.p.setDeltaMovement(f.dir.scale(0.0008));
            if (f.p instanceof AbstractHurtingProjectile h) {
                h.xPower = h.yPower = h.zPower = 0;
            }
            f.p.hurtMarked = true;
        }
        // nadie entra
        for (Entity e : player.level().getEntities(player, box, x -> x instanceof LivingEntity && Aim.movable(x, player) && !Grip.isHeld(x))) {
            Vec3 out = Aim.center(e).subtract(c);
            double d = out.length() - e.getBbWidth() * 0.5;
            if (d > SHIELD_RADIUS + 0.1) continue;
            double k = 0.18 + (SHIELD_RADIUS - d) * 0.16;
            Vec3 o = new Vec3(out.x, Math.max(0, out.y * 0.3), out.z);
            if (o.lengthSqr() < 1.0e-4) o = new Vec3(1, 0, 0);
            e.setDeltaMovement(e.getDeltaMovement().scale(0.4).add(o.normalize().scale(k)));
            e.hurtMarked = true;
        }
    }

    private void hitShield(Vec3 n) {
        fx(FxType.SHIELD_HIT, chest().add(n.scale(SHIELD_RADIUS)), n, 1f);
        sound(ModRegistry.S_SHIELD_HIT.get(), 0.8f, 0.9f + player.getRandom().nextFloat() * 0.35f);
    }

    /** @return true si el escudo se comió el golpe. */
    public boolean absorb(float amount, @Nullable Vec3 from) {
        if (!shield || !data.active) return false;
        Vec3 n = from == null ? player.getLookAngle() : from.subtract(chest()).normalize();
        hitShield(n);
        spend(Math.min(30, amount * 1.1));
        return true;
    }

    private void breakShield(boolean fireBack) {
        shield = false;
        data.cooldown[Ability.SHIELD.ordinal()] = Ability.SHIELD.cooldown;
        Vec3 look = player.getLookAngle();
        Vec3 aim = fireBack ? Aim.point(player, 60) : null;
        for (Frozen f : frozen) {
            if (f.p.isRemoved()) continue;
            f.p.setNoGravity(false);
            if (aim == null) continue;
            Vec3 dir = aim.subtract(f.p.position());
            dir = dir.lengthSqr() < 1 ? look : dir.normalize();
            f.p.setOwner(player);
            f.p.setDeltaMovement(dir.scale(Math.max(1.9, f.speed * 1.15)));
            if (f.p instanceof AbstractHurtingProjectile h) {
                h.xPower = dir.x * 0.1;
                h.yPower = dir.y * 0.1;
                h.zPower = dir.z * 0.1;
            }
            f.p.hurtMarked = true;
        }
        frozen.clear();
        if (!fireBack) return;
        fx(FxType.SHIELD_BURST, chest(), look, (float) SHIELD_RADIUS);
        sound(ModRegistry.S_PUSH.get(), 1f, 1.35f);
        for (Entity e : around(6)) knock(e, 1.25, 0.35);
    }

    // ------------------------------------------------------------------ escombros

    private void debris() {
        orbit.removeIf(d -> d.isRemoved() || !d.isOrbiting(player));
        if (orbit.isEmpty()) {
            if (!ready(Ability.DEBRIS)) return;
            data.cooldown[Ability.DEBRIS.ordinal()] = 16;
            anim(ClipId.RIP);
            later(ClipId.RIP.strike, this::ripStorm);
            return;
        }
        if (exhausted || data.cooldown[Ability.DEBRIS.ordinal()] > 0) return;
        data.cooldown[Ability.DEBRIS.ordinal()] = 5;
        ClipId clip = launchLeft ? ClipId.LAUNCH_LEFT : ClipId.LAUNCH_RIGHT;
        launchLeft = !launchLeft;
        anim(clip);
        later(clip.strike, () -> {
            orbit.removeIf(d -> d.isRemoved() || !d.isOrbiting(player));
            if (orbit.isEmpty() || !spend(2.0)) return;
            Entity foe = Aim.entity(player, 48);
            Vec3 aim = foe != null ? Aim.center(foe).add(foe.getDeltaMovement().scale(3)) : Aim.point(player, 60);
            // sale el que ya va más hacia el objetivo
            DebrisEntity d = Collections.max(orbit, (a, b) -> Double.compare(
                    a.position().subtract(player.position()).dot(player.getLookAngle()), b.position().subtract(player.position()).dot(player.getLookAngle())));
            orbit.remove(d);
            Vec3 dir = aim.subtract(Aim.center(d)).normalize();
            d.release(player, dir.scale(2.7).add(0, 0.05, 0), true);
            fx(FxType.LAUNCH, Aim.center(d), dir, 0.9f);
            Net.fx(player.serverLevel(), FxType.THROWN, d.getId(), d.position(), dir, 0f, data.palette);
            sound(ModRegistry.S_THROW.get(), 1f, 0.85f + player.getRandom().nextFloat() * 0.2f);
        });
    }

    private void ripStorm() {
        if (!data.active || exhausted) return;
        ServerLevel level = player.serverLevel();
        RandomSource r = player.getRandom();
        BlockPos feet = player.blockPosition();
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 70 && spots.size() < MAX_ORBIT; i++) {
            double a = r.nextDouble() * Math.PI * 2, q = 2.2 + r.nextDouble() * 3.6;
            BlockPos col = BlockPos.containing(player.getX() + Math.cos(a) * q, feet.getY(), player.getZ() + Math.sin(a) * q);
            for (int dy = 2; dy >= -5; dy--) {
                BlockPos p = col.offset(0, dy, 0);
                BlockState s = level.getBlockState(p);
                if (s.isAir() || !s.isCollisionShapeFullBlock(level, p)) continue;
                if (!spots.contains(p) && Terrain.exposed(level, p) && Terrain.rippable(level, p, s, 6f)) spots.add(p);
                break;
            }
        }
        if (spots.isEmpty()) {
            data.energy = Math.min(PsiData.MAX_ENERGY, data.energy + Ability.DEBRIS.cost);
            player.displayClientMessage(Component.translatable("message.telequinesis.no_blocks"), true);
            return;
        }
        int k = 0;
        for (BlockPos p : spots) {
            boolean remove = Terrain.allowed(player, p);
            DebrisEntity d = Terrain.rip(player, p, remove);
            if (d == null) continue;
            d.orbit(player, k++, spots.size());
            orbit.add(d);
        }
        fx(FxType.RIP, new Vec3(player.getX(), feet.getY(), player.getZ()), Vec3.ZERO, 1f);
        sound(ModRegistry.S_RIP.get(), 1.3f, 1f);
    }

    private void dropOrbit() {
        for (DebrisEntity d : orbit) if (!d.isRemoved()) d.release(player, Vec3.ZERO, false);
        orbit.clear();
    }

    // ------------------------------------------------------------------ impacto sísmico

    private void slam() {
        if (slam != 0 || player.isPassenger() || !ready(Ability.SLAM)) return;
        letGo();
        setFlying(false);
        slamTicks = 0;
        boolean high = !player.onGround() && airBelow() > 5;
        slam = high ? 2 : 1;
        if (!high) {
            Vec3 l = player.getLookAngle();
            nudgeTo(new Vec3(l.x * 0.45, 1.25, l.z * 0.45));
        }
        sound(ModRegistry.S_BOOST.get(), 0.9f, 1.3f);
    }

    private int airBelow() {
        BlockPos p = player.blockPosition();
        int n = 0;
        while (n < 24) {
            BlockPos q = p.below(n + 1);
            if (!player.level().getBlockState(q).getCollisionShape(player.level(), q).isEmpty()) break;
            n++;
        }
        return n;
    }

    private void tickSlam() {
        if (slam == 0) return;
        slamTicks++;
        player.resetFallDistance();
        if (slam == 1 && slamTicks >= 12) {
            slam = 2;
            slamTicks = 0;
        }
        if (slam == 2) {
            Vec3 l = player.getLookAngle();
            nudgeTo(new Vec3(l.x * 0.75, -2.7, l.z * 0.75));
            if (slamTicks > 1 && (player.onGround() || player.isInWater()) || slamTicks > 90) slamLand();
        }
    }

    private void slamLand() {
        slam = 0;
        Vec3 g = player.position();
        anim(ClipId.SLAM_LAND);
        fx(FxType.SLAM, g, Vec3.ZERO, (float) SLAM_RADIUS);
        sound(ModRegistry.S_SLAM.get(), 1.8f, 1f);
        nudgeTo(Vec3.ZERO);
        for (Entity e : around(SLAM_RADIUS)) {
            double d = e.distanceTo(player), k = 1 - d / (SLAM_RADIUS + 1.5);
            if (e instanceof LivingEntity l) l.hurt(ModRegistry.damage(l.level(), null, player), (float) (14 * k * Config.DAMAGE.get()));
            Vec3 out = e.position().subtract(g);
            out = new Vec3(out.x, 0, out.z);
            out = out.lengthSqr() < 0.01 ? new Vec3(0, 0, 0) : out.normalize();
            shove(e, out.scale(0.95 * k).add(0, 0.55 + 0.75 * k, 0).scale(1.15 - Mass.strain(Mass.of(e)) * 0.6), false);
        }
        Terrain.shatter(player, g.add(0, 1, 0), 5, 0.3f, 60);
    }

    // ------------------------------------------------------------------ gravedad cero

    private void zeroG() {
        if (zone != null) {
            anim(ClipId.GROUND_THEM);
            later(ClipId.GROUND_THEM.strike, () -> endZone(true));
            return;
        }
        if (!ready(Ability.ZERO_G)) return;
        anim(ClipId.LEVITATE);
        sound(ModRegistry.S_LEVITATE.get(), 1.4f, 1f);
        later(ClipId.LEVITATE.strike, () -> {
            if (!data.active || exhausted) return;
            zone = player.position();
            zoneTicks = 0;
            fx(FxType.LEVITATE, zone, Vec3.ZERO, (float) ZONE_RADIUS);
        });
    }

    private void tickZone() {
        if (zone == null) return;
        zoneTicks++;
        idle = 0;
        if (zoneTicks > ZONE_TICKS || player.position().distanceTo(zone) > 40) {
            endZone(true);
            return;
        }
        for (Entity e : zoneMembers()) {
            double top = zone.y + 2.3 + (e.getId() % 5) * 0.55 + Math.sin((zoneTicks + e.getId() * 13) * 0.07) * 0.35;
            Vec3 in = zone.subtract(e.position());
            Vec3 swirl = new Vec3(-in.z, 0, in.x).scale(0.0035);
            Vec3 v = e.getDeltaMovement();
            double heavy = Mass.strain(Mass.of(e));
            double vy = Mth.clamp((top - e.getY()) * 0.09, -0.12, 0.34 - heavy * 0.12);
            e.setDeltaMovement(new Vec3(v.x * 0.86 + swirl.x, v.y + (vy - v.y) * 0.30 + 0.02, v.z * 0.86 + swirl.z));
            e.hurtMarked = true;
            e.fallDistance = 0f;
        }
    }

    private List<Entity> zoneMembers() {
        AABB box = new AABB(zone.x - ZONE_RADIUS, zone.y - 2, zone.z - ZONE_RADIUS, zone.x + ZONE_RADIUS, zone.y + 9, zone.z + ZONE_RADIUS);
        return player.level().getEntities(player, box, x -> Aim.movable(x, player) && !Grip.isHeld(x) && !(x instanceof DebrisEntity d && d.isOrbiting(player))
                && (x.getX() - zone.x) * (x.getX() - zone.x) + (x.getZ() - zone.z) * (x.getZ() - zone.z) < ZONE_RADIUS * ZONE_RADIUS);
    }

    private void endZone(boolean slamDown) {
        if (zone == null) return;
        if (slamDown) {
            for (Entity e : zoneMembers()) {
                Vec3 v = new Vec3(0, -2.3, 0);
                e.setDeltaMovement(v);
                e.hurtMarked = true;
                if (e instanceof LivingEntity) Thrown.add(e, player, v, 30, true);
            }
            fx(FxType.GROUND_THEM, zone, Vec3.ZERO, (float) ZONE_RADIUS);
            soundAt(zone, ModRegistry.S_SLAM.get(), 1.3f, 1.2f);
        }
        zone = null;
        data.cooldown[Ability.ZERO_G.ordinal()] = Ability.ZERO_G.cooldown;
    }

    // ------------------------------------------------------------------ singularidad

    private void singularity() {
        if (hole != null && !hole.isRemoved()) {
            hole.collapseNow();
            anim(ClipId.LAUNCH_RIGHT);
            return;
        }
        if (!ready(Ability.SINGULARITY)) return;
        anim(ClipId.SINGULARITY);
        sound(ModRegistry.S_SINGULARITY.get(), 1.6f, 1f);
        later(ClipId.SINGULARITY.strike, () -> {
            if (!data.active || exhausted) return;
            Vec3 look = player.getLookAngle();
            BlockHitResult hit = Aim.block(player, 24);
            Vec3 at = hit.getLocation().subtract(look.scale(1.2));
            if (hit.getType() == HitResult.Type.BLOCK) at = at.add(0, 2.4, 0);
            SingularityEntity s = ModRegistry.SINGULARITY.get().create(player.serverLevel());
            if (s == null) return;
            s.setup(player, data.palette);
            s.setPos(at.x, at.y - s.getBbHeight() * 0.5, at.z);
            player.serverLevel().addFreshEntity(s);
            hole = s;
        });
    }

    // ------------------------------------------------------------------ sentido psíquico

    private void sense() {
        if (!ready(Ability.SENSE)) return;
        anim(ClipId.SENSE);
        later(ClipId.SENSE.strike, () -> {
            fx(FxType.SENSE, player.getEyePosition(), Vec3.ZERO, 40f);
            sound(ModRegistry.S_SENSE.get(), 1.2f, 1f);
            for (LivingEntity l : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(40), x -> x != player && x.isAlive())) {
                int wait = (int) (l.distanceTo(player) * 0.55);
                later(wait, () -> l.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, false)));
            }
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, false, false));
        });
    }

    // ------------------------------------------------------------------ vuelo

    private void toggleFlight(int arg) {
        boolean on = arg == 2 ? !flying : arg == 1;
        if (on == flying) return;
        if (on) {
            if (player.isPassenger() || player.isFallFlying() || !ready(Ability.FLIGHT)) return;
            slam = 0;
            setFlying(true);
            fx(FxType.LAND, player.position(), Vec3.ZERO, 1.1f);
            sound(ModRegistry.S_GRAB.get(), 0.8f, 0.7f);
        } else {
            setFlying(false);
        }
    }

    private void setFlying(boolean on) {
        flying = on;
        if (!on) turbo = false;
        // en servidores que prohíben volar, esto evita la expulsión
        if (on && !player.getAbilities().mayfly && player.getServer() != null && !player.getServer().isFlightAllowed()) {
            gaveFlight = true;
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        } else if (!on && gaveFlight) {
            gaveFlight = false;
            player.getAbilities().mayfly = player.isCreative() || player.isSpectator();
            if (!player.getAbilities().mayfly) player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    private void setTurbo(boolean on) {
        if (on == turbo || on && (!flying || exhausted)) return;
        turbo = on;
        if (!on) return;
        anim(ClipId.BOOST);
        later(ClipId.BOOST.strike, () -> {
            if (!turbo) return;
            fx(FxType.BOOST, chest(), player.getLookAngle(), 1f);
            sound(ModRegistry.S_BOOST.get(), 1.5f, 1f);
        });
    }

    private void tickFlight() {
        if (!flying) return;
        player.resetFallDistance();
        if (player.isPassenger() || player.isFallFlying() || player.isSleeping()) {
            setFlying(false);
            return;
        }
        spend(turbo ? 0.13 : 0.012);
        if (turbo) {
            // a toda velocidad, lo que esté enfrente sale volando
            Vec3 look = player.getLookAngle();
            for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(1.1).expandTowards(look.scale(2)), x -> Aim.movable(x, player) && x instanceof LivingEntity && !Grip.isHeld(x))) {
                LivingEntity l = (LivingEntity) e;
                if (l.invulnerableTime > 6) continue;
                l.hurt(ModRegistry.damage(l.level(), null, player), (float) (7 * Config.DAMAGE.get()));
                shove(e, look.scale(1.7).add(0, 0.4, 0), true);
                fx(FxType.IMPACT, Aim.center(e), look, 0.8f);
                sound(ModRegistry.S_HIT.get(), 1f, 1f);
            }
        }
    }

    /** El cliente avisa que terminó el vuelo tocando suelo; {@code force}: velocidad de caída por 100. */
    private void landed(int force) {
        float f = Mth.clamp(force / 100f, 0f, 4f);
        if (f < 0.45f || slam != 0) return;
        anim(ClipId.LAND);
        fx(FxType.LAND, player.position(), Vec3.ZERO, Math.min(1.8f, f * 1.2f));
        sound(ModRegistry.S_HIT.get(), Math.min(1.2f, f), 0.8f);
    }

    /** Con el poder encendido una caída no mata: la mente la frena, pero cuesta energía. */
    public boolean softenFall(float distance) {
        if (!data.active || exhausted) return false;
        if (slam != 0 || flying) return true;
        if (distance > 4f) spend(Math.min(25, distance * 0.6));
        return true;
    }

    // ------------------------------------------------------------------ ayudas

    private Vec3 chest() {
        return player.position().add(0, player.getBbHeight() * 0.56, 0);
    }

    private List<Entity> around(double radius) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(radius), x -> Aim.movable(x, player) && x.distanceTo(player) <= radius && !Grip.isHeld(x)
                && !(x instanceof DebrisEntity d && d.isOrbiting(player)));
    }

    private void knock(Entity e, double force, double up) {
        Vec3 d = e.position().subtract(player.position());
        d = new Vec3(d.x, 0, d.z);
        d = d.lengthSqr() < 0.01 ? player.getLookAngle() : d.normalize();
        shove(e, d.scale(force).add(0, up, 0).scale(1.15 - Mass.strain(Mass.of(e)) * 0.7), false);
    }

    /** Empujón. {@code clean}: vuela en parábola, para los golpes fuertes. */
    private void shove(Entity e, Vec3 v, boolean clean) {
        if (e instanceof DebrisEntity d) {
            d.release(player, v, true);
            return;
        }
        Vec3 out = clean ? v : e.getDeltaMovement().scale(0.3).add(v);
        e.setDeltaMovement(out);
        e.hurtMarked = true;
        e.hasImpulse = true;
        if (e instanceof LivingEntity) Thrown.add(e, player, out, 34, clean);
    }

    private void nudge(Vec3 v) {
        player.push(v.x, v.y, v.z);
        player.hurtMarked = true;
    }

    private void nudgeTo(Vec3 v) {
        player.setDeltaMovement(v);
        player.hurtMarked = true;
    }

    private void anim(ClipId id) {
        Net.anim(player, id);
    }

    private void fx(FxType t, Vec3 at, Vec3 dir, float size) {
        Net.fx(player, t, at, dir, size, data.palette);
    }

    private void sound(SoundEvent s, float vol, float pitch) {
        soundAt(player.position(), s, vol, pitch);
    }

    private void soundAt(Vec3 p, SoundEvent s, float vol, float pitch) {
        player.level().playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    // ------------------------------------------------------------------ sincronización

    public S2CState snapshot() {
        int f = 0;
        if (data.hasPower()) f |= S2CState.POWER;
        if (data.active) f |= S2CState.ACTIVE;
        if (flying) f |= S2CState.FLYING;
        if (turbo) f |= S2CState.TURBO;
        if (shield) f |= S2CState.SHIELD;
        if (exhausted) f |= S2CState.EXHAUSTED;
        if (grip != null && grip.crushing) f |= S2CState.CRUSHING;
        if (zone != null) f |= S2CState.ZONE;
        return new S2CState(player.getId(), f, data.energy, data.selected, data.palette,
                grip == null ? -1 : grip.target.getId(), grip == null ? 0f : (float) grip.mass, slam,
                zone == null ? 0 : zone.x, zone == null ? 0 : zone.y, zone == null ? 0 : zone.z, data.cooldown.clone());
    }

    private void sync() {
        S2CState now = snapshot();
        sinceSync++;
        boolean changed = last == null || now.flags() != last.flags() || now.held() != last.held() || now.slam() != last.slam()
                || now.palette() != last.palette() || now.selected() != last.selected() || now.entity() != last.entity();
        if (changed) {
            Net.toTracking(player, now);
        } else if (sinceSync >= 4 && (Math.abs(now.energy() - last.energy()) > 0.01f || sinceSync >= 40 || busyCooldown())) {
            Net.toPlayer(player, now);
        } else {
            return;
        }
        last = now;
        sinceSync = 0;
    }

    private boolean busyCooldown() {
        for (int c : data.cooldown) if (c > 0) return true;
        return false;
    }

    /** Vuelve a mandar todo en el siguiente tick (al entrar, revivir o cambiar de mundo). */
    public void resync() {
        last = null;
    }
}
