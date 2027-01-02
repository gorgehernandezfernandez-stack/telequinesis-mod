package com.telequinesis;

import com.telequinesis.anim.Act;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Toda la logica de los poderes. Corre en el servidor. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID)
public final class Powers {
    // ======= NUMEROS QUE SE PUEDEN CAMBIAR =======
    static final double GRAB_RANGE = 15;      // alcance para agarrar
    static final double HOLD_DISTANCE = 5;    // a cuantos bloques flota el mob
    static final double THROW_DISTANCE = 20;  // distancia maxima al aventar
    static final double THROW_SPEED = 1.5;    // bloques por tick
    static final float CRASH_DAMAGE = 14;     // dano al estrellarse
    static final double CRATER_RADIUS = 2.3;
    static final double WAVE_RADIUS = 10;     // a quien alcanza la onda
    static final float WAVE_DAMAGE = 20;      // 20 = un aldeano de una
    static final double WAVE_PUSH = 1.85;     // empuje, da mas o menos 15 bloques
    static final int WAVE_COOLDOWN = 160;     // 8 segundos
    // =============================================

    private static final UUID SLOW = UUID.fromString("7b0c5f0e-52a5-4b7e-9a65-6a1d6f1f7c11");

    private static final class Session {
        Act act;
        int tick;
        boolean holding;
        LivingEntity target;
    }
    private static final class Thrown {
        LivingEntity e; ServerPlayer by; Vec3 dir, start; int age;
    }
    private static final class Shock {
        ServerLevel level; ServerPlayer by; Vec3 at; int age; double done;
        final Set<Integer> hit = new HashSet<>();
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static final List<Thrown> THROWN = new ArrayList<>();
    private static final List<Shock> SHOCKS = new ArrayList<>();

    private Powers() {}

    // ---------- botones ----------
    static void input(ServerPlayer p, int key) {
        if (!p.isAlive() || p.isSpectator()) return;
        Session s = SESSIONS.get(p.getUUID());
        boolean holding = s != null && s.act == Act.GRAB && s.holding;
        switch (key) {
            case Net.KEY_GRAB -> {
                if (holding) start(p, s, Act.RELEASE);
                else if (s == null) {
                    LivingEntity t = findTarget(p);
                    if (t == null) { tell(p, Component.translatable("msg.telequinesis.none")); return; }
                    s = new Session();
                    s.target = t;
                    SESSIONS.put(p.getUUID(), s);
                    start(p, s, Act.GRAB);
                }
            }
            case Net.KEY_THROW -> { if (holding) start(p, s, Act.THROW); }
            case Net.KEY_RIP -> {
                if (!holding) return;
                if (s.target instanceof Warden) tell(p, Component.translatable("msg.telequinesis.warden"));
                else start(p, s, Act.RIP);
            }
            case Net.KEY_WAVE -> {
                if (s != null) return;
                long left = COOLDOWN.getOrDefault(p.getUUID(), 0L) - p.server.getTickCount();
                if (left > 0) { tell(p, Component.translatable("msg.telequinesis.cooldown", (left + 19) / 20)); return; }
                COOLDOWN.put(p.getUUID(), (long) p.server.getTickCount() + WAVE_COOLDOWN);
                s = new Session();
                SESSIONS.put(p.getUUID(), s);
                start(p, s, Act.WAVE);
                slow(p, true);
                sound(p.serverLevel(), p.position(), SoundEvents.BEACON_ACTIVATE, 1.2f, 0.6f);
            }
            default -> { }
        }
    }

    private static void start(ServerPlayer p, Session s, Act act) {
        s.act = act;
        s.tick = 0;
        Net.anim(p, act, s.target);
    }
    private static void tell(ServerPlayer p, Component c) { p.displayClientMessage(c, true); }
    private static void sound(ServerLevel l, Vec3 at, SoundEvent e, float vol, float pitch) {
        l.playSound(null, at.x, at.y, at.z, e, SoundSource.PLAYERS, vol, pitch);
    }
    private static void slow(ServerPlayer p, boolean on) {
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(SLOW);
        if (on) a.addTransientModifier(new AttributeModifier(SLOW, "telequinesis_carga", -0.65, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    // ---------- objetivo ----------
    private static boolean allowed(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive() || e instanceof EnderDragon || e instanceof WitherBoss || e instanceof ArmorStand) return false;
        return !(e instanceof Player o) || (!o.isCreative() && !o.isSpectator() && p.canHarmPlayer(o));
    }
    private static LivingEntity findTarget(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double bestScore = 0;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(GRAB_RANGE), x -> allowed(p, x))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > GRAB_RANGE || dist < 0.01) continue;
            double along = to.dot(look);
            if (along <= 0) continue;
            double off = to.subtract(look.scale(along)).length();
            if (off > 0.6 + e.getBbWidth() * 0.5 + dist * 0.06 || !p.hasLineOfSight(e)) continue;
            double score = 1 / (1 + off * 3 + dist * 0.1);
            if (score > bestScore) { bestScore = score; best = e; }
        }
        return best;
    }
    private static boolean heldByAnyone(LivingEntity e) {
        for (Session s : SESSIONS.values()) if (s.holding && s.target == e) return true;
        return false;
    }

