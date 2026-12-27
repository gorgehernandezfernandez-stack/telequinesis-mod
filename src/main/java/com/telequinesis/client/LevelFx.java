package com.telequinesis.client;

import com.telequinesis.client.gore.Victims;
import com.telequinesis.client.render.MinecraftCanvas;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Blood;
import com.telequinesis.core.ServerPsi;
import com.telequinesis.fx.Live;
import com.telequinesis.fx.Palette;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.V3;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Todo lo que se dibuja en el mundo cada cuadro: el aire que se dobla, estelas y remolinos. */
public final class LevelFx {
    private static final MinecraftCanvas CANVAS = new MinecraftCanvas();
    private static final Map<Integer, int[]> THROWN = new HashMap<>();
    /** Campo de visión real del mundo, para que la fuerza salga justo de la mano dibujada en primera persona. */
    static double worldFov = 70;
    private static int clock;

    private LevelFx() {}

    static void follow(int entity) {
        THROWN.put(entity, new int[]{70, 0});
    }

    static void clear() {
        THROWN.clear();
    }

    // ------------------------------------------------------------------ cada tick

    static void tick(ClientLevel level) {
        clock++;
        ClientFx w = ClientFx.INSTANCE;
        for (Iterator<Map.Entry<Integer, int[]>> it = THROWN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, int[]> e = it.next();
            Entity x = level.getEntity(e.getKey());
            int[] left = e.getValue();
            if (--left[0] <= 0 || x == null) {
                it.remove();
                continue;
            }
            V3 v = moved(x);
            if (left[0] < 62 && v.len() < 0.08) {
                it.remove();
                continue;
            }
            V3 at = center(x, 1f);
            Scenes.thrown(w, at, left[1] > 0 ? at.sub(center(x, 0f)) : v, Math.max(0.6, x.getBbWidth()));
            left[1] = 1;
        }
        for (Map.Entry<Integer, Visuals.Held> e : Visuals.allHeld().entrySet()) {
            Entity x = level.getEntity(e.getKey());
            if (x != null && e.getValue().amount.now() > 0.3f && clock % 2 == 0) Scenes.holdMotes(w, center(x, 1f), x.getBbWidth() * 0.6);
        }
        for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) continue;
            PsiVisual v = e.getValue();
            V3 go = moved(p);
            double speed = go.len();
            float s = v.flying() ? (float) Mth.clamp((speed - 0.22) * 1.6, 0, 1) : 0f;
            // las estelas guardan la posición de manos y pies al final de cada tick
            if (v.flyAmount(1f) > 0.05f || v.trailFootR.visible()) {
                v.pose(p, 1f);
                v.endPose();
                v.trailHandR.push(v.point(p, v.rig.handR, 1f), s);
                v.trailHandL.push(v.point(p, v.rig.handL, 1f), s);
                v.trailFootR.push(v.point(p, v.rig.footR, 1f), s);
                v.trailFootL.push(v.point(p, v.rig.footL, 1f), s);
            }
            if (!v.active() || p.isInvisible()) continue;
            if (v.flying() && speed > 0.55) Scenes.wake(w, PsiVisual.feet(p, 1f), go);
            // piedritas del suelo que se levantan solas mientras el poder está encendido
            if (clock % 11 == 0 && p.onGround() && speed < 0.12) Scenes.hoverChunks(w, PsiVisual.feet(p, 1f), 1, 2.0, 45);
        }
    }

    private static V3 moved(Entity p) {
        return new V3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
    }

    // ------------------------------------------------------------------ cada cuadro

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        float pt = event.getPartialTick();
        Camera camera = event.getCamera();
        CANVAS.begin(event.getPoseStack(), camera, clock + pt);
        try {
            for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
                if (level.getEntity(e.getKey()) instanceof AbstractClientPlayer p) player(mc, p, e.getValue(), pt, camera);
            }
            for (Map.Entry<Integer, Visuals.Held> e : Visuals.allHeld().entrySet()) {
                Entity x = level.getEntity(e.getKey());
                if (x == null) continue;
                Victims.Act a = Victims.on(x);
                if (a != null && a.ability == Ability.SLAM) continue;
                float strain = a == null ? 0f : a.progress(pt);
                Live.cocoon(CANVAS, center(x, pt), x.getBbWidth() * 0.72 + 0.25, x.getBbHeight() * 0.60 + 0.18, Mth.clamp(e.getValue().amount(pt), 0, 1), strain);
            }
            for (Victims.Act a : Victims.vortices()) vortex(level, a, pt);
            ClientFx.INSTANCE.render(CANVAS, pt);
        } finally {
            CANVAS.end();
        }
    }

    private static void vortex(ClientLevel level, Victims.Act a, float pt) {
        V3 o = PsiVisual.v3(a.at);
        float t = a.ticks(pt), power = Mth.clamp(t / 12f, 0f, 1f) * Mth.clamp((a.len - t) / 5f, 0f, 1f);
        float red = Mth.clamp(com.telequinesis.client.gore.GoreEngine.counts()[1] / 160f, 0f, 1f);
        ClientFx w = ClientFx.INSTANCE;
        float l = 0.3f + 0.7f * w.light(o.x, o.y + 1.5, o.z);
        Live.tornado(CANVAS, o, ServerPsi.VORTEX_RADIUS, power, red, Palette.mix(0, w.groundColor(o.x, o.y + 0.5, o.z), l), Palette.mix(0, Blood.ROJA.fresh, l * 0.85f));
    }

    private static V3 center(Entity e, float pt) {
        if (e instanceof LivingEntity l) return Victims.center(l, pt);
        return new V3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()) + e.getBbHeight() * 0.5, Mth.lerp(pt, e.zo, e.getZ()));
    }

    private static void player(Minecraft mc, AbstractClientPlayer p, PsiVisual v, float pt, Camera camera) {
        float power = v.powerAmount(pt) * (v.active() ? 1f : 0.6f);
        if (power <= 0.01f && !v.trailFootR.visible()) return;
        boolean first = p == mc.player && !camera.isDetached();
        V3 look = PsiVisual.v3(p.getViewVector(pt));

        if (!first) {
            v.pose(p, pt);
            v.endPose();
        }
        V3 handR = first ? firstPersonHand(p, v, pt) : v.point(p, v.rig.handR, pt);

        float hold = v.holdAmount(pt), force = v.effortAmount(pt) * (0.4f + 0.6f * v.effortProgress(pt));
        if (hold > 0.01f && v.held() >= 0) {
            Entity x = p.level().getEntity(v.held());
            if (x != null) Live.tether(CANVAS, handR, look, center(x, pt), hold * (first ? 0.8f : 1f), Math.max(v.strainAmount(pt), force));
        }
        if (p.isInvisible() || p.isSpectator()) return;
        float fly = v.flyAmount(pt), turbo = v.turboAmount(pt) * fly;
        if (first) {
            float fast = fly * Mth.clamp((float) (moved(p).len() - 0.5) * 1.1f, 0f, 1f);
            if (fast > 0.03f) Live.rush(CANVAS, look, fast * (0.35f + 0.65f * turbo), v.time(pt));
            return;
        }
        V3 handL = v.point(p, v.rig.handL, pt);
        float busy = Math.max(hold, force);
        Live.hand(CANVAS, handR, power * (0.35f + 0.65f * busy), 0.9f + 0.5f * force);
        Live.hand(CANVAS, handL, power * (0.35f + 0.65f * force), 0.9f + 0.5f * force);

        if (fly <= 0.02f && !v.trailFootR.visible()) return;
        V3 footR = v.point(p, v.rig.footR, pt), footL = v.point(p, v.rig.footL, pt), chest = v.point(p, v.rig.chest, pt);
        // el empuje apunta hacia donde quedan los pies respecto al pecho
        V3 jet = footR.lerp(footL, 0.5).sub(chest).norm();
        float len = 0.7f + 1.0f * Math.max(0f, v.forwardAmount(pt)) + 1.3f * turbo;
        Live.jet(CANVAS, footR, jet, len, 0.13f, fly, 1);
        Live.jet(CANVAS, footL, jet, len, 0.13f, fly, 2);
        Live.jet(CANVAS, handL, jet, len * 0.6f, 0.09f, fly * 0.9f, 3);
        if (turbo < 0.5f) Live.jet(CANVAS, handR, jet, len * 0.6f, 0.09f, fly * 0.9f * (1f - turbo * 2f), 4);
        float now = v.flying() ? Mth.clamp((float) (moved(p).len() - 0.22) * 1.6f, 0f, 1f) : 0f;
        v.trailFootR.render(CANVAS, footR, now, pt, 0.16f, 0.34f);
        v.trailFootL.render(CANVAS, footL, now, pt, 0.16f, 0.34f);
        v.trailHandL.render(CANVAS, handL, now, pt, 0.10f, 0.30f);
        v.trailHandR.render(CANVAS, handR, now, pt, 0.10f, 0.30f);
        if (turbo > 0.02f) {
            V3 dir = chest.sub(footR.lerp(footL, 0.5)).norm();
            Live.cone(CANVAS, handR.mad(dir, 0.45), dir, turbo);
        }
    }

    /** Dónde está la mano derecha de alguien, se vea como se vea. */
    public static Vec3 hand(AbstractClientPlayer p, float pt) {
        PsiVisual v = Visuals.get(p);
        Minecraft mc = Minecraft.getInstance();
        V3 h;
        if (v == null) {
            Vec3 l = p.getViewVector(pt);
            return p.getEyePosition(pt).add(l.scale(0.6)).add(0, -0.3, 0);
        }
        if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
            h = firstPersonHand(p, v, pt);
        } else {
            v.pose(p, pt);
            v.endPose();
            h = v.point(p, v.rig.handR, pt);
        }
        return new Vec3(h.x, h.y, h.z);
    }

    /**
     * La mano en primera persona se dibuja con un campo de visión fijo de 70 grados; el mundo no.
     * Se corrige para que la fuerza nazca exactamente de la palma.
     */
    private static V3 firstPersonHand(AbstractClientPlayer p, PsiVisual v, float pt) {
        v.poseHands(p, pt);
        double[] c = FirstPersonArms.toCamera(v.handsRig.handR);
        double k = Math.tan(Math.toRadians(worldFov * 0.5)) / Math.tan(Math.toRadians(35));
        return CANVAS.cam.mad(CANVAS.right, c[0] * k).mad(CANVAS.up, c[1] * k).mad(CANVAS.fwd, -c[2]);
    }
}
