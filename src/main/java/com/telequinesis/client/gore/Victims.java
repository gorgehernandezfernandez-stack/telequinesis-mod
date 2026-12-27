package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.telequinesis.Config;
import com.telequinesis.anim.Whip;
import com.telequinesis.client.CameraFx;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Blood;
import com.telequinesis.core.Flail;
import com.telequinesis.fx.MetalFx;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CAct;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

/** Quién le está haciendo qué a quién, y cómo se ve el cuerpo mientras tanto. */
public final class Victims {
    /** Algo que toma esfuerzo, en curso. */
    public static final class Act {
        public final int player, victim, len;
        public final Ability ability;
        public final Vec3 at;
        int age;

        Act(S2CAct m) {
            player = m.player();
            victim = m.victim();
            len = Math.max(1, m.ticks());
            ability = Ability.byId(m.ability());
            at = new Vec3(m.x(), m.y(), m.z());
        }

        public float ticks(float pt) {
            return Math.max(0f, age - 1 + pt);
        }

        public float progress(float pt) {
            return Math.min(1f, ticks(pt) / len);
        }
    }

    /** Alguien que salió disparado: la red lo mostraría atrasado, así que aquí se calcula su trayecto cuadro a cuadro. */
    private static final class Shot {
        Vec3 pos, old, vel;
        float turn, turnO;
        int age, stopped = -1;

        float weight(float pt) {
            return stopped < 0 ? 1f : Mth.clamp(1f - (age + pt - stopped - 3f) / 6f, 0f, 1f);
        }
    }

    private static final Map<Integer, Act> ACTS = new HashMap<>();
    private static final Map<Integer, Act> VORTICES = new HashMap<>();
    /** Los que ya no deben dibujarse (por ejemplo un jugador que acaba de reventar), y por cuántos ticks. */
    private static final Map<Integer, Integer> HIDDEN = new HashMap<>();
    private static final Map<Integer, Shot> SHOTS = new HashMap<>();
    private static final Deque<Integer> POSED = new ArrayDeque<>();
    private static final Random RND = new Random();

    private Victims() {}

    public static void clear() {
        ACTS.clear();
        VORTICES.clear();
        HIDDEN.clear();
        SHOTS.clear();
        POSED.clear();
    }

    /** Salió volando con esa velocidad. */
    public static void launch(Entity e, Vec3 vel) {
        if (!(e instanceof LivingEntity) || vel.length() < 0.8) return;
        Shot s = new Shot();
        s.pos = s.old = e.getPosition(1f);
        s.vel = vel;
        SHOTS.put(e.getId(), s);
    }

    /** Deja de calcularse aparte: ya chocó o ya no está. */
    static void land(Entity e) {
        SHOTS.remove(e.getId());
    }