    // ---------- cada tick ----------
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
            ServerPlayer p = ev.getServer().getPlayerList().getPlayer(id);
            Session s = SESSIONS.get(id);
            if (p == null) { SESSIONS.remove(id); continue; }
            if (!p.isAlive()) { end(p, true); continue; }
            tickSession(p, s);
        }
        THROWN.removeIf(Powers::tickThrown);
        SHOCKS.removeIf(Powers::tickShock);
    }

    private static void end(ServerPlayer p, boolean stopAnim) {
        SESSIONS.remove(p.getUUID());
        slow(p, false);
        if (stopAnim) Net.anim(p, null, null);
    }

    private static void tickSession(ServerPlayer p, Session s) {
        s.tick++;
        LivingEntity t = s.target;
        if (s.act != Act.WAVE && (t == null || !t.isAlive() || t.isRemoved() || t.level() != p.level() || t.distanceTo(p) > GRAB_RANGE + 8)) {
            s.target = null;
            Net.anim(p, Act.RELEASE, null);
            end(p, false);
            return;
        }
        boolean hit = s.tick == s.act.hitTick;
        switch (s.act) {
            case GRAB -> {
                if (hit) {
                    s.holding = true;
                    t.stopRiding();
                    sound(p.serverLevel(), t.position(), SoundEvents.ENDERMAN_TELEPORT, 0.7f, 0.5f);
                }
                if (s.holding) hold(p, t, 0);
            }
            case RELEASE -> {
                if (hit) end(p, false);
                else hold(p, t, 0);
            }
            case THROW -> {
                if (hit) { launch(p, t); end(p, false); }
                else hold(p, t, 0);
            }
            case RIP -> {
                if (hit) { rip(p, t); end(p, false); }
                else hold(p, t, s.tick / (double) s.act.hitTick);
            }
            case WAVE -> {
                if (hit) { shock(p); end(p, false); }
            }
        }
    }

    private static void hold(ServerPlayer p, LivingEntity t, double tension) {
        Vec3 want = p.getEyePosition().add(p.getLookAngle().scale(HOLD_DISTANCE + t.getBbWidth() * 0.5)).add(0, 0.3 - t.getBbHeight() * 0.5, 0);
        Vec3 move = want.subtract(t.position()).scale(0.35);
        if (move.length() > 1.6) move = move.normalize().scale(1.6);
        double shake = tension * 0.05 * (p.tickCount % 2 == 0 ? 1 : -1);
        push(t, move.add(shake, t.isNoGravity() ? 0 : 0.078, 0));
        if (t instanceof Mob m) m.getNavigation().stop();
        if (t instanceof Creeper c) c.setSwellDir(-1);
    }
    private static void push(LivingEntity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.hasImpulse = true;
        e.hurtMarked = true;
        e.resetFallDistance();
    }

    // ---------- clic derecho: aventar ----------
    private static void launch(ServerPlayer p, LivingEntity t) {
        Thrown x = new Thrown();
        x.e = t; x.by = p; x.dir = p.getLookAngle(); x.start = t.position();
        THROWN.add(x);
        push(t, x.dir.scale(THROW_SPEED));
        sound(p.serverLevel(), p.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.3f, 0.7f);
    }
    private static boolean tickThrown(Thrown x) {
        LivingEntity e = x.e;
        if (!e.isAlive() || e.isRemoved() || !(e.level() instanceof ServerLevel level) || heldByAnyone(e)) return true;
        if (++x.age > 40 || e.position().distanceTo(x.start) >= THROW_DISTANCE) return true;
        Vec3 c = e.getBoundingBox().getCenter();
        Vec3 to = c.add(x.dir.scale(THROW_SPEED + e.getBbWidth() * 0.5 + 0.3));
        BlockHitResult r = level.clip(new ClipContext(c, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        if (r.getType() != HitResult.Type.MISS) {
            crash(level, x, r);
            return true;
        }
        push(e, x.dir.scale(THROW_SPEED));
        level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 1, 0.1, 0.1, 0.1, 0.01);
        return false;
    }
    private static void crash(ServerLevel level, Thrown x, BlockHitResult r) {
        Vec3 at = r.getLocation();
        BlockState first = level.getBlockState(r.getBlockPos());
        Vec3 mid = at.add(x.dir.scale(1.0));
        BlockPos o = BlockPos.containing(mid);
        int n = (int) Math.ceil(CRATER_RADIUS) + 1, count = 0;
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-n, -n, -n), o.offset(n, n, n))) {
            double d = Vec3.atCenterOf(q).distanceTo(mid);
            if (d > CRATER_RADIUS + level.random.nextDouble() * 0.6) continue;
            BlockPos pos = q.immutable();
            BlockState st = level.getBlockState(pos);
            if (!breakable(level, x.by, pos, st)) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (count++ < 40) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.15);
        }
        push(x.e, x.dir.scale(0.7));
        x.e.invulnerableTime = 0;
        x.e.hurt(level.damageSources().playerAttack(x.by), CRASH_DAMAGE);
        sound(level, at, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.8f);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 12, 0.8, 0.6, 0.8, 0.02);
        Net.crash(x.e, at, x.dir, Block.getId(first));
    }
    private static boolean breakable(ServerLevel level, ServerPlayer by, BlockPos pos, BlockState st) {
        if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity()) return false;
        float hard = st.getDestroySpeed(level, pos);
        if (hard < 0 || hard >= 25 || !level.mayInteract(by, pos)) return false;
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, st, by));
    }

    // ---------- clic izquierdo: arrancar la cabeza ----------
    private static void rip(ServerPlayer p, LivingEntity t) {
        t.invulnerableTime = 0;
        t.hurt(p.serverLevel().damageSources().playerAttack(p), 1000 + t.getMaxHealth() * 20);
        if (t.isDeadOrDying()) {
            t.setDeltaMovement(Vec3.ZERO);
            Net.gore(t, p);
            sound(p.serverLevel(), t.position(), SoundEvents.SLIME_BLOCK_BREAK, 1.5f, 0.6f);
            sound(p.serverLevel(), t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.3f, 0.6f);
        }
    }

    // ---------- B: onda expansiva ----------
    private static void shock(ServerPlayer p) {
        Shock s = new Shock();
        s.level = p.serverLevel(); s.by = p; s.at = p.position();
        SHOCKS.add(s);
        sound(s.level, s.at, SoundEvents.GENERIC_EXPLODE, 2f, 0.55f);
        sound(s.level, s.at, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.9f);
    }
    private static boolean tickShock(Shock s) {
        s.age++;
        double u = Math.min(1, s.age / 12.0), radius = WAVE_RADIUS * (1 - Math.pow(1 - u, 3));
        for (LivingEntity e : s.level.getEntitiesOfClass(LivingEntity.class, s.by.getBoundingBox().inflate(WAVE_RADIUS + 1), x -> allowed(s.by, x))) {
            Vec3 d = e.position().subtract(s.at);
            if (d.length() > radius || !s.hit.add(e.getId())) continue;
            Vec3 flat = new Vec3(d.x, 0, d.z);
            flat = flat.length() < 0.05 ? new Vec3(0, 0, 1) : flat.normalize();
            e.invulnerableTime = 0;
            e.hurt(s.level.damageSources().playerAttack(s.by), WAVE_DAMAGE);
            push(e, flat.scale(WAVE_PUSH).add(0, 0.55, 0));
        }
        clearFragile(s, s.done, radius);
        s.done = radius;
        return s.age >= 12;
    }
    private static void clearFragile(Shock s, double from, double to) {
        int n = (int) Math.ceil(to);
        BlockPos o = BlockPos.containing(s.at);
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-n, -2, -n), o.offset(n, 6, n))) {
            double d = Vec3.atCenterOf(q).distanceTo(s.at);
            if (d < from || d >= to) continue;
            BlockState st = s.level.getBlockState(q);
            if (st.isAir()) continue;
            boolean fragile = st.is(BlockTags.LEAVES) || st.is(BlockTags.FLOWERS) || st.is(Tags.Blocks.GLASS) || st.is(Tags.Blocks.GLASS_PANES) || st.canBeReplaced();
            BlockPos pos = q.immutable();
            if (!fragile || !breakable(s.level, s.by, pos, st)) continue;
            s.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (s.level.random.nextInt(3) == 0)
                s.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.15);
        }
    }

    // ---------- el que esta agarrado no puede atacar ni escapar ----------
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent ev) {
        if (ev.getSource().getEntity() instanceof LivingEntity a && !a.level().isClientSide && heldByAnyone(a)) ev.setCanceled(true);
    }
    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent.EnderEntity ev) {
        if (ev.getEntity() instanceof LivingEntity e && heldByAnyone(e)) ev.setCanceled(true);
    }
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent ev) {
        if (ev.getEntity() instanceof ServerPlayer p) { SESSIONS.remove(p.getUUID()); slow(p, false); }
    }
    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent ev) {
        if (ev.getEntity() instanceof ServerPlayer p) end(p, true);
    }
    @SubscribeEvent
    public static void onStop(ServerStoppedEvent ev) {
        SESSIONS.clear(); COOLDOWN.clear(); THROWN.clear(); SHOCKS.clear();
    }
}
