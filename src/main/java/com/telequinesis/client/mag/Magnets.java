package com.telequinesis.client.mag;

import com.telequinesis.client.CameraFx;
import com.telequinesis.client.ClientFx;
import com.telequinesis.client.LevelFx;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Alloy;
import com.telequinesis.entity.ClodEntity;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.fx.Body;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.Metal;
import com.telequinesis.fx.MetalFx;
import com.telequinesis.fx.MetalPath;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.Swarm;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CAct;
import com.telequinesis.net.S2CMetal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Todo el metal que se ve: el que flota junto a cada jugador y el que ya soltó. */
public final class Magnets {
    /** Lo que trae un jugador. */
    private static final class Field {
        final Swarm swarm = new Swarm();
        int lanceTint;
        float lanceSize;
        int lanceAge = -1;
        V3 lanceAt = V3.ZERO, lanceOld = V3.ZERO;
        MetalFx.Meteor meteor;
        double lift, ahead;
        MetalFx.Rain rain;
    }

    private static final Map<Integer, Field> FIELDS = new HashMap<>();
    private static final Map<Integer, MetalFx.Flyer> FLYING = new HashMap<>();
    private static final Map<Integer, MetalFx.Cage> CAGES = new HashMap<>();
    private static final Map<Integer, MetalFx.Press> PRESSES = new HashMap<>();
    private static int clock;

    private Magnets() {}

    public static void clear() {
        FIELDS.clear();
        FLYING.clear();
        CAGES.clear();
        PRESSES.clear();
        Walls.clear();
        Uproot.cancel();
    }

    private static Field field(int player) {
        return FIELDS.computeIfAbsent(player, k -> new Field());
    }

    /** Para las pruebas: piezas flotando, en vuelo o clavadas, jaulas y prensas. */
    public static int[] counts() {
        int n = 0;
        for (Field f : FIELDS.values()) n += f.swarm.size();
        return new int[]{n, FLYING.size(), CAGES.size(), PRESSES.size()};
    }

    /** De qué ancho va el meteoro de alguien, en bloques; 0 = no tiene. */
    public static double meteorWidth(int player) {
        Field f = FIELDS.get(player);
        return f == null || f.meteor == null ? 0 : f.meteor.radius() * 2;
    }

    // ------------------------------------------------------------------ llega del servidor

