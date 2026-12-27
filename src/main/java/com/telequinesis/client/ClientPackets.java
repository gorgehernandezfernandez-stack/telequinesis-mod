package com.telequinesis.client;

import com.telequinesis.anim.ClipId;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.client.mag.Magnets;
import com.telequinesis.core.Blood;
import com.telequinesis.fx.MetalFx;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CAct;
import com.telequinesis.net.S2CAnim;
import com.telequinesis.net.S2CFx;
import com.telequinesis.net.S2CGore;
import com.telequinesis.net.S2CMetal;
import com.telequinesis.net.S2CState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;

/** Lo que llega del servidor. */
public final class ClientPackets {
    private ClientPackets() {}

    public static void state(S2CState s) {
        ClientEvents.checkLevel();
        Visuals.orCreate(s.entity()).accept(s);
    }

    public static void anim(S2CAnim a) {
        Visuals.orCreate(a.entity()).play(ClipId.byId(a.clip()));
    }

    public static void act(S2CAct a) {
        ClientEvents.checkLevel();
        Magnets.act(a);
        Victims.accept(a);
    }

    public static void gore(S2CGore m) {
        ClientEvents.checkLevel();
        GoreEngine.accept(m);
    }

    public static void metal(S2CMetal m) {
        ClientEvents.checkLevel();
        Magnets.accept(m);
    }

    public static void fx(S2CFx m) {
        ClientEvents.checkLevel();
        ClientFx w = ClientFx.INSTANCE;
        V3 p = new V3(m.x(), m.y(), m.z()), d = new V3(m.dx(), m.dy(), m.dz());
        Minecraft mc = Minecraft.getInstance();
        // en primera persona lo propio sale pegado a la cara: más chico y un poco adelante
        boolean mine = mc.player != null && m.entity() == mc.player.getId() && mc.options.getCameraType().isFirstPerson();
        Scenes.near = mine ? 0.55f : 1f;
        if (mine) {
            switch (m.type()) {
                case PUNCH -> p = p.mad(d.norm(), 0.9);
                case BOOST -> p = p.mad(d.norm(), 2.2);
                default -> { }
            }
        }
        scene(m, w, p, d);
        Scenes.near = 1f;
    }

    private static void scene(S2CFx m, ClientFx w, V3 p, V3 d) {
        switch (m.type()) {
            case AWAKEN -> {
                Scenes.awaken(w, p);
                CameraFx.shake(p, 1.1f, 14, 18);
            }
            case SLEEP, EMPTY -> Scenes.sleep(w, p);
            case GRAB -> {
                Scenes.grab(w, p, Math.max(0.7, m.size()));
                CameraFx.shake(p, 0.2f, 5, 12);
            }
            case LAUNCH -> {
                Scenes.launch(w, p, d, m.size());
                CameraFx.shake(p, 0.7f, 7, 14);
            }
            case PUNCH -> {
                Scenes.punch(w, p, d, m.size());
                CameraFx.shake(p, 0.35f * m.size(), 5, 9);
            }
            case WAVE -> {
                Scenes.wave(w, p, m.size());
                CameraFx.shake(p, 2.4f, 24, 40);
            }
            case IMPACT -> {
                Scenes.impact(w, p, d, m.size());
                CameraFx.shake(p, 0.6f * m.size(), 9, 24);
            }
            case FLAIL -> {
                Scenes.flail(w, p, d, m.size());
                CameraFx.shake(p, 0.9f * m.size(), 10, 22);
            }
            case LAND -> {
                Scenes.land(w, p, m.size());
                CameraFx.shake(p, 0.6f * m.size(), 9, 16);
            }
            case TAKEOFF -> {
                Scenes.takeoff(w, p);
                CameraFx.shake(p, 1.3f, 14, 24);
            }
            case RIP -> {
                Scenes.rip(w, p);
                CameraFx.shake(p, 0.8f, 16, 20);
            }
            case SPIKE -> {
                int blood = Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(m.entity()) != null
                        ? Blood.of(Minecraft.getInstance().level.getEntity(m.entity())).fresh : 0;
                Scenes.spike(w, p, m.size(), m.entity() >= 0 && blood != 0, blood);
                CameraFx.shake(p, 0.7f, 10, 20);
            }
            case SLASH -> {
                Scenes.slash(w, p, d, m.size());
                CameraFx.shake(p, 0.45f, 6, 12);
            }
            case VORTEX_END -> {
                Scenes.vortexEnd(w, p, m.size());
                CameraFx.shake(p, 2.2f, 22, 40);
            }
            case BOOST -> {
                Scenes.boost(w, p, d);
                CameraFx.shake(p, 1.4f, 14, 24);
            }
            case THROWN -> {
                LevelFx.follow(m.entity());
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null && mc.level.getEntity(m.entity()) != null) Victims.launch(mc.level.getEntity(m.entity()), new Vec3(m.dx(), m.dy(), m.dz()));
            }
            case RIPPLE -> Scenes.bounce(w, p, d);
            case CLANG -> {
                MetalFx.sparks(w, p, d.len() < 0.1 ? V3.UP : d.norm(), (int) (7 * m.size()), 0.26);
                CameraFx.shake(p, 0.3f * m.size(), 5, 12);
            }
            case BREACH -> {
                Scenes.breach(w, p, m.size());
                CameraFx.shake(p, 0.6f * m.size(), 14, 20);
            }
            case HEART_SQUEEZE -> {
                Minecraft mc = Minecraft.getInstance();
                Vec3 at = mc.level != null && mc.level.getEntity(m.entity()) instanceof AbstractClientPlayer o ? LevelFx.hand(o, 1f) : new Vec3(m.x(), m.y(), m.z());
                GoreEngine.squeezeHeart(at, Blood.byId((int) m.size()));
            }
        }
    }
}
