package com.telequinesis.client;

import com.telequinesis.Net;
import com.telequinesis.anim.Act;
import com.telequinesis.anim.M3;
import com.telequinesis.anim.Pose;
import com.telequinesis.anim.Tracks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Que movimiento trae cada jugador en este momento, visto desde el cliente. */
public final class ClientState {
    static final class Playing {
        float speed = 1;
        Act act; int target; double start; Pose from; boolean fired;
        double secs(float pt) { return (ticks + pt - start) / 20 * speed; }
    }
    static final class Dome { double[] at; double start; }

    static long ticks, waveAt = -1000, scrollAt = -1000;
    public static boolean power;
    static final Set<Integer> HUMS = new HashSet<>();
    static final Map<Integer, Playing> PLAYING = new HashMap<>();
    static final List<Dome> DOMES = new ArrayList<>();
    static double shake;
    static ClientLevel lastLevel;

    private ClientState() {}

    public static void onAnim(Net.Anim m) {
        Playing old = PLAYING.get(m.player());
        if (m.act() < 0 || m.act() >= Act.values().length) { PLAYING.remove(m.player()); return; }
        Playing p = new Playing();
        p.act = Act.values()[m.act()];
        p.target = m.target();
        p.speed = m.speed();
        Player me = Minecraft.getInstance().player;
        if (p.act == Act.WAVE && me != null && me.getId() == m.player()) waveAt = ticks;
        p.start = ticks;
        p.from = old != null ? pose(old, 0) : Pose.of(Tracks.IDLE);
        PLAYING.put(m.player(), p);
    }
    public static void onPower(Net.Power m) { power = m.on(); }
    /** Para revisar desde fuera que esta haciendo un jugador. */
    public static Act acting(int player) { Playing p = PLAYING.get(player); return p == null ? null : p.act; }
    public static double gripping(int player) { Playing p = PLAYING.get(player); return p == null ? 0 : grip(p, 0); }
    public static void onGore(Net.Gore m) {
        ClientLevel l = Minecraft.getInstance().level;
        if (l == null) return;
        Entity by = l.getEntity(m.player());
        if (l.getEntity(m.victim()) instanceof LivingEntity e) Bodies.decapitate(e, by == null ? 0 : by.getYRot());
        shakeFrom(l.getEntity(m.victim()), .5);
    }
    public static void onCrash(Net.Crash m) {
        ClientLevel l = Minecraft.getInstance().level;
        if (l == null) return;
        BlockState st = Block.stateById(m.block());
        int c = st.getMapColor(l, BlockPos.containing(m.x(), m.y(), m.z())).col;
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        for (int i = 0; i < 110; i++) {
            float s = (float) Fx.rr(.6, 1);
            boolean dirt = Fx.RND.nextInt(3) > 0;
            Fx.add(m.x() - m.dx() * .4 + Fx.rr(-1, 1), m.y() - m.dy() * .4 + Fx.rr(-.8, 1), m.z() - m.dz() * .4 + Fx.rr(-1, 1),
                    -m.dx() * Fx.rr(.05, .4) + Fx.rr(-.18, .18), -m.dy() * .2 + Fx.rr(0, .35), -m.dz() * Fx.rr(.05, .4) + Fx.rr(-.18, .18),
                    Fx.rr(.08, .26), (int) Fx.rr(40, 100), (dirt ? .34f : r * .8f) * s, (dirt ? .235f : g * .8f) * s, (dirt ? .16f : b * .8f) * s);
        }
        for (int i = 0; i < 20; i++) l.addParticle(ParticleTypes.POOF, m.x() + Fx.rr(-1, 1), m.y() + Fx.rr(-1, 1), m.z() + Fx.rr(-1, 1), -m.dx() * .1 + Fx.rr(-.1, .1), Fx.rr(0, .1), -m.dz() * .1 + Fx.rr(-.1, .1));
        Player me = Minecraft.getInstance().player;
        if (me != null) shake = Math.max(shake, 1.2 * Math.max(0, 1 - me.distanceToSqr(m.x(), m.y(), m.z()) / 1000));
    }
    private static void shakeFrom(Entity e, double k) {
        Player me = Minecraft.getInstance().player;
        if (me != null && e != null) shake = Math.max(shake, k * Math.max(0, 1 - me.distanceToSqr(e) / 1000));
    }