    public static void accept(S2CMetal m) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        ClientFx w = ClientFx.INSTANCE;
        V3 at = PsiVisual.v3(m.at()), dir = PsiVisual.v3(m.dir());
        switch (m.kind()) {
            case RISE -> {
                int how = Math.round(m.len());
                field(m.owner()).swarm.rise(m.id(), Alloy.byId(m.a()).tint, m.b(), m.size(), at, how);
                if (how == 1) MetalFx.sparks(w, at, V3.UP, 2, 0.16);
            }
            case SHOT -> shot(m, w, at, dir);
            case HIT -> {
                MetalFx.Flyer f = FLYING.get(m.id());
                Entity e = level.getEntity(m.a());
                if (f != null && e != null) f.hit(new EntityBody(e), at);
            }
            case DROP -> {
                Field f = field(m.owner());
                if (m.a() == 2) {
                    if (f.meteor != null) f.meteor.burst();
                    f.meteor = null;
                } else {
                    f.swarm.drop(w);
                    if (f.lanceAge >= 0) w.add(new MetalFx.Loose(MetalPath.LANCE, 0, f.lanceTint, f.lanceSize, f.lanceAt, V3.ZERO, new V3(0.7, -0.1, 0.7), w));
                    f.lanceAge = -1;
                }
            }
            case LANCE -> {
                Field f = field(m.owner());
                f.swarm.clear();
                f.lanceTint = Alloy.byId(m.a()).tint;
                f.lanceSize = m.size();
                f.lanceAge = 0;
                MetalFx.sparks(w, f.lanceAt, V3.UP, 14, 0.3);
                CameraFx.shake(f.lanceAt, 0.7f, 8, 14);
            }
            case RAIN -> {
                Field f = field(m.owner());
                f.rain = new MetalFx.Rain(at, m.size(), m.len(), m.id(), w);
                w.add(f.rain);
                CameraFx.shake(at, 1.2f, 22, 26);
            }
            case FALL -> {
                Field f = field(m.owner());
                List<Body> who = new ArrayList<>();
                for (int id : m.ids()) {
                    Entity e = level.getEntity(id);
                    who.add(e == null ? new Gone(at) : new EntityBody(e));
                }
                if (f.rain != null) f.rain.fall(who.toArray(new Body[0]));
                f.rain = null;
                CameraFx.shake(at, 1.5f, 26, 30);
            }
            case CAGE -> {
                MetalFx.Cage old = CAGES.remove(m.id());
                if (old != null) old.open();
                Entity e = level.getEntity(m.id());
                if (m.a() == 1 && e != null) {
                    MetalFx.Cage c = new MetalFx.Cage(new EntityBody(e), w);
                    CAGES.put(m.id(), c);
                    w.add(c);
                    CameraFx.shake(at, 0.5f, 8, 16);
                }
            }
            case OPEN -> {
                MetalFx.Press p = PRESSES.remove(m.id());
                if (p != null) p.open();
            }
            case ARMOR -> {
                if (level.getEntity(m.id()) instanceof LivingEntity v) GoreEngine.strip(v, m.a(), m.dir());
                MetalFx.sparks(w, at, V3.UP, 7, 0.26);
                CameraFx.shake(at, 0.4f, 6, 14);
            }
            case METEOR -> {
                MetalFx.meteorHit(w, at, m.size());
                CameraFx.shake(at, 3f, 40 + Math.round(m.size()), 74 + 3 * m.size());
            }
            case WALL -> Walls.add(level, m);
            case SMASH -> smash(level, w, m, at, dir);
        }
    }

    /** Alguien que este cliente no alcanza a ver. */
    private record Gone(V3 at) implements Body {
        @Override
        public V3 feet(float pt) { return at; }

        @Override
        public double wide() { return 0.6; }

        @Override
        public double tall() { return 0; }

        @Override
        public float yaw(float pt) { return 0; }

        @Override
        public boolean here() { return false; }
    }

    private static void shot(S2CMetal m, ClientFx w, V3 at, V3 dir) {
        Field f = field(m.owner());
        V3 from = null;
        switch (m.b()) {
            case MetalPath.LANCE -> {
                if (f.lanceAge >= 0) from = f.lanceAt.mad(dir, 1.8 * m.size());
                f.lanceAge = -1;
            }
            case MetalPath.METEOR -> {
                if (f.meteor != null) from = f.meteor.where();
                f.meteor = null;
            }
            default -> from = f.swarm.take(m.id());
        }
        // si no se veía donde el servidor cree, sale de donde el servidor dice
        if (from != null && from.dist(at) > 9 + (m.b() == MetalPath.METEOR ? 6 * m.size() : 0)) from = null;
        MetalFx.Flyer s = new MetalFx.Flyer(m.b(), Alloy.byId(m.a()).tint, m.size(), at, dir, m.len(), m.ids().length > 0 && m.ids()[0] == 1, from, w);
        FLYING.put(m.id(), s);
        w.add(s);
    }

    private static void smash(ClientLevel level, ClientFx w, S2CMetal m, V3 at, V3 vel) {
        CameraFx.shake(at, 0.8f + 0.35f * m.size(), 16, 34);
        Scenes.smash(w, at, vel, m.size(), level.getEntity(m.id()) instanceof ClodEntity c ? mix(c.cells()) : new int[0]);
    }

    /** De qué bloques salen los cascotes: los más comunes del pedazo. */
    private static int[] mix(List<ClodEntity.Cell> cells) {
        List<BlockState> out = new ArrayList<>();
        for (int i = 0; i < cells.size(); i += Math.max(1, cells.size() / 12)) if (cells.get(i).state().canOcclude()) out.add(cells.get(i).state());
        return out.stream().mapToInt(Block::getId).toArray();
    }

    /** Alguien empezó algo que toma esfuerzo. */
    public static void act(S2CAct m) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (m.ability() < 0) {
            // se interrumpió: lo que estuviera apretando se abre
            Victims.Act was = Victims.of(m.player());
            if (was != null && was.ability == Ability.BURY) {
                MetalFx.Press p = PRESSES.remove(was.victim);
                if (p != null) p.open();
            }
            return;
        }
        Ability a = Ability.byId(m.ability());
        if (a == Ability.METEOR) {
            Field f = field(m.player());
            Entity o = level.getEntity(m.player());
            f.lift = o == null ? 14 : m.y() - o.getY();
            f.ahead = o == null ? 0 : Math.hypot(m.x() - o.getX(), m.z() - o.getZ());
            f.meteor = new MetalFx.Meteor(new V3(m.x(), m.y(), m.z()), f.lift < 14.5, ClientFx.INSTANCE);
        } else if (a == Ability.BURY && level.getEntity(m.victim()) instanceof LivingEntity v) {
            MetalFx.Press p = new MetalFx.Press(new EntityBody(v), new V3(m.x(), m.y(), m.z()), ClientFx.INSTANCE);
            PRESSES.put(v.getId(), p);
            ClientFx.INSTANCE.add(p);
            CameraFx.shake(new V3(m.x(), m.y(), m.z()), 0.7f, 12, 18);
        }
    }

    /** Murió prensado: las láminas se lo llevan. */
    public static void sink(int victim) {
        MetalFx.Press p = PRESSES.remove(victim);
        if (p != null) p.sink();
    }

    /** true mientras las láminas lo tapan por completo. */
    public static boolean covered(Entity e) {
        return PRESSES.containsKey(e.getId());
    }

    // ------------------------------------------------------------------ cada tick

    private static Swarm.Frame frame(AbstractClientPlayer p, PsiVisual v, float pt, @Nullable Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        Swarm.Frame f = new Swarm.Frame();
        f.first = p == mc.player && (camera != null ? !camera.isDetached() : mc.options.getCameraType().isFirstPerson());
        f.time = v.time(pt);
        f.feet = PsiVisual.feet(p, pt);
        f.eye = PsiVisual.v3(p.getEyePosition(pt));
        f.look = PsiVisual.v3(p.getViewVector(pt));
        double yaw = Math.toRadians(p.getViewYRot(pt));
        f.right = new V3(-Math.cos(yaw), 0, -Math.sin(yaw));
        f.up = f.right.cross(f.look).norm();
        if (f.first) {
            f.handR = LevelFx.eyesHand(p, v, pt, true);
            f.handL = LevelFx.eyesHand(p, v, pt, false);
        } else {
            v.pose(p, pt);
            v.endPose();
            f.handR = v.point(p, v.rig.handR, pt);
            f.handL = v.point(p, v.rig.handL, pt);
        }
        return f;
    }

    /** Dónde flota el pico gigante: listo sobre el hombro. */
    private static V3 spear(Swarm.Frame f) {
        if (f.first) return f.eye.mad(f.look, 2.2).mad(f.right, 0.12).mad(f.up, 0.86);
        return f.feet.add(0, 2.5, 0).mad(f.look, 0.55).mad(f.right, 0.2);
    }

    public static void tick(ClientLevel level) {
        clock++;
        ClientFx w = ClientFx.INSTANCE;
        FLYING.values().removeIf(MetalFx.Flyer::gone);
        FIELDS.keySet().removeIf(id -> level.getEntity(id) == null && !Visuals.all().containsKey(id));
        for (Map.Entry<Integer, Field> e : FIELDS.entrySet()) {
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) continue;
            PsiVisual v = Visuals.get(p);
            if (v == null) continue;
            Field f = e.getValue();
            if (f.swarm.size() == 0 && f.lanceAge < 0 && f.meteor == null) continue;
            Swarm.Frame now = frame(p, v, 1f, null);
            f.swarm.tick(w, now);
            f.lanceOld = f.lanceAt;
            f.lanceAt = f.lanceAt.dist(now.eye) > 9 ? spear(now) : f.lanceAt.lerp(spear(now), f.lanceAge < 0 ? 1 : 0.55);
            if (f.lanceAge >= 0) f.lanceAge++;
            if (f.meteor != null) {
                double r = f.meteor.radius(), ahead = f.ahead < 0.5 ? 0 : f.ahead + MetalPath.meteorAhead(r);
                f.meteor.tick(now.feet.add(now.right.z * ahead, f.lift + MetalPath.meteorUp(r), -now.right.x * ahead), now.feet);
                if (clock % 5 == 0) CameraFx.shake(now.feet, (float) Math.min(0.75, 0.25 + 0.15 * r), 6, 20);
            }
        }
        Uproot.tick(level);
        Walls.tick(level);
    }

    // ------------------------------------------------------------------ cada cuadro

    public static void render(FxCanvas c, ClientLevel level, float pt, Camera camera) {
        ClientFx w = ClientFx.INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p) || p.isSpectator()) continue;
            PsiVisual v = e.getValue();
            Field f = FIELDS.get(e.getKey());
            boolean loaded = f != null && (f.swarm.size() > 0 || f.lanceAge >= 0 || f.meteor != null);
            float shield = v.shieldAmount(pt), dome = v.domeAmount(pt), board = v.boardAmount(pt);
            if (!loaded && shield < 0.02f && dome < 0.02f && board < 0.02f) continue;
            Swarm.Frame now = frame(p, v, pt, camera);
            float light = w.light(now.feet.x, now.feet.y + 1.2, now.feet.z);
            if (loaded) {
                Victims.Act a = Victims.of(p.getId());
                float gather = a != null && a.ability == Ability.GATHER ? a.progress(pt) : 0f;
                V3 at = f.lanceOld.lerp(f.lanceAt, pt);
                f.swarm.render(c, w, now, pt, gather, at);
                if (f.lanceAge >= 0) spear(c, f, now, at, f.lanceSize, light, v.time(pt));
                else if (gather > 0.45f) spear(c, f, now, at, (gather - 0.45f) / 0.55f * (0.55f + 0.45f * Math.min(1f, f.swarm.size() / 30f)), light, v.time(pt));
                if (f.meteor != null) f.meteor.render(c, pt);
            }
            if (shield > 0.02f) MetalFx.shield(c, now.feet.add(0, 1.1, 0), 3.4, shield, now.first, light);
            if (dome > 0.02f) MetalFx.plates(c, now.feet, 1.02, 2.5, Mth.clamp(dome * 1.5f, 0f, 1f), Mth.clamp((dome - 0.45f) / 0.5f, 0f, 1f), 0.4, now.first ? 0.34f : 1f, light);
            if (board > 0.02f) board(c, p, v, now, board, light, pt);
        }
        for (Entity e : level.entitiesForRendering()) if (e instanceof DebrisEntity d && d.isBall()) ball(c, w, d, pt);
        Uproot.render(c, pt);
    }

    private static void spear(FxCanvas c, Field f, Swarm.Frame now, V3 at, float size, float light, float time) {
        float in = f.lanceAge < 0 ? 1f : 1f + 0.10f * (float) (Math.exp(-f.lanceAge * 0.35) * Math.cos(f.lanceAge * 1.1));
        V3 z = now.eye.mad(now.look, 34).sub(at).norm(), y = now.up.rot(now.look, time * 0.05), x = y.cross(z).norm();
        y = z.cross(x);
        double j = Math.sin(time * 2.1) * 0.008;
        c.mesh(Metal.LANCE, at.add(0, j, 0), x, y, z, 3.6 * size * in, f.lanceAge < 0 ? MetalFx.STEEL : f.lanceTint, light);
    }

    private static void board(FxCanvas c, AbstractClientPlayer p, PsiVisual v, Swarm.Frame now, float k, float light, float pt) {
        V3 sole = now.feet, up = V3.UP;
        double yaw = Math.toRadians(Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
        if (!now.first) {
            // justo bajo los pies dibujados, con la misma inclinación que lleva el cuerpo
            sole = v.point(p, v.rig.footR, pt).lerp(v.point(p, v.rig.footL, pt), 0.5);
            up = v.point(p, v.rig.chest, pt).sub(sole).norm();
        }
        MetalFx.board(c, sole, up, new V3(-Math.sin(yaw), 0, Math.cos(yaw)), k, light);
    }

    /** El gólem hecho bola, rodando con lo que avanza. */
    private static void ball(FxCanvas c, ClientFx w, DebrisEntity d, float pt) {
        V3 p = PsiVisual.v3(d.getPosition(pt)).add(0, d.getBbHeight() * 0.5, 0);
        V3 go = new V3(d.getX() - d.xo, 0, d.getZ() - d.zo), axis = go.len() < 0.02 ? new V3(1, 0, 0) : V3.UP.cross(go.norm()).norm();
        double a = Math.toRadians(Mth.lerp(pt, d.spinO, d.spin));
        V3 y = V3.UP.rot(axis, a), z = axis.cross(y);
        c.mesh(Metal.BALL, p, axis, y, z, 0.66, Alloy.GOLEM.tint, w.light(p.x, p.y + 0.4, p.z));
    }
}
