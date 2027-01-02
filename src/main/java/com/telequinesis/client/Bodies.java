package com.telequinesis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.telequinesis.anim.M3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/** Mob estirado mientras lo agarras, y el cuerpo sin cabeza + la cabeza suelta. */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class Bodies {
    static final class Corpse {
        LivingEntity e;
        int age;
        double x, y, z, px, py, pz, vy, tilt, ptilt;
        float yaw;
        boolean land, hasHead, bone;
        double hx, hy, hz, hpx, hpy, hpz, hvx, hvy, hvz, roll, proll;
        boolean headRest;
    }
    static final int LIFE = 200;
    static final List<Corpse> LIST = new ArrayList<>();

    private Bodies() {}

    static boolean hides(LivingEntity e) {
        for (Corpse c : LIST) if (c.e == e) return true;
        return false;
    }
    private static LivingEntityRenderer renderer(LivingEntity e) {
        EntityRenderer r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        return r instanceof LivingEntityRenderer l ? l : null;
    }

    /** Busca las piezas de la cabeza segun el tipo de modelo. */
    static List<ModelPart> headParts(EntityModel model) {
        List<ModelPart> out = new ArrayList<>();
        if (model instanceof HumanoidModel h) { out.add(h.head); out.add(h.hat); return out; }
        if (model instanceof HierarchicalModel h) {
            try { out.add(h.root().getChild("head")); } catch (NoSuchElementException ignored) { }
            return out;
        }
        if (model instanceof AgeableListModel) {
            // Los dos metodos abstractos sin parametros regresan: piezas de la cabeza y piezas del cuerpo. La cabeza trae menos.
            List<ModelPart> best = null;
            try {
                for (Method m : AgeableListModel.class.getDeclaredMethods()) {
                    if (!Modifier.isAbstract(m.getModifiers()) || m.getParameterCount() != 0 || m.getReturnType() != Iterable.class) continue;
                    m.setAccessible(true);
                    List<ModelPart> parts = new ArrayList<>();
                    for (Object o : (Iterable<?>) m.invoke(model)) parts.add((ModelPart) o);
                    if (!parts.isEmpty() && (best == null || parts.size() < best.size())) best = parts;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
            if (best != null) out.addAll(best);
        }
        return out;
    }

    static void decapitate(LivingEntity e, float playerYaw) {
        LivingEntityRenderer r = renderer(e);
        if (r == null || hides(e)) return;
        Corpse c = new Corpse();
        c.e = e;
        c.x = c.px = e.getX(); c.y = c.py = e.getY(); c.z = c.pz = e.getZ();
        c.yaw = e.yBodyRot;
        c.bone = e instanceof AbstractSkeleton;
        List<ModelPart> head = headParts(r.getModel());
        c.hasHead = !head.isEmpty();
        double neckY = e.getBbHeight() * .8, neckZ = 0;
        if (c.hasHead) { neckY = Math.max(.1, 1.501 - head.get(0).y / 16); neckZ = -head.get(0).z / 16; }
        double a = Math.toRadians(c.yaw);
        c.hx = c.hpx = c.x - Math.sin(a) * neckZ; c.hz = c.hpz = c.z + Math.cos(a) * neckZ; c.hy = c.hpy = c.y + neckY + .25;
        // sale hacia la izquierda del jugador, como el jalon del video
        double p = Math.toRadians(playerYaw), lx = Math.cos(p), lz = Math.sin(p);
        c.hvx = lx * .24; c.hvz = lz * .24; c.hvy = .22;
        LIST.add(c);
        if (LIST.size() > 12) LIST.remove(0);
        Fx.blood(c.hx, c.hy - .2, c.hz, lx * .35, 1, lz * .35, 90, .26, c.bone);
        Fx.blood(c.hx, c.hy - .2, c.hz, lx, .5, lz, 35, .3, c.bone);
        Fx.spark(M3.v(c.hx, c.hy, c.hz), 10, .14);
    }

    static void tick(ClientLevel level) {
        for (int i = LIST.size() - 1; i >= 0; i--) {
            Corpse c = LIST.get(i);
            if (++c.age > LIFE) { LIST.remove(i); continue; }
            c.px = c.x; c.py = c.y; c.pz = c.z; c.ptilt = c.tilt; c.hpx = c.hx; c.hpy = c.hy; c.hpz = c.hz; c.proll = c.roll;
            if (c.age > 3) {
                c.vy -= .05;
                double step = c.vy;
                AABB box = new AABB(c.x - .2, c.y, c.z - .2, c.x + .2, c.y + .3, c.z + .2);
                if (level.noCollision(box.expandTowards(0, step, 0))) c.y += step;
                else { if (!c.land) play(level, c.x, c.y, c.z, com.telequinesis.ModStuff.FLESH.get(), 1f, .8f); c.land = true; c.vy = 0; c.y = Math.floor(c.y * 16) / 16; }
                if (c.land) c.tilt = Math.min(1, c.tilt + .1);
            }
            if (c.age < 34) Fx.blood(c.x, c.y + M3.mix(c.hasHead ? 1.3 : .6, .25, c.tilt), c.z, 0, 1, 0, c.age < 14 ? 5 : 1, c.age < 14 ? .2 : .08, c.bone);
            if (c.hasHead && !c.headRest) {
                c.hvy -= .045;
                c.roll += .35;
                AABB h = new AABB(c.hx - .2, c.hy - .24, c.hz - .2, c.hx + .2, c.hy + .2, c.hz + .2);
                if (!level.noCollision(h.move(c.hvx, 0, c.hvz))) { c.hvx *= -.3; c.hvz *= -.3; }
                if (level.noCollision(h.move(0, c.hvy, 0))) c.hy += c.hvy;
                else {
                    if (c.hvy < -.1) play(level, c.hx, c.hy, c.hz, com.telequinesis.ModStuff.THUD.get(), .7f, 1.5f);
                    c.hvy *= -.3; c.hvx *= .5; c.hvz *= .5;
                    if (Math.abs(c.hvy) < .05) { c.headRest = true; c.roll = Math.rint(c.roll / (Math.PI / 2)) * Math.PI / 2; }
                }
                c.hx += c.hvx; c.hz += c.hvz;
                if (c.age % 2 == 0) Fx.blood(c.hx, c.hy, c.hz, 0, 0, 0, 1, .05, c.bone);
            }
        }
    }

    private static void play(ClientLevel l, double x, double y, double z, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        l.playLocalSound(x, y, z, s, net.minecraft.sounds.SoundSource.PLAYERS, vol, pitch, false);
    }
    private static void setup(EntityModel m, LivingEntity e, float pt) {
        m.young = e.isBaby(); m.riding = false; m.attackTime = 0;
        m.prepareMobModel(e, 0, 0, pt);
        m.setupAnim(e, 0, 0, e.tickCount + pt, 0, 0);
    }
    private static void modelSpace(PoseStack ps, LivingEntity e) {
        ps.scale(-1, -1, 1);
        if (e instanceof Player) ps.scale(.9375f, .9375f, .9375f);
        ps.translate(0, -1.501f, 0);
    }

    /** Dibuja un humanoide con brazos y piernas extendidos. Regresa false si ese mob no se puede estirar. */
    static boolean stretched(LivingEntity e, PoseStack ps, MultiBufferSource buffers, int light, float pt, double tension) {
        LivingEntityRenderer r = renderer(e);
        if (r == null || !(r.getModel() instanceof HumanoidModel h)) return false;
        for (var stack : e.getArmorSlots()) if (!stack.isEmpty()) return false; // con armadura se dibuja normal para no perderla
        setup(h, e, pt);
        float t = e.tickCount + pt, n = (float) (.09 + .09 * tension);
        h.head.xRot = -.35f + n * (float) Math.sin(t * .25); h.head.yRot = 2 * n * (float) Math.sin(t * .15);
        h.hat.copyFrom(h.head);
        h.rightArm.xRot = n * (float) Math.sin(t * .25); h.rightArm.yRot = 0; h.rightArm.zRot = 1.9f + n * (float) Math.sin(t * .35);
        h.leftArm.xRot = -n * (float) Math.sin(t * .25); h.leftArm.yRot = 0; h.leftArm.zRot = -1.9f + n * (float) Math.sin(t * .31);
        h.rightLeg.xRot = n * (float) Math.sin(t * .3); h.rightLeg.zRot = .26f;
        h.leftLeg.xRot = -n * (float) Math.sin(t * .3); h.leftLeg.zRot = -.26f;
        if (h instanceof net.minecraft.client.model.PlayerModel p) {
            p.rightSleeve.copyFrom(p.rightArm); p.leftSleeve.copyFrom(p.leftArm); p.rightPants.copyFrom(p.rightLeg); p.leftPants.copyFrom(p.leftLeg);
        }
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - net.minecraft.util.Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        modelSpace(ps, e);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(r.getTextureLocation(e)));
        h.renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        ps.popPose();
        h.rightLeg.zRot = 0; h.leftLeg.zRot = 0; h.rightArm.zRot = 0; h.leftArm.zRot = 0;
        return true;
    }

    static void render(PoseStack ps, MultiBufferSource buffers, ClientLevel level, double cx, double cy, double cz, float pt) {
        for (Corpse c : LIST) {
            LivingEntityRenderer r = renderer(c.e);
            if (r == null) continue;
            EntityModel model = r.getModel();
            setup(model, c.e, 0);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(r.getTextureLocation(c.e)));
            List<ModelPart> head = headParts(model);
            double x = M3.mix(c.px, c.x, pt), y = M3.mix(c.py, c.y, pt), z = M3.mix(c.pz, c.z, pt), tilt = M3.mix(c.ptilt, c.tilt, pt);
            float sink = c.age > LIFE - 20 ? (c.age + pt - LIFE + 20) * .03f : 0;
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(x, y + .5, z));

            boolean[] was = new boolean[head.size()];
            for (int i = 0; i < was.length; i++) { was[i] = head.get(i).visible; head.get(i).visible = false; }
            ps.pushPose();
            ps.translate(x - cx, y - cy + tilt * tilt * .14 - sink, z - cz);
            ps.mulPose(Axis.YP.rotationDegrees(180 - c.yaw));
            ps.mulPose(Axis.XP.rotationDegrees((float) (90 * tilt * tilt)));
            modelSpace(ps, c.e);
            model.renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            ps.popPose();
            for (int i = 0; i < was.length; i++) head.get(i).visible = was[i];

            if (!c.hasHead || head.isEmpty()) continue;
            double hx = M3.mix(c.hpx, c.hx, pt), hy = M3.mix(c.hpy, c.hy, pt), hz = M3.mix(c.hpz, c.hz, pt);
            ps.pushPose();
            ps.translate(hx - cx, hy - cy - sink, hz - cz);
            ps.mulPose(Axis.YP.rotationDegrees(180 - c.yaw));
            ps.mulPose(Axis.ZP.rotation((float) M3.mix(c.proll, c.roll, pt)));
            ps.scale(-1, -1, 1);
            ps.translate(0, .25, 0);
            float ox = head.get(0).x, oy = head.get(0).y, oz = head.get(0).z;
            for (ModelPart p : head) {
                float sx = p.x, sy = p.y, sz = p.z, rx = p.xRot, ry = p.yRot;
                p.x -= ox; p.y -= oy; p.z -= oz; p.xRot = 0; p.yRot = 0;
                p.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
                p.x = sx; p.y = sy; p.z = sz; p.xRot = rx; p.yRot = ry;
            }
            ps.popPose();
        }
    }
}
