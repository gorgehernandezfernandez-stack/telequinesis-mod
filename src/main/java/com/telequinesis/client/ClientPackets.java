package com.telequinesis.client;

import com.telequinesis.anim.ClipId;
import com.telequinesis.fx.Palette;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CAnim;
import com.telequinesis.net.S2CFx;
import com.telequinesis.net.S2CState;
import net.minecraft.client.Minecraft;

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

    public static void fx(S2CFx m) {
        ClientEvents.checkLevel();
        ClientFx w = ClientFx.INSTANCE;
        Palette pal = Palette.byId(m.palette());
        V3 p = new V3(m.x(), m.y(), m.z()), d = new V3(m.dx(), m.dy(), m.dz());
        Minecraft mc = Minecraft.getInstance();
        // en primera persona los destellos propios salen pegados a la cara: más chicos y un poco adelante
        boolean mine = mc.player != null && m.entity() == mc.player.getId() && mc.options.getCameraType().isFirstPerson();
        Scenes.near = mine ? 0.34f : 1f;
        if (mine) {
            switch (m.type()) {
                case PUNCH -> p = p.mad(d.norm(), 0.9);
                case PUSH, PULL, BOOST -> p = p.mad(d.norm(), 1.7);
                default -> { }
            }
        }
        scene(m, w, pal, p, d);
        Scenes.near = 1f;
    }

    private static void scene(S2CFx m, ClientFx w, Palette pal, V3 p, V3 d) {
        switch (m.type()) {
            case GATHER -> Scenes.gather(w, p, pal);
            case AWAKEN -> {
                Scenes.awaken(w, p, pal);
                CameraFx.shake(p, 0.9f, 14, 18);
            }
            case SLEEP -> Scenes.sleep(w, p, pal);
            case GRAB -> Scenes.grab(w, p, Math.max(0.7, m.size()), pal);
            case LAUNCH -> {
                Scenes.launch(w, p, d, m.size(), pal);
                CameraFx.shake(p, 0.35f, 6, 14);
            }
            case PUNCH -> {
                Scenes.punch(w, p, d, m.size(), pal);
                CameraFx.shake(p, 0.28f * m.size(), 5, 9);
            }
            case PUSH -> {
                Scenes.push(w, p, d, m.size(), pal);
                CameraFx.shake(p, 0.9f, 11, 22);
            }
            case PULL -> {
                Scenes.pull(w, p, d, m.size(), pal);
                CameraFx.shake(p, 0.35f, 9, 14);
            }
            case IMPACT -> {
                Scenes.impact(w, p, m.size(), pal);
                CameraFx.shake(p, 0.45f * m.size(), 8, 20);
            }
            case SLAM -> {
                Scenes.slam(w, p, m.size(), pal);
                CameraFx.shake(p, 2.1f, 24, 40);
            }
            case LAND -> {
                Scenes.land(w, p, m.size(), pal);
                CameraFx.shake(p, 0.4f * m.size(), 7, 12);
            }
            case SHIELD_BURST -> {
                Scenes.shieldBurst(w, p, m.size(), pal);
                CameraFx.shake(p, 0.6f, 9, 18);
            }
            case SHIELD_HIT -> {
                Scenes.shieldHit(w, p, d, pal);
                Visuals.orCreate(m.entity()).shieldHit(d.norm());
            }
            case RIP -> {
                Scenes.rip(w, p, pal);
                CameraFx.shake(p, 0.8f, 18, 20);
            }
            case LEVITATE -> {
                Scenes.levitate(w, p, m.size(), pal);
                CameraFx.shake(p, 0.5f, 22, 24);
            }
            case GROUND_THEM -> {
                Scenes.groundThem(w, p, m.size(), pal);
                CameraFx.shake(p, 1.2f, 14, 26);
            }
            case COLLAPSE -> {
                Scenes.collapse(w, p, m.size(), pal);
                CameraFx.shake(p, 3f, 30, 60);
            }
            case SENSE -> Scenes.sense(w, p, pal);
            case BOOST -> {
                Scenes.boost(w, p, d, pal);
                CameraFx.shake(p, 0.8f, 10, 20);
            }
            case THROWN -> LevelFx.follow(m.entity(), pal);
            case EXHAUST -> {
                Scenes.sleep(w, p, pal);
                Hud.exhausted(m.entity());
            }
        }
    }
}