    // ---------- poses ----------
    static Pose pose(Playing p, float pt) {
        double s = p.secs(pt);
        return Pose.blend(p.from, p.act.pose(s), M3.clamp(s / .15));
    }
    /** Pose lista para dibujar: agrega el caminar y sube o baja los brazos segun a donde miras. */
    static Pose pose(Playing p, Player who, float pt, boolean firstPerson) {
        Pose q = pose(p, pt);
        double walk = Math.min(1, who.walkAnimation.speed(pt));
        if (walk > .05 && p.act != Act.WAVE) {
            double ph = who.walkAnimation.position(pt) * .6662, s = Math.sin(ph) * .6 * walk, c = Math.cos(ph);
            Pose w = Pose.blend(q, q, 0);
            w.d[Pose.RT] = M3.norm(M3.v(-.04, -1, s)); w.d[Pose.RS] = M3.norm(M3.v(-.03, -1, s - .6 * walk * Math.max(0, c)));
            w.d[Pose.LT] = M3.norm(M3.v(.04, -1, -s)); w.d[Pose.LS] = M3.norm(M3.v(.03, -1, -s - .6 * walk * Math.max(0, -c)));
            q = Pose.blend(q, w, Math.min(1, walk * 4));
        }
        if (firstPerson) return q;
        double weight = switch (p.act) {
            case GRAB -> M3.smooth(.4, .9, p.secs(pt));
            case RELEASE -> 1 - M3.smooth(0, .5, p.secs(pt));
            case THROW, RIP -> 1 - M3.smooth(p.act.length() - .7, p.act.length(), p.secs(pt));
            case WAVE -> 0;
        };
        if (weight <= 0) return q;
        double pitch = Math.toRadians(who.getViewXRot(pt)) * weight;
        Pose o = Pose.blend(q, q, 0);
        double[][] tilt = M3.rx(pitch * .85);
        for (int i = Pose.RU; i <= Pose.LL; i++) o.d[i] = M3.apply(tilt, q.d[i]);
        o.r[4] += pitch;
        return o;
    }
    static double grip(Playing p, float pt) {
        double s = p.secs(pt), h = p.act.hitTime();
        return switch (p.act) {
            case GRAB -> M3.smooth(h - .05, h + .2, s);
            case RELEASE -> 1 - M3.smooth(h - .1, h + .1, s);
            case THROW, RIP -> 1 - M3.smooth(h, h + .15, s);
            case WAVE -> 0;
        };
    }
    static double[] center(Entity e, float pt) {
        return M3.v(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()) + e.getBbHeight() * .5, Mth.lerp(pt, e.zo, e.getZ()));
    }
    /** Si alguien trae agarrado a este mob, regresa su movimiento. */
    static Playing holderOf(Entity e) {
        for (Playing p : PLAYING.values())
            if (p.target == e.getId() && p.act != Act.WAVE && grip(p, 0) > .3) return p;
        return null;
    }

    static void tick(Minecraft mc) {
        if (mc.level != lastLevel) { lastLevel = mc.level; PLAYING.clear(); DOMES.clear(); Bodies.LIST.clear(); Fx.BITS.clear(); HUMS.clear(); waveAt = -1000; }
        if (mc.level == null) power = false;
        if (mc.level == null || mc.isPaused()) return;
        ticks++;
        shake *= .8;
        PLAYING.entrySet().removeIf(en -> en.getValue().secs(0) > en.getValue().act.length() || mc.level.getEntity(en.getKey()) == null);
        for (Map.Entry<Integer, Playing> en : PLAYING.entrySet()) {
            Playing p = en.getValue();
            Entity holder = mc.level.getEntity(en.getKey());
            if (holder != null && grip(p, 0) > .2 && HUMS.add(en.getKey())) mc.getSoundManager().play(new HoldSound(holder));
            if (p.act == Act.WAVE && !p.fired && p.secs(0) >= p.act.hitTime()) {
                p.fired = true;
                Entity who = mc.level.getEntity(en.getKey());
                if (who != null) boom(mc.level, who);
            }
        }
        DOMES.removeIf(d -> ticks - d.start > 22);
        Bodies.tick(mc.level);
        Fx.tick(mc.level);
    }
    private static void boom(ClientLevel l, Entity who) {
        Dome d = new Dome();
        d.at = M3.v(who.getX(), who.getY(), who.getZ());
        d.start = ticks;
        DOMES.add(d);
        Fx.spark(M3.add(d.at, M3.v(0, 1.2, 0)), 60, .4);
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI * 2 / 60, c = Math.cos(a), s = Math.sin(a), v = Fx.rr(.3, .8);
            if (i % 2 == 0) l.addParticle(ParticleTypes.POOF, d.at[0] + c * 3.5, d.at[1] + .15, d.at[2] + s * 3.5, c * v, .02, s * v);
            Fx.add(d.at[0] + c, d.at[1] + .3, d.at[2] + s, c * v * .7, Fx.rr(.1, .35), s * v * .7, Fx.rr(.06, .16), (int) Fx.rr(30, 60), .33f, .23f, .155f);
        }
        shakeFrom(who, 1.6);
    }
}
