package com.telequinesis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.Telequinesis;
import com.telequinesis.anim.M3;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.gore.GoreRender;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.client.gui.PowerTab;
import com.telequinesis.client.mag.Uproot;
import com.telequinesis.core.Ability;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** Controles, cámara y ganchos de dibujo. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static ClientLevel lastLevel;
    /** El clic ya hizo algo: hasta que se suelte el botón, no hace nada más. */
    private static boolean leftSpent, rightSpent;
    /** Letra que sigue apretada y qué poder depende de ella; -1 = ninguna. */
    private static int heldKey = -1;
    private static Ability heldFor;
    /** El clic izquierdo sigue abajo aventando metal. */
    private static boolean firing;
    private static boolean jumpDown, wasGameFlying;
    private static int jumpTimer, punchWait;
    private static final Map<Integer, LoopSound[]> LOOPS = new HashMap<>();

    private ClientEvents() {}

    // ------------------------------------------------------------------ ticks y controles

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END) {
            // entre las láminas nada lo mueve de su lugar
            PsiVisual v = Visuals.local();
            if (mc.player != null && v != null && v.domed()) mc.player.setDeltaMovement(0, Math.min(0, mc.player.getDeltaMovement().y), 0);
            return;
        }
        checkLevel();
        if (mc.level == null || mc.player == null) return;
        keys(mc, mc.player);
        if (mc.isPaused()) return;
        if (punchWait > 0) punchWait--;
        Focus.tick(mc.player);
        keepPunching(mc, mc.player);
        GoreEngine.tick(mc.level, mc.player);
        Visuals.tick(mc.level);
        LevelFx.tick(mc.level);
        ClientFx.INSTANCE.tick();
        CameraFx.tick();
        Hud.tick();
        FlightController.tick(mc.player, Visuals.local());
        loops(mc);
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) Focus.turn(Minecraft.getInstance());
    }

    /** Con el botón apretado sigue golpeando al mismo. */
    private static void keepPunching(Minecraft mc, LocalPlayer p) {
        PsiVisual v = Visuals.local();
        if (punchWait > 0 || leftSpent || mc.screen != null || !mc.options.keyAttack.isDown() || Focus.target() == null) return;
        if (v == null || !v.active() || v.held() >= 0 || v.armed() || v.domed() || Uproot.aiming() || !p.getMainHandItem().isEmpty()) return;
        punch(Focus.strike(p, true));
    }

    private static void punch(LivingEntity at) {
        punchWait = 5;
        Net.send(Action.PUNCH, at == null ? 0 : at.getId() + 1);
    }

    /** Golpe normal del juego, con arma o con el poder apagado: si está a la mano le da aunque la mira todavía no llegue. */
    private static void hit(InputEvent.InteractionKeyMappingTriggered event, Minecraft mc, LocalPlayer p) {
        boolean onHim = mc.hitResult instanceof EntityHitResult;
        LivingEntity at = Focus.strike(p, false);
        if (at == null || onHim || mc.gameMode == null) return;
        event.setSwingHand(false);
        event.setCanceled(true);
        if (p.getAttackStrengthScale(0.5f) < 0.6f) return;
        if (at.getBoundingBox().distanceToSqr(p.getEyePosition()) < 9) mc.gameMode.attack(p, at);
        p.swing(InteractionHand.MAIN_HAND);
    }

    /** Al cambiar de mundo se olvida todo lo anterior. También se llama al recibir datos del servidor. */
    static void checkLevel() {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == lastLevel) return;
        lastLevel = now;
        forget();
    }

    private static void forget() {
        Visuals.clear();
        LevelFx.clear();
        GoreEngine.clear();
        ClientFx.INSTANCE.clear();
        FlightController.reset();
        Focus.clear();
        LOOPS.clear();
        leftSpent = rightSpent = firing = jumpDown = wasGameFlying = false;
        heldKey = -1;
        jumpTimer = 0;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
    }

    private static void keys(Minecraft mc, LocalPlayer p) {
        PsiVisual v = Visuals.local();
        boolean on = v != null && v.active();
        while (Keys.POWER.consumeClick()) Net.send(Action.TOGGLE_POWER);
        while (Keys.MENU.consumeClick()) Net.send(Action.OPEN_MENU, 2);
        while (Keys.NEXT.consumeClick()) {
            Uproot.cancel();
            Net.send(Action.SECT);
        }
        KeyMapping[] slots = Keys.slots();
        for (int i = 0; i < slots.length; i++) {
            while (slots[i].consumeClick()) {
                Ability a = on ? v.sect().slot(i) : null;
                if (a != null) press(p, v, a, i);
            }
        }
        if (heldKey >= 0 && !slots[heldKey].isDown()) {
            heldKey = -1;
            Net.send(Action.LIFT, heldFor.ordinal());
        }
        if (firing && !mc.options.keyAttack.isDown()) {
            firing = false;
            Net.send(Action.TRIGGER, 1);
        }
        if (!mc.options.keyAttack.isDown()) leftSpent = false;
        if (!mc.options.keyUse.isDown()) rightSpent = false;
        doubleJump(mc, p, v, on);
    }

    private static void press(LocalPlayer p, PsiVisual v, Ability a, int key) {
        Hud.pressed(a);
        if (a == Ability.UPROOT && !v.clod()) {
            // primero se elige el tamaño: todavía no hay nada que pedirle al servidor
            Uproot.key();
            return;
        }
        Uproot.cancel();
        Net.send(Action.CAST, a.ordinal() + (p.isShiftKeyDown() ? 100 : 0));
        if (a == Ability.HEAD || a == Ability.DOME || a == Ability.METEOR) {
            heldKey = key;
            heldFor = a;
        }
    }

    /** Doble toque al salto: vuela o deja de volar. */
    private static void doubleJump(Minecraft mc, LocalPlayer p, PsiVisual v, boolean on) {
        boolean down = mc.screen == null && mc.options.keyJump.isDown();
        boolean toggle = false;
        if (jumpTimer > 0) jumpTimer--;
        if (down && !jumpDown) {
            if (jumpTimer > 0) {
                toggle = true;
                jumpTimer = 0;
            } else {
                jumpTimer = 9;
            }
        }
        jumpDown = down;
        boolean game = p.getAbilities().flying;
        // en creativo el juego también usa el doble salto: aquí se le gana
        if (on && !v.flying() && game && !wasGameFlying && !p.isSpectator()) toggle = true;
        wasGameFlying = game;
        if (!on || !toggle || p.isPassenger() || p.isFallFlying() || p.isInWater() && !v.flying()) return;
        Net.send(Action.FLIGHT, v.flying() ? 0 : 1);
        Hud.pressed(Ability.FLIGHT);
        if (p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        wasGameFlying = false;
    }

    /**
     * Con alguien agarrado: izquierdo lo abre, derecho lo estrella. Con metal listo: izquierdo lo avienta, derecho lo junta.
     * Sin nada de eso y con la mano vacía, izquierdo golpea.
     */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        PsiVisual v = Visuals.local();
        if (p == null || v == null) return;
        if (!v.active()) {
            if (event.isAttack() && v.hasPower()) hit(event, mc, p);
            return;
        }
        boolean holding = v.held() >= 0, aiming = !holding && Uproot.aiming(), armed = !holding && !aiming && v.armed();
        if (event.isAttack()) {
            if (v.domed()) {
                leftSpent = true;
            } else if (holding && !leftSpent) {
                leftSpent = true;
                Net.send(Action.CAST, Ability.TEAR.ordinal());
                Hud.pressed(Ability.TEAR);
            } else if (aiming && !leftSpent) {
                leftSpent = true;
                Net.send(Action.UPROOT, Uproot.take());
                Hud.pressed(Ability.TEAR);
            } else if (armed && !leftSpent) {
                leftSpent = firing = true;
                Net.send(Action.TRIGGER, 0);
                Hud.pressed(Ability.TEAR);
            } else if (!holding && !leftSpent) {
                if (!p.getMainHandItem().isEmpty()) {
                    hit(event, mc, p);
                    return;
                }
                LivingEntity at = Focus.strike(p, true);
                boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
                if (at == null && block && !v.flying()) return;
                if (punchWait == 0) punch(at);
            }
            event.setSwingHand(false);
            event.setCanceled(true);
        } else if (event.isUseItem()) {
            if (!holding && !aiming && !armed && !v.domed() && !rightSpent) return;
            if (!rightSpent && event.getHand() == InteractionHand.MAIN_HAND) {
                rightSpent = true;
                Hud.pressed(Ability.HURL);
                if (holding) Net.send(Action.CAST, Ability.HURL.ordinal());
                else if (aiming) Uproot.cancel();
                else if (armed) Net.send(Action.TRIGGER, 2);
            }
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** La rueda del ratón acerca o aleja lo que se sostiene, o cambia el tamaño de lo que se va a arrancar. */
    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        PsiVisual v = Visuals.local();
        if (v == null || event.getScrollDelta() == 0) return;
        if (Uproot.aiming()) Uproot.scroll(event.getScrollDelta() > 0);
        else if (v.held() >= 0) Net.send(Action.SCROLL, event.getScrollDelta() > 0 ? 1 : 0);
        else return;
        event.setCanceled(true);
    }

    /** Detrás de las láminas no se camina: hay que soltar la letra para salir. */
    @SubscribeEvent
    public static void walk(MovementInputUpdateEvent event) {
        PsiVisual v = Visuals.local();
        if (v == null || !v.domed() || event.getEntity() != Minecraft.getInstance().player) return;
        event.getInput().forwardImpulse = 0f;
        event.getInput().leftImpulse = 0f;
        event.getInput().jumping = false;
    }

    /** Con quinientos de vida los corazones taparían media pantalla: se cambian por una barra. */
    @SubscribeEvent
    public static void hearts(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.PLAYER_HEALTH.type() && Hud.health(event.getGuiGraphics())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------ sonidos continuos

    private static void loops(Minecraft mc) {
        LOOPS.keySet().removeIf(id -> !Visuals.all().containsKey(id));
        for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
            if (!(mc.level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) continue;
            PsiVisual v = e.getValue();
            LoopSound[] s = LOOPS.computeIfAbsent(e.getKey(), k -> new LoopSound[3]);
            if (v.flyAmount(1f) > 0.05f && (s[0] == null || s[0].isStopped())) {
                s[0] = new LoopSound(ModRegistry.S_FLY.get(), p, v, x -> x.flyAmount(1f) * (0.16 + 0.34 * Math.abs(x.forwardAmount(1f)) + 0.6 * x.turboAmount(1f)), 0.75f, 0.65f);
                mc.getSoundManager().play(s[0]);
            }
            if (v.holdAmount(1f) > 0.05f && (s[1] == null || s[1].isStopped())) {
                s[1] = new LoopSound(ModRegistry.S_HOLD.get(), p, v, x -> x.holdAmount(1f) * (0.30 + 0.3 * x.strainAmount(1f)), 0.80f, 0.35f);
                mc.getSoundManager().play(s[1]);
            }
            if (v.hum() > 0.05f && (s[2] == null || s[2].isStopped())) {
                s[2] = new LoopSound(ModRegistry.S_MAGNET.get(), p, v, x -> 0.42 * x.hum(), 0.85f, 0.4f);
                mc.getSoundManager().play(s[2]);
            }
        }
    }

    // ------------------------------------------------------------------ cámara

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        float pt = (float) event.getPartialTick();
        event.setPitch(event.getPitch() + CameraFx.offset(0, pt));
        event.setYaw(event.getYaw() + CameraFx.offset(1, pt));
        float roll = event.getRoll() + CameraFx.offset(2, pt);
        PsiVisual v = Visuals.local();
        if (v != null && Minecraft.getInstance().options.getCameraType().isFirstPerson()) roll += v.bankAmount(pt) * v.flyAmount(pt) * 0.32f;
        event.setRoll(roll);
    }

    @SubscribeEvent
    public static void fov(ComputeFovModifierEvent event) {
        PsiVisual v = Visuals.get(event.getPlayer());
        if (v == null) return;
        float k = 1f + 0.05f * v.flyAmount(1f) * Math.max(0f, v.forwardAmount(1f)) + 0.26f * v.turboAmount(1f) * v.flyAmount(1f);
        // la vista se cierra mientras hace fuerza
        k *= 1f - 0.13f * v.effortAmount(1f) * v.effortProgress(1f);
        event.setNewFovModifier(event.getNewFovModifier() * k);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void realFov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) LevelFx.worldFov = event.getFOV();
    }

    // ------------------------------------------------------------------ dibujo

    @SubscribeEvent
    public static void level(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            // por si otro mod interrumpió un dibujo a la mitad en el cuadro anterior
            TILTED.clear();
            Victims.frame();
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            GoreRender.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            LevelFx.render(event);
        }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (!Config.FIRST_PERSON_ARMS.get()) return;
        LocalPlayer p = Minecraft.getInstance().player;
        PsiVisual v = Visuals.local();
        if (p == null || v == null || v.powerAmount(event.getPartialTick()) <= 0.02f || p.isInvisible()) return;
        // con algo en la mano se ve el objeto, salvo mientras usa el poder
        if (!p.getMainHandItem().isEmpty() && !v.busy()) return;
        boolean freeLeft = p.getOffhandItem().isEmpty() || v.effortAmount(1f) > 0.02f;
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            FirstPersonArms.render(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), p, v, event.getPartialTick(), freeLeft);
            event.setCanceled(true);
        } else if (freeLeft) {
            event.setCanceled(true);
        }
    }

    private static final Deque<Integer> TILTED = new ArrayDeque<>();
    private static final Quaternionf UNDO = new Quaternionf();

    /** Inclina el cuerpo completo (vuelo, aterrizajes) antes de que el juego dibuje al jugador. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer p)) return;
        PsiVisual v = Visuals.get(p);
        if (v == null || v.finished()) return;
        float pt = event.getPartialTick();
        v.pose(p, pt);
        float w = v.poseWeight();
        if (w <= 0.001f) return;
        Rig rig = v.rig;
        float[] q = M3.blend(new M3(), rig.root, w).toQuat();
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        TILTED.push(p.getId());
        float yaw = 180f - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        float h = (1.501f - Rig.PIVOT_Y / 16f) * Rig.SCALE;
        // se gira en los ejes del modelo, alrededor de la cadera
        ps.translate(0f, h, 0f);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        float s = w * Rig.SCALE / 16f;
        ps.translate(rig.off[0] * s, rig.off[1] * s, rig.off[2] * s);
        ps.mulPose(new Quaternionf(q[0], q[1], q[2], q[3]));
        ps.mulPose(Axis.ZP.rotationDegrees(-180f));
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.translate(0f, -h, 0f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(RenderPlayerEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer p)) return;
        PsiVisual v = Visuals.get(p);
        if (v != null) v.endPose();
        if (!TILTED.isEmpty() && TILTED.peek() == p.getId()) {
            TILTED.pop();
            event.getPoseStack().popPose();
        }
    }

    /** El nombre no debe voltearse junto con el cuerpo. */
    @SubscribeEvent
    public static void name(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer p) || TILTED.isEmpty() || TILTED.peek() != p.getId()) return;
        PsiVisual v = Visuals.get(p);
        if (v == null) return;
        float yaw = 180f - Mth.rotLerp(event.getPartialTick(), p.yBodyRotO, p.yBodyRot);
        float[] q = M3.blend(new M3(), v.rig.root, v.poseWeight()).toQuat();
        float h = (1.501f - Rig.PIVOT_Y / 16f) * Rig.SCALE;
        PoseStack ps = event.getPoseStack();
        ps.translate(0f, h, 0f);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        ps.mulPose(UNDO.set(q[0], q[1], q[2], q[3]).conjugate());
        ps.mulPose(Axis.ZP.rotationDegrees(-180f));
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.translate(0f, -h, 0f);
    }

    /** Lo que se le ve a quien está agarrado, abierto, azotado... */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void victimBefore(RenderLivingEvent.Pre<?, ?> event) {
        Victims.before(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void victimAfter(RenderLivingEvent.Post<?, ?> event) {
        Victims.after(event);
    }

    // ------------------------------------------------------------------ pestaña en el inventario

    @SubscribeEvent
    public static void screen(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CreativeModeInventoryScreen) {
            event.addListener(new PowerTab((AbstractContainerScreen<?>) event.getScreen(), false));
            event.addListener(new PowerTab((AbstractContainerScreen<?>) event.getScreen(), true));
        }
    }
}