    private static void shots(ClientLevel level) {
        LocalPlayer me = Minecraft.getInstance().player;
        SHOTS.entrySet().removeIf(x -> {
            Shot s = x.getValue();
            Entity e = level.getEntity(x.getKey());
            s.age++;
            s.old = s.pos;
            s.turnO = s.turn;
            if (e == null || me == null || s.age > 60 || s.stopped >= 0 && s.weight(0f) <= 0f) return true;
            if (s.stopped >= 0) return false;
            Vec3 mid = new Vec3(0, e.getBbHeight() * 0.5, 0), from = s.pos.add(mid);
            double r = e.getBbWidth() * 0.5;
            BlockHitResult hit = level.clip(new ClipContext(from, from.add(s.vel).add(s.vel.normalize().scale(r)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
            if (hit.getType() == HitResult.Type.BLOCK) {
                s.pos = hit.getLocation().subtract(s.vel.normalize().scale(r)).subtract(mid);
                s.stopped = s.age;
            } else {
                s.pos = s.pos.add(s.vel);
                s.vel = new Vec3(s.vel.x * 0.985, s.vel.y * 0.985 - 0.045, s.vel.z * 0.985);
                s.turn += (float) Math.min(1.1, s.vel.length() * 0.24);
            }
            return false;
        });
    }

    public static void accept(S2CAct m) {
        if (m.ability() < 0) {
            ACTS.remove(m.player());
            return;
        }
        Act a = new Act(m);
        if (a.ability == Ability.BLENDER) {
            if (m.ticks() <= 0) VORTICES.remove(a.player);
            else VORTICES.put(a.player, a);
        } else {
            ACTS.put(a.player, a);
        }
    }

    @Nullable
    public static Act of(int player) {
        return ACTS.get(player);
    }

    @Nullable
    public static Act on(Entity e) {
        for (Act a : ACTS.values()) if (a.victim == e.getId()) return a;
        return null;
    }

    public static Iterable<Act> vortices() {
        return VORTICES.values();
    }

    static void end(Entity e) {
        ACTS.values().removeIf(a -> a.victim == e.getId());
    }

    static void hide(Entity e, int ticks) {
        HIDDEN.put(e.getId(), ticks);
    }

    // ------------------------------------------------------------------ cada tick

    static void tick(ClientLevel level) {
        HIDDEN.replaceAll((k, v) -> v - 1);
        HIDDEN.values().removeIf(v -> v <= 0);
        VORTICES.values().removeIf(a -> ++a.age > a.len + 2);
        Drops.vortex = null;
        for (Act a : VORTICES.values()) {
            Drops.vortex = a.at;
            Drops.vortexRadius = com.telequinesis.core.ServerPsi.VORTEX_RADIUS;
        }
        // si el final se pierde en la red, no se queda colgado; el lanzamiento y el azotón terminan exactos
        ACTS.values().removeIf(a -> ++a.age > a.len + (a.ability == Ability.HURL || a.ability == Ability.SLAM ? 1 : 8));
        shots(level);
        for (Act a : ACTS.values()) {
            if (a.victim < 0 || !(level.getEntity(a.victim) instanceof LivingEntity v)) continue;
            if (Config.BLOOD.get()) bleed(level, a, v);
        }
    }

    /** Lo que va saliendo mientras cede. */
    private static void bleed(ClientLevel level, Act a, LivingEntity v) {
        Blood kind = Blood.of(v);
        float p = a.progress(1f), before = Math.max(0f, (a.age - 2f) / a.len);
        Vec3 c = new Vec3(v.getX(), v.getY() + v.getBbHeight() * 0.55, v.getZ());
        double w = v.getBbWidth();
        switch (a.ability) {
            case TEAR -> {
                float o = Deform.opening(p);
                if (o <= 0.01f) return;
                boolean jerk = pull(p, before, 0.26f, 3);
                Vec3 r = right(level, a.player, 1f);
                double h = v.getBbHeight();
                Vec3 top = new Vec3(v.getX(), v.getY() + h * (0.95 - 0.5 * RND.nextDouble()), v.getZ());
                double s = RND.nextBoolean() ? 1 : -1;
                Drops.spray(top, r.scale(s * 0.5).add(0, 0.8, 0), 0.7, 0.24 + 0.2 * o, jerk ? 26 : 5 * o + 1, 0.055f, kind);
                if (a.age % 3 == 0) Drops.jet(top, r.scale(s * 0.16).add(0, 0.16 + 0.12 * o, 0).add(Drops.ball(0.08)), 0.05, 5, 0.06f, kind);
                if (jerk) {
                    CameraFx.shake(PsiVisual.v3(c), 0.55f + 0.4f * o, 6, 16);
                    GoreEngine.splatBelow(level, c.add(Drops.ball(0.4)), 0.45f + 0.35f * o, kind);
                    GoreEngine.chips(c, 4, 0.18, kind);
                }
            }
            case HEAD -> {
                if (p > 0.35f) Drops.spray(new Vec3(v.getX(), v.getEyeY(), v.getZ()), new Vec3(0, -0.2, 0), 1.0, 0.12, 2.5 * p, 0.035f, kind);
            }
            case CRUSH -> {
                if (!pull(p, before, 0f, 4)) return;
                CameraFx.shake(PsiVisual.v3(c), 0.5f + 0.5f * p, 6, 16);
                Drops.spray(c, Vec3.ZERO, 1, 0.01, 0, 0.05f, kind);
                for (int i = 0; i < 7; i++) {
                    Vec3 d = Drops.ball(1);
                    Drops.jet(c.add(d.scale(w * 0.35)), d.scale(0.22 + 0.2 * p).add(0, 0.05, 0), 0.05, 5, 0.06f, kind);
                }
                Drops.spray(c, new Vec3(0, 0.2, 0), 1.3, 0.26, 18, 0.05f, kind);
                GoreEngine.splatBelow(level, c, 0.4f + 0.5f * p, kind);
                GoreEngine.chips(c, 5, 0.2, kind);
            }
            case HEART -> {
                if (p > 0.35f && a.age % 2 == 0) {
                    Vec3 d = toOwner(level, a.player, v, 1f);
                    Drops.spray(c.add(d.scale(w * 0.4)).add(0, 0.15, 0), d.scale(0.8).add(0, -0.1, 0), 0.6, 0.18, 3, 0.045f, kind);
                }
            }
            case BALL, SPLINTER, DISMANTLE -> {
                if (!pull(p, before, 0f, a.ability == Ability.BALL ? 4 : 5)) return;
                CameraFx.shake(PsiVisual.v3(c), 0.4f + 0.4f * p, 6, 16);
                GoreEngine.chips(c, 4, 0.18, kind);
                MetalFx.sparks(com.telequinesis.client.ClientFx.INSTANCE, PsiVisual.v3(c), V3.UP, 5, 0.26);
            }
            case BURY -> {
                // por las rendijas, con cada apretón
                if (p < 0.4f || !pull(p, before, 0.4f, 3)) return;
                CameraFx.shake(PsiVisual.v3(c), 0.7f, 7, 18);
                for (int i = 0; i < 2; i++) {
                    Vec3 d = Drops.ball(1).multiply(1, 0, 1).normalize();
                    Drops.jet(c.add(d.scale(w * 0.6)), d.scale(0.17).add(0, 0.04, 0), 0.04, 4, 0.05f, kind);
                }
            }
            case STRIP -> {
                if (a.age % 6 == 0) CameraFx.shake(PsiVisual.v3(c), 0.2f, 5, 12);
            }
            default -> { }
        }
    }

    /** ¿En este tick empezó un nuevo jalón? */
    private static boolean pull(float now, float before, float from, int n) {
        float a = (now - from) / (1 - from) * n, b = (before - from) / (1 - from) * n;
        return a > 0 && now < 1f && Math.floor(a) != Math.floor(Math.max(b, -0.001f));
    }

    static Vec3 right(ClientLevel level, int player, float pt) {
        Entity o = level.getEntity(player);
        if (o == null) return new Vec3(1, 0, 0);
        Vec3 l = o.getViewVector(pt), r = new Vec3(-l.z, 0, l.x);
        return r.lengthSqr() < 1.0e-5 ? new Vec3(1, 0, 0) : r.normalize();
    }

    static Vec3 toOwner(ClientLevel level, int player, LivingEntity v, float pt) {
        Entity o = level.getEntity(player);
        if (o == null) return new Vec3(0, 0, 1);
        Vec3 d = o.getPosition(pt).subtract(v.getPosition(pt));
        d = new Vec3(d.x, 0, d.z);
        return d.lengthSqr() < 1.0e-5 ? new Vec3(0, 0, 1) : d.normalize();
    }

    // ------------------------------------------------------------------ dibujo

    private static boolean deforms(Ability a) {
        return a == Ability.TEAR || a == Ability.HEAD || a == Ability.CRUSH || a == Ability.HEART || a == Ability.BALL || a == Ability.SPLINTER || a == Ability.DISMANTLE;
    }

    /** Copia de una pieza de su armadura, en el lugar donde se está viendo. */
    static List<Part> armor(LivingEntity e, EquipmentSlot slot) {
        PoseStack own = new PoseStack();
        Act a = on(e);
        if (posed(e, a)) pose(own, e, a, 1f);
        return Anatomy.armor(e, slot, 1f, own);
    }

    public static void before(RenderLivingEvent.Pre<?, ?> event) {
        if (Anatomy.copying) return;
        LivingEntity e = event.getEntity();
        if (HIDDEN.containsKey(e.getId())) {
            event.setCanceled(true);
            return;
        }
        float pt = event.getPartialTick();
        PoseStack ps = event.getPoseStack();
        Act a = on(e);
        if (a != null && deforms(a.ability) && Config.BLOOD.get() && !e.isInvisible()) {
            List<Part> parts = shape(e, a, pt, new ArrayList<>());
            if (!parts.isEmpty()) {
                MultiBufferSource buffers = event.getMultiBufferSource();
                for (Part p : parts) for (Poly q : p.faces) Piece.emit(q, ps.last().pose(), ps.last().normal(), buffers, event.getPackedLight(), 0xFFFFFF);
                event.setCanceled(true);
                return;
            }
        }
        if (!posed(e, a)) return;
        ps.pushPose();
        POSED.push(e.getId());
        pose(ps, e, a, pt);
    }

    public static void after(RenderLivingEvent.Post<?, ?> event) {
        if (Anatomy.copying) return;
        if (!POSED.isEmpty() && POSED.peek() == event.getEntity().getId()) {
            POSED.pop();
            event.getPoseStack().popPose();
        }
    }

    public static void frame() {
        POSED.clear();
    }

    private static boolean posed(LivingEntity e, @Nullable Act a) {
        Visuals.Held h = Visuals.held(e);
        return a != null && a.ability == Ability.SLAM || SHOTS.containsKey(e.getId()) || h != null && h.amount(1f) > 0.01f;
    }

    /** El modelo ya copiado y deformado según lo que le estén haciendo. */
    static List<Part> shape(LivingEntity e, @Nullable Act a, float pt, List<Integer> sides) {
        PoseStack own = new PoseStack();
        if (posed(e, a)) pose(own, e, a, pt);
        List<Part> parts = Anatomy.of(e, pt, own);
        if (parts.isEmpty() || a == null || !(e.level() instanceof ClientLevel level)) return parts;
        float p = a.progress(pt), t = a.ticks(pt);
        int row = Blood.of(e).ordinal();
        return switch (a.ability) {
            case TEAR -> {
                Vec3 r = right(level, a.player, pt);
                List<Part> out = Deform.tear(parts, r, p, t, e.getId() * 31L, row, sides);
                strands(e, parts, r, p, pt);
                yield out;
            }
            case HEAD -> Deform.swell(parts, p, t);
            case CRUSH -> Deform.crumple(parts, p, t, e.getId() * 31L, Blood.of(e).fresh, 0.46f);
            case HEART -> Deform.chest(parts, toOwner(level, a.player, e, pt), p, t, row);
            case BALL -> Deform.crumple(parts, p, t, e.getId() * 31L, 0xB4B0AA, 1.02f);
            case SPLINTER -> Deform.bristle(parts, p, t, e.getId() * 31L);
            case DISMANTLE -> Deform.apart(parts, p, t);
            default -> parts;
        };
    }

    /** Hebras que unen las dos mitades y se van reventando. */
    private static void strands(LivingEntity e, List<Part> parts, Vec3 right, float p, float pt) {
        float g = Deform.opening(p);
        if (g <= 0.01f) return;
        Blood kind = Blood.of(e);
        if (!kind.liquid) return;
        float[] b = Deform.bounds(parts);
        Deform.Split s = new Deform.Split(b, right, p);
        Vec3 o = e.getPosition(pt);
        Random r = new Random(e.getId() * 77L);
        float h = b[4] - b[1], d = Math.min(b[3] - b[0], b[5] - b[2]) * 0.34f;
        for (int i = 0; i < 13; i++) {
            float y = b[1] + h * (0.12f + 0.78f * r.nextFloat()), k = (r.nextFloat() * 2 - 1) * d, k2 = k + (r.nextFloat() - 0.5f) * 0.12f, y2 = y + (r.nextFloat() - 0.5f) * 0.2f;
            float[] a = {s.cx + s.fx * k, y, s.cz + s.fz * k}, c = {s.cx + s.fx * k2, y2, s.cz + s.fz * k2};
            s.apply(a, 1);
            s.apply(c, -1);
            float x = a[0] - c[0], q = a[1] - c[1], z = a[2] - c[2], gap = (float) Math.sqrt(x * x + q * q + z * z);
            float limit = 0.34f + r.nextFloat() * 0.75f;
            if (gap > limit) continue;
            float w = (0.055f + r.nextFloat() * 0.05f) * (1.05f - gap / limit);
            GoreRender.strand(o.add(a[0], a[1], a[2]), o.add(c[0], c[1], c[2]), 0.22f * gap, w, kind);
        }
    }

    // ------------------------------------------------------------------ postura completa

    /** Inclina, sacude o traslada el cuerpo entero antes de dibujarlo. */
    private static void pose(PoseStack ps, LivingEntity e, @Nullable Act a, float pt) {
        if (a != null && a.ability == Ability.SLAM && e.level().getEntity(a.player) instanceof LivingEntity owner) {
            whip(ps, e, a, owner, pt);
            return;
        }
        Shot s = SHOTS.get(e.getId());
        if (s != null) {
            // da vueltas en el aire como muñeco
            float k = s.weight(pt), mid = e.getBbHeight() * 0.5f;
            Vec3 d = s.old.lerp(s.pos, pt).subtract(e.getPosition(pt)).scale(k);
            ps.translate(d.x, d.y + mid, d.z);
            float l = (float) Math.sqrt(s.vel.x * s.vel.x + s.vel.z * s.vel.z);
            if (l > 1.0e-3f) ps.mulPose(new Quaternionf().rotationAxis(Mth.lerp(pt, s.turnO, s.turn) * k, (float) (s.vel.z / l), 0f, (float) (-s.vel.x / l)));
            ps.translate(0f, -mid, 0f);
            return;
        }
        Visuals.Held h = Visuals.held(e);
        float w = h == null ? 0f : h.amount(pt);
        if (w <= 0.01f) return;
        float t = e.tickCount + pt, k = e.getId() * 1.37f, mid = e.getBbHeight() * 0.5f;
        // mientras más esfuerzo, más tiembla y menos se balancea
        float p = a == null ? 0f : a.progress(pt), calm = 1f - 0.8f * p;
        float dx = (float) (e.getX() - e.xo), dz = (float) (e.getZ() - e.zo), lean = 55f;
        ps.translate(0f, mid + Mth.sin(t * 0.09f + k) * 0.05f * w * calm, 0f);
        ps.mulPose(Axis.XP.rotationDegrees((Mth.sin(t * 0.083f + k) * 13f * calm + Mth.clamp(dz * lean, -38f, 38f)) * w));
        ps.mulPose(Axis.ZP.rotationDegrees((Mth.cos(t * 0.067f + k * 2f) * 15f * calm - Mth.clamp(dx * lean, -38f, 38f)) * w));
        ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.041f + k) * 22f * w * calm));
        if (a != null && a.ability == Ability.BURY) {
            // las láminas lo van aplastando: cabe cada vez en menos espacio
            float q = Mth.clamp((p - 0.38f) / 0.62f, 0f, 1f), thin = 1f - 0.46f * q;
            ps.translate(0f, -mid * 0.32f * q, 0f);
            ps.scale(thin, 1f - 0.34f * q, thin);
        }
        if (a != null && (a.ability == Ability.HURL || a.ability == Ability.STRIP)) {
            float j = (a.ability == Ability.STRIP ? 0.03f : 0.05f) * p;
            ps.translate(Mth.sin(t * 9.1f) * j, Mth.sin(t * 7.7f) * j, Mth.cos(t * 8.3f) * j);
        }
        ps.translate(0f, -mid, 0f);
    }

