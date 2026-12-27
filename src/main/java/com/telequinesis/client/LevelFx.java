package com.telequinesis.client;

import com.telequinesis.anim.M3;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.render.MinecraftCanvas;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.entity.SingularityEntity;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.HexDome;
import com.telequinesis.fx.Live;
import com.telequinesis.fx.Palette;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CState;
import com.telequinesis.core.ServerPsi;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Todo lo que se dibuja en el mundo cada cuadro: auras, lazos, estelas, escudos, zonas y singularidades. */
public final class LevelFx {
    private static final MinecraftCanvas CANVAS = new MinecraftCanvas();
    private static final Map<Integer, Follow> THROWN = new HashMap<>();
    /** Campo de visión real del mundo, para que el lazo salga justo de la mano dibujada en primera persona. */
    static double worldFov = 70;
    private static int clock;

    private record Follow(int[] left, Palette pal) {}

    private LevelFx() {}

    static void follow(int entity, Palette pal) {
        THROWN.put(entity, new Follow(new int[]{70}, pal));
    }

    static void clear() {
        THROWN.clear();
    }

    // ------------------------------------------------------------------ cada tick

    static void tick(ClientLevel level) {
        clock++;
        ClientFx w = ClientFx.INSTANCE;
        for (Iterator<Map.Entry<Integer, Follow>> it = THROWN.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Follow> e = it.next();
            Entity x = level.getEntity(e.getKey());
            Follow f = e.getValue();
            if (--f.left[0] <= 0 || x == null && f.left[0] < 60) {
                it.remove();
                continue;
            }
            if (x == null) continue;
            V3 v = new V3(x.getX() - x.xo, x.getY() - x.yo, x.getZ() - x.zo);
            if (f.left[0] < 62 && v.len() < 0.08) {
                it.remove();
                continue;
            }
            Scenes.thrown(w, new V3(x.getX(), x.getY() + x.getBbHeight() * 0.5, x.getZ()), v, Math.max(0.6, x.getBbWidth()), f.pal);
        }

        for (Map.Entry<Integer, Visuals.Held> e : Visuals.allHeld().entrySet()) {
            Entity x = level.getEntity(e.getKey());
            Visuals.Held h = e.getValue();
            if (x == null || h.amount.now() < 0.3f || clock % 2 != 0 && h.crush.now() < 0.3f) continue;
            Scenes.holdMotes(w, center(x, 1f), x.getBbWidth() * 0.6 + 0.15, x.getBbHeight() * 0.55 + 0.1, Palette.byId(h.palette), h.crush.now());
        }

        for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) continue;
            PsiVisual v = e.getValue();
            boolean fast = v.flying() && (v.turboOn() || p.getDeltaMovement().lengthSqr() > 0.05 || speed(p) > 0.25);
            float s = fast ? 1f : 0f;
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
            // piedritas del suelo que se levantan solas mientras el poder está encendido
            if (clock % 9 == 0 && p.onGround() && speed(p) < 0.12) Scenes.hoverChunks(w, PsiVisual.feet(p, 1f), 1, 2.2, 55);
        }
    }

    private static double speed(Entity p) {
        double x = p.getX() - p.xo, y = p.getY() - p.yo, z = p.getZ() - p.zo;
        return Math.sqrt(x * x + y * y + z * z);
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
                Visuals.Held h = e.getValue();
                Live.cocoon(CANVAS, center(x, pt), x.getBbWidth() * 0.62 + 0.22, x.getBbHeight() * 0.56 + 0.16, Palette.byId(h.palette), Mth.clamp(h.amount(pt), 0, 1), h.crush(pt));
            }
            for (Entity x : level.entitiesForRendering()) {
                if (x instanceof SingularityEntity s) {
                    Live.blackHole(CANVAS, center(s, pt), s.radius(pt), Palette.byId(s.getPalette()), Math.min(1f, (s.tickCount + pt) / 8f), s.getId() * 0.37f);
                } else if (x instanceof DebrisEntity d && d.getMode() != DebrisEntity.FREE) {
                    PsiVisual v = Visuals.all().get(d.getOwnerId());
                    Palette pal = v == null ? Palette.VIOLETA : v.palette();
                    V3 o = d.getMode() == DebrisEntity.ORBIT ? orbit(level, d, pt) : center(d, pt);
                    CANVAS.billboard(FxCanvas.GLOW, o, 1.15, 0, pal.main, 0.30f);
                    CANVAS.billboard(FxCanvas.RING_SOFT, o, 0.95 + 0.05 * Math.sin((clock + pt) * 0.2 + d.getId()), 0, pal.alt, 0.18f);
                }
            }
            ClientFx.INSTANCE.render(CANVAS, pt);
        } finally {
            CANVAS.end();
        }
    }

    private static V3 orbit(ClientLevel level, DebrisEntity d, float pt) {
        Vec3 p = orbitPoint(level, d, pt);
        return new V3(p.x, p.y + d.getBbHeight() * 0.5, p.z);
    }

    /** Posición suave de un bloque en órbita: se calcula contra su dueño, no contra la red. */
    public static Vec3 orbitPoint(ClientLevel level, DebrisEntity d, float pt) {
        Vec3 now = new Vec3(Mth.lerp(pt, d.xo, d.getX()), Mth.lerp(pt, d.yo, d.getY()), Mth.lerp(pt, d.zo, d.getZ()));
        Entity o = level.getEntity(d.getOwnerId());
        if (o == null) return now;
        Vec3 owner = new Vec3(Mth.lerp(pt, o.xo, o.getX()), Mth.lerp(pt, o.yo, o.getY()), Mth.lerp(pt, o.zo, o.getZ()));
        Vec3 want = d.orbitPos(owner, level.getGameTime() + pt);
        return now.lerp(want, Mth.clamp((d.tickCount + pt - 8) / 26f, 0f, 1f));
    }

    private static V3 center(Entity e, float pt) {
        return new V3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()) + e.getBbHeight() * 0.5, Mth.lerp(pt, e.zo, e.getZ()));
    }

    private static void player(Minecraft mc, AbstractClientPlayer p, PsiVisual v, float pt, Camera camera) {
        float power = v.powerAmount(pt) * (v.active() ? 1f : 0.6f);
        if (power <= 0.01f && !v.trailFootR.visible()) return;
        Palette pal = v.palette();
        boolean first = p == mc.player && !camera.isDetached();
        boolean hidden = p.isInvisible() || p.isSpectator();
        Vec3 lk = p.getViewVector(pt);
        V3 look = PsiVisual.v3(lk);
        V3 feet = PsiVisual.feet(p, pt);

        if (!first) {
            v.pose(p, pt);
            v.endPose();
        }
        V3 handR = first ? firstPersonHand(mc, p, v, pt, camera) : v.point(p, v.rig.handR, pt);
        V3 handL = first ? handR : v.point(p, v.rig.handL, pt);

        float hold = v.holdAmount(pt);
        if (hold > 0.01f && v.held() >= 0) {
            Entity x = p.level().getEntity(v.held());
            if (x != null) Live.tether(CANVAS, handR, look, center(x, pt), pal, hold * (first ? 0.85f : 1f), v.strainAmount(pt), v.crushAmount(pt));
        }

        float shield = v.shieldAmount(pt);
        if (shield > 0.01f) {
            float[][] hits = new float[v.hitCount][4];
            for (int i = 0; i < v.hitCount; i++) {
                System.arraycopy(v.hits[i], 0, hits[i], 0, 4);
                hits[i][3] += pt;
            }
            HexDome.render(CANVAS, feet.add(0, p.getBbHeight() * 0.56, 0), ServerPsi.SHIELD_RADIUS, shield, look, hits, hits.length, pal, shield);
        }

        float zone = v.zoneAmount(pt);
        if (zone > 0.01f && v.state() != null && v.state().has(S2CState.ZONE)) {
            S2CState s = v.state();
            Live.zone(CANVAS, new V3(s.zoneX(), s.zoneY(), s.zoneZ()), ServerPsi.ZONE_RADIUS, pal, zone, p.getId() * 0.13f);
        }

        if (hidden) return;
        float fly = v.flyAmount(pt), turbo = v.turboAmount(pt) * fly;
        if (first) {
            if (turbo > 0.02f) {
                // líneas de velocidad alrededor de la vista
                V3 eye = CANVAS.cam;
                for (int k = 0; k < 22; k++) {
                    double a = k * 2.399, z = ((v.time(pt) * 0.42 + k * 0.618 * 9) % 9.0);
                    V3 s = look.side(), u = look.cross(s);
                    double r = 1.5 + (k * 0.377 % 1) * 1.8;
                    V3 at = eye.mad(look, 7.5 - z).mad(s, Math.cos(a) * r).mad(u, Math.sin(a) * r);
                    CANVAS.stretched(FxCanvas.STREAK, at, look, 1.0, 0.018, (k & 1) == 0 ? pal.core : pal.alt, 0.45f * turbo * (float) Math.sin(Math.PI * z / 9.0));
                }
            }
            return;
        }

        Live.aura(CANVAS, feet, p.getBbHeight(), pal, power * (1f - fly), p.getId() * 0.17f);
        float busy = Math.max(hold, Math.max(shield, zone));
        Live.hand(CANVAS, handR, pal, power * (0.45f + 0.55f * busy), 0.85f);
        Live.hand(CANVAS, handL, pal, power * (0.45f + 0.55f * Math.max(shield, zone)), 0.85f);

        if (fly > 0.02f || v.trailFootR.visible()) {
            V3 footR = v.point(p, v.rig.footR, pt), footL = v.point(p, v.rig.footL, pt);
            V3 chest = v.point(p, v.rig.chest, pt);
            // los chorros apuntan hacia donde quedan los pies respecto al pecho
            V3 jet = footR.lerp(footL, 0.5).sub(chest).norm();
            float len = 0.45f + 1.0f * Math.max(0f, v.forwardAmount(pt)) + 0.9f * turbo;
            Live.jet(CANVAS, footR, jet, len, 0.13f + 0.05f * turbo, pal, fly, 1);
            Live.jet(CANVAS, footL, jet, len, 0.13f + 0.05f * turbo, pal, fly, 2);
            Live.jet(CANVAS, handL, jet, len * 0.6f, 0.09f, pal, fly * 0.9f, 3);
            if (turbo < 0.5f) Live.jet(CANVAS, handR, jet, len * 0.6f, 0.09f, pal, fly * 0.9f * (1f - turbo * 2f), 4);
            float now = v.flying() ? 1f : 0f;
            v.trailFootR.render(CANVAS, footR, now, pt, 0.17f, pal, 0.75f);
            v.trailFootL.render(CANVAS, footL, now, pt, 0.17f, pal, 0.75f);
            v.trailHandL.render(CANVAS, handL, now, pt, 0.11f, pal, 0.60f);
            v.trailHandR.render(CANVAS, handR, now, pt, 0.11f, pal, 0.60f);
            if (turbo > 0.02f) {
                V3 dir = chest.sub(footR.lerp(footL, 0.5)).norm();
                Live.machCone(CANVAS, handR.mad(dir, 0.35), dir, pal, turbo);
            }
        }
        if (power > 0.3f) eyes(p, v, pt, look, pal, power);
    }

    private static void eyes(AbstractClientPlayer p, PsiVisual v, float pt, V3 look, Palette pal, float power) {
        Rig rig = v.rig;
        float[] o = rig.pos[Rig.HEAD], r = rig.rot[Rig.HEAD];
        M3 h = M3.euler(r[0], r[1], r[2]);
        float[] m = new float[3];
        for (int k = -1; k <= 1; k += 2) {
            float x = o[0] + h.tx(2f * k, -3.5f, -4.6f), y = o[1] + h.ty(2f * k, -3.5f, -4.6f) - Rig.PIVOT_Y, z = o[2] + h.tz(2f * k, -3.5f, -4.6f);
            m[0] = rig.root.tx(x, y, z) + rig.off[0];
            m[1] = rig.root.ty(x, y, z) + Rig.PIVOT_Y + rig.off[1];
            m[2] = rig.root.tz(x, y, z) + rig.off[2];
            Live.eye(CANVAS, v.point(p, m, pt), look, pal, power * 0.8f);
        }
    }

    /**
     * La mano en primera persona se dibuja con un campo de visión fijo de 70 grados; el mundo no.
     * Se corrige para que el lazo de energía nazca exactamente de la palma.
     */
    private static V3 firstPersonHand(Minecraft mc, AbstractClientPlayer p, PsiVisual v, float pt, Camera camera) {
        v.poseHands(p, pt);
        double[] c = FirstPersonArms.toCamera(v.handsRig.handR);
        double k = Math.tan(Math.toRadians(worldFov * 0.5)) / Math.tan(Math.toRadians(35));
        return CANVAS.cam.mad(CANVAS.right, c[0] * k).mad(CANVAS.up, c[1] * k).mad(CANVAS.fwd, -c[2]);
    }
}
