package com.telequinesis.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.telequinesis.Net;
import com.telequinesis.Telequinesis;
import com.telequinesis.anim.Act;
import com.telequinesis.anim.M3;
import com.telequinesis.anim.Pose;
import com.telequinesis.client.ClientState.Playing;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

@Mod.EventBusSubscriber(modid = Telequinesis.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    private static Playing mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? null : ClientState.PLAYING.get(mc.player.getId());
    }
    private static boolean slim(AbstractClientPlayer p) { return "slim".equals(p.getModelName()); }

    // ---------- teclas y clics ----------
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getConnection() != null) {
            while (Keys.GRAB.consumeClick()) Net.CHANNEL.sendToServer(new Net.Input(Net.KEY_GRAB));
            while (Keys.WAVE.consumeClick()) Net.CHANNEL.sendToServer(new Net.Input(Net.KEY_WAVE));
        }
        ClientState.tick(mc);
    }
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered ev) {
        Playing p = mine();
        if (p == null || p.act == Act.RELEASE) return;
        double s = p.secs(0);
        if (p.act != Act.GRAB && s > p.act.hitTime() + .2) return;
        ev.setCanceled(true);
        ev.setSwingHand(false);
        if (p.act != Act.GRAB || s < p.act.hitTime()) return;
        if (ev.isAttack()) Net.CHANNEL.sendToServer(new Net.Input(Net.KEY_RIP));
        else if (ev.isUseItem()) Net.CHANNEL.sendToServer(new Net.Input(Net.KEY_THROW));
    }

    @SubscribeEvent
    public static void onWheel(InputEvent.MouseScrollingEvent ev) {
        Playing p = mine();
        if (p == null || p.act != Act.GRAB || ev.getScrollDelta() == 0) return;
        ev.setCanceled(true); // que no cambie de objeto mientras traes un mob
        if (p.secs(0) < p.act.hitTime()) return;
        ClientState.scrollAt = ClientState.ticks;
        Net.CHANNEL.sendToServer(new Net.Input(ev.getScrollDelta() > 0 ? Net.KEY_FAR : Net.KEY_NEAR));
    }

    // ---------- jugador con codos y rodillas ----------
    @SubscribeEvent
    public static void onPlayer(RenderPlayerEvent.Pre ev) {
        if (!(ev.getEntity() instanceof AbstractClientPlayer who) || Bodies.hides(who)) return;
        Playing p = ClientState.PLAYING.get(who.getId());
        if (p == null || who.isInvisible() || !who.isAlive()) return;
        float pt = ev.getPartialTick();
        ev.setCanceled(true);
        Rig.build(ClientState.pose(p, who, pt, false), Rig.Place.feet(M3.v(0, 0, 0), who.getViewYRot(pt)), slim(who), false, ev.getPoseStack().last(),
                ev.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(who.getSkinTextureLocation())), ev.getPackedLight(), who.hurtTime > 0);
    }
    @SubscribeEvent
    public static void onHand(RenderHandEvent ev) {
        if (mine() != null) ev.setCanceled(true);
    }

    // ---------- mob agarrado o sin cabeza ----------
    @SubscribeEvent
    public static void onLiving(RenderLivingEvent.Pre<?, ?> ev) {
        LivingEntity e = ev.getEntity();
        if (Bodies.hides(e)) { ev.setCanceled(true); return; }
        if (!e.isAlive() || e.hurtTime > 0) return;
        Playing h = ClientState.holderOf(e);
        if (h == null) return;
        double tension = h.act == Act.RIP || h.act == Act.THROW ? M3.clamp(h.secs(0) / h.act.hitTime()) : 0;
        if (Bodies.stretched(e, ev.getPoseStack(), ev.getMultiBufferSource(), ev.getPackedLight(), ev.getPartialTick(), tension)) ev.setCanceled(true);
    }

    // ---------- efectos del mundo ----------
    private static Rig.Place place(AbstractClientPlayer who, float pt, boolean fp) {
        if (fp) {
            Vec3 e = who.getEyePosition(pt);
            return Rig.Place.eye(M3.v(e.x, e.y, e.z), who.getViewYRot(pt), who.getViewXRot(pt));
        }
        Vec3 f = who.getPosition(pt);
        return Rig.Place.feet(M3.v(f.x, f.y, f.z), who.getViewYRot(pt));
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent ev) {
        boolean solids = ev.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (!solids && ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = ev.getPartialTick();
        Camera cam = ev.getCamera();
        Vec3 c = cam.getPosition();
        PoseStack ps = ev.getPoseStack();
        boolean fpView = mc.options.getCameraType().isFirstPerson() && cam.getEntity() == mc.player;

        if (solids) {
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            Bodies.render(ps, buffers, mc.level, c.x, c.y, c.z, pt);
            Playing p = mine();
            if (p != null && fpView && !mc.options.hideGui) {
                // los brazos se dibujan desde el ojo
                ps.pushPose();
                int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(c));
                Rig.Place at = Rig.Place.eye(M3.v(0, 0, 0), mc.player.getViewYRot(pt), mc.player.getViewXRot(pt));
                Rig.build(ClientState.pose(p, mc.player, pt, true), at, slim(mc.player), true, ps.last(),
                        buffers.getBuffer(RenderType.entityCutoutNoCull(mc.player.getSkinTextureLocation())), light, false);
                ps.popPose();
            }
            buffers.endBatch();
            return;
        }

        if (Fx.BITS.isEmpty() && ClientState.PLAYING.isEmpty() && ClientState.DOMES.isEmpty()) return;
        var l = cam.getLeftVector();
        var u = cam.getUpVector();
        Fx.Draw d = new Fx.Draw(ps.last().pose(), c.x, c.y, c.z, M3.v(-l.x(), -l.y(), -l.z()), M3.v(u.x(), u.y(), u.z()));

        d.begin(false);
        Fx.drawBits(d, pt, false);
        RenderSystem.depthMask(true);
        d.end();

        RenderSystem.depthMask(false);
        d.begin(false);
        energy(mc, d, pt, fpView, true);
        d.end();
        d.begin(true);
        energy(mc, d, pt, fpView, false);
        Fx.drawBits(d, pt, true);
        d.end();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    private static void energy(Minecraft mc, Fx.Draw d, float pt, boolean fpView, boolean dark) {
        double t = (ClientState.ticks % 72000 + pt) / 20.0;
        for (Map.Entry<Integer, Playing> en : ClientState.PLAYING.entrySet()) {
            if (!(mc.level.getEntity(en.getKey()) instanceof AbstractClientPlayer who)) continue;
            Playing p = en.getValue();
            boolean fp = fpView && who == mc.player;
            Pose pose = ClientState.pose(p, who, pt, fp);
            Rig r = Rig.build(pose, place(who, pt, fp), slim(who), false, null, null, 0, false);
            double s = p.secs(pt);
            if (p.act == Act.WAVE) {
                double k = s < p.act.hitTime() ? M3.smooth(.6, 2.1, s) : 0;
                double[] at = fp ? M3.add(ClientState.center(who, pt), M3.mul(dir(who, pt), 1.2)) : r.chest;
                Fx.charge(d, at, t, k, dark);
                continue;
            }
            Entity e = mc.level.getEntity(p.target);
            double k = ClientState.grip(p, pt);
            if (e == null || k <= .01) continue;
            double[] mob = ClientState.center(e, pt);
            double load = p.act == Act.THROW && s < p.act.hitTime() ? M3.smooth(.8, 2, s) : 0;
            double both = p.act == Act.RIP ? M3.smooth(.6, .95, s) * k : load * .8;
            Fx.tentacles(d, r.rightHand, mob, e.getBbWidth(), e.getBbHeight(), t, k, 8, 0, dark);
            if (both > 0) Fx.tentacles(d, r.leftHand, mob, e.getBbWidth(), e.getBbHeight(), t, both, 5, 9, dark);
            if (load > 0 && !dark) d.glow(M3.mix(r.rightHand, r.leftHand, .5), .5 * load, .1f, 1, .35f, (float) (.6 * load));
        }
        for (ClientState.Dome o : ClientState.DOMES) Fx.dome(d, o.at, (ClientState.ticks + pt - o.start) / 20, 10, dark);
    }
    private static double[] dir(Entity e, float pt) {
        Vec3 v = e.getViewVector(pt);
        return M3.v(v.x, v.y, v.z);
    }

    // ---------- temblor de camara ----------
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles ev) {
        if (ClientState.shake < .02) return;
        double t = ClientState.ticks + ev.getPartialTick();
        ev.setPitch((float) (ev.getPitch() + Math.sin(t * 3.1) * ClientState.shake * 1.6));
        ev.setYaw((float) (ev.getYaw() + Math.sin(t * 3.7 + 1) * ClientState.shake * 1.6));
        ev.setRoll((float) (ev.getRoll() + Math.sin(t * 2.9 + 2) * ClientState.shake * 2));
    }
}