    /** Azotado: el cuerpo sigue el arco y cae de lado, con la cabeza por delante. */
    private static void whip(PoseStack ps, LivingEntity e, Act a, LivingEntity owner, float pt) {
        float t = a.ticks(pt);
        double yaw = Mth.rotLerp(pt, owner.yRotO, owner.getYRot());
        Vec3 p = Flail.at(owner.getPosition(pt), yaw, t, a.at), d = Flail.dir(t, yaw), own = e.getPosition(pt);
        float turn = (float) Math.toRadians(90 - Whip.angle(t));
        float h = e.getBbHeight() * 0.5f, w = e.getBbWidth() * 0.5f;
        float up = Math.abs(Mth.cos(turn)) * h + Math.abs(Mth.sin(turn)) * w;
        ps.translate(p.x - own.x, Math.max(p.y, owner.getY() + 0.02) - own.y + up, p.z - own.z);
        ps.mulPose(new Quaternionf().rotationAxis(turn, (float) d.z, 0f, (float) -d.x));
        ps.translate(0f, -h, 0f);
    }

    /** Dónde se ve de verdad (al azotarlo, el cliente lo dibuja en otro lugar que el servidor). */
    public static V3 center(LivingEntity e, float pt) {
        Act a = on(e);
        if (a != null && a.ability == Ability.SLAM && e.level().getEntity(a.player) instanceof LivingEntity owner) {
            float t = a.ticks(pt), turn = (float) Math.toRadians(90 - Whip.angle(t));
            Vec3 p = Flail.at(owner.getPosition(pt), Mth.rotLerp(pt, owner.yRotO, owner.getYRot()), t, a.at);
            return new V3(p.x, Math.max(p.y, owner.getY() + 0.02) + Math.abs(Mth.cos(turn)) * e.getBbHeight() * 0.5 + Math.abs(Mth.sin(turn)) * e.getBbWidth() * 0.5, p.z);
        }
        Shot s = SHOTS.get(e.getId());
        Vec3 p = s == null ? e.getPosition(pt) : e.getPosition(pt).lerp(s.old.lerp(s.pos, pt), s.weight(pt));
        return new V3(p.x, p.y + e.getBbHeight() * 0.5, p.z);
    }
}
