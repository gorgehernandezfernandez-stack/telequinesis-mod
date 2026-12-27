package com.telequinesis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.Telequinesis;
import com.telequinesis.anim.M3;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.gui.PowerTab;
import com.telequinesis.client.gui.WheelScreen;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** Controles, cámara y ganchos de dibujo. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static ClientLevel lastLevel;
    private static boolean grabbing, crushing, spent;
    private static int punchWait;
    private static final Map<Integer, LoopSound[]> LOOPS = new HashMap<>();

    private ClientEvents() {}

    // ------------------------------------------------------------------ ticks y controles

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        checkLevel();
        if (mc.level == null || mc.player == null) return;
        keys(mc, mc.player);
        if (mc.isPaused()) return;
        if (punchWait > 0) punchWait--;
        Visuals.tick(mc.level);
        LevelFx.tick(mc.level);
        ClientFx.INSTANCE.tick();
        CameraFx.tick();
        Hud.tick();
        FlightController.tick(mc.player, Visuals.local());
        loops(mc);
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
        ClientFx.INSTANCE.clear();
        FlightController.reset();
        LOOPS.clear();
        grabbing = crushing = spent = false;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
    }

    private static void keys(Minecraft mc, LocalPlayer p) {
        PsiVisual v = Visuals.local();
        boolean on = v != null && v.active();
        while (Keys.POWER.consumeClick()) Net.send(Action.TOGGLE_POWER);
        while (Keys.MENU.consumeClick()) Net.send(Action.OPEN_MENU);
        while (Keys.FLIGHT.consumeClick()) if (on) Net.send(Action.TOGGLE_FLIGHT, v.flying() ? 0 : 1);
        while (Keys.USE.consumeClick()) if (on) Net.send(Action.USE);
        while (Keys.WHEEL.consumeClick()) if (on && mc.screen == null) mc.setScreen(new WheelScreen());

        boolean holding = on && v.held() >= 0;
        if (!mc.options.keyUse.isDown()) {
            spent = false;
            if (grabbing) {
                grabbing = false;
                Net.send(Action.RELEASE);
            }
        }
        boolean squeeze = holding && Keys.CRUSH.isDown();
        if (squeeze != crushing) {
            crushing = squeeze;
            Net.send(Action.CRUSH, squeeze ? 1 : 0);
        }
    }

    /** Clic derecho agarra, clic izquierdo lanza o golpea. Solo con el poder encendido y la mano vacía. */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        PsiVisual v = Visuals.local();
        if (p == null || v == null || !v.active() || !p.getMainHandItem().isEmpty()) return;
        boolean holding = v.held() >= 0;
        if (event.isAttack()) {
            if (holding) {
                // hay que soltar el clic derecho antes de volver a agarrar
                grabbing = false;
                spent = true;
                Net.send(Action.THROW);
            } else {
                boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
                if (block && !v.flying()) return;
                if (punchWait == 0) {
                    punchWait = 5;
                    Net.send(Action.PUNCH);
                }
            }
            event.setSwingHand(false);
            event.setCanceled(true);
        } else if (event.isUseItem()) {
            if (!grabbing && !holding && !spent && !p.isShiftKeyDown() && usable(mc)) return;
            if (event.getHand() == InteractionHand.MAIN_HAND && !grabbing && !holding && !spent) {
                grabbing = true;
                Net.send(Action.GRAB);
            }
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** Cofres, puertas y botones siguen funcionando normal; agachado se agarran como cualquier bloque. */
    private static boolean usable(Minecraft mc) {
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockState s = mc.level.getBlockState(hit.getBlockPos());
        return s.hasBlockEntity() || s.getMenuProvider(mc.level, hit.getBlockPos()) != null
                || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock
                || s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof BedBlock;
    }

    /** La rueda del ratón acerca o aleja lo que se sostiene. */
    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        PsiVisual v = Visuals.local();
        if (v == null || v.held() < 0 || event.getScrollDelta() == 0) return;
        Net.send(Action.SCROLL, event.getScrollDelta() > 0 ? 1 : 0);
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------ sonidos continuos

    private static void loops(Minecraft mc) {
        LOOPS.keySet().removeIf(id -> !Visuals.all().containsKey(id));
        for (Map.Entry<Integer, PsiVisual> e : Visuals.all().entrySet()) {
            if (!(mc.level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) continue;
            PsiVisual v = e.getValue();
            LoopSound[] s = LOOPS.computeIfAbsent(e.getKey(), k -> new LoopSound[2]);
            if (v.flyAmount(1f) > 0.05f && (s[0] == null || s[0].isStopped())) {
                s[0] = new LoopSound(ModRegistry.S_FLY.get(), p, v, x -> x.flyAmount(1f) * (0.16 + 0.34 * Math.abs(x.forwardAmount(1f)) + 0.5 * x.turboAmount(1f)), 0.75f, 0.65f);
                mc.getSoundManager().play(s[0]);
            }
            if (v.holdAmount(1f) > 0.05f && (s[1] == null || s[1].isStopped())) {
                s[1] = new LoopSound(ModRegistry.S_HOLD.get(), p, v, x -> x.holdAmount(1f) * (0.35 + 0.3 * x.strainAmount(1f) + 0.35 * x.crushAmount(1f)), 0.85f, 0.40f);
                mc.getSoundManager().play(s[1]);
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
        float k = 1f + 0.05f * v.flyAmount(1f) * Math.max(0f, v.forwardAmount(1f)) + 0.24f * v.turboAmount(1f) * v.flyAmount(1f);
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
            LIMP.clear();
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            LevelFx.render(event);
        }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (!Config.FIRST_PERSON_ARMS.get()) return;
        LocalPlayer p = Minecraft.getInstance().player;
        PsiVisual v = Visuals.local();
        if (p == null || v == null || v.powerAmount(event.getPartialTick()) <= 0.02f || p.isInvisible() || !p.getMainHandItem().isEmpty()) return;
        boolean freeLeft = p.getOffhandItem().isEmpty();
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            FirstPersonArms.render(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), p, v, event.getPartialTick(), freeLeft);
            event.setCanceled(true);
        } else if (freeLeft) {
            event.setCanceled(true);
        }
    }

    private static final Deque<Integer> TILTED = new ArrayDeque<>();
    private static final Quaternionf UNDO = new Quaternionf();

    /** Inclina el cuerpo completo (vuelo, caída sísmica, levitar) antes de que el juego dibuje al jugador. */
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

    private static final Deque<Integer> LIMP = new ArrayDeque<>();

    /** Lo que está agarrado cuelga: se ladea, gira despacio y tiembla si lo comprimen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void limpBefore(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        Visuals.Held h = Visuals.held(e);
        if (h == null) return;
        float pt = event.getPartialTick(), w = h.amount(pt), c = h.crush(pt);
        if (w <= 0.01f) return;
        float t = e.tickCount + pt, k = e.getId() * 1.37f;
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        LIMP.push(e.getId());
        float mid = e.getBbHeight() * 0.5f;
        // se inclina hacia donde lo jalan
        float dx = (float) (e.getX() - e.xo), dz = (float) (e.getZ() - e.zo);
        float lean = 55f;
        ps.translate(0f, mid + Mth.sin(t * 0.09f + k) * 0.05f * w, 0f);
        ps.mulPose(Axis.XP.rotationDegrees((Mth.sin(t * 0.083f + k) * 13f + Mth.clamp(dz * lean, -38f, 38f)) * w));
        ps.mulPose(Axis.ZP.rotationDegrees((Mth.cos(t * 0.067f + k * 2f) * 15f - Mth.clamp(dx * lean, -38f, 38f)) * w));
        ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.041f + k) * 26f * w));
        if (c > 0.01f) {
            float j = c * 0.035f;
            ps.translate(Mth.sin(t * 9.1f) * j, Mth.sin(t * 7.7f) * j, Mth.cos(t * 8.3f) * j);
            ps.scale(1f - 0.10f * c, 1f + 0.05f * c, 1f - 0.10f * c);
        }
        ps.translate(0f, -mid, 0f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void limpAfter(RenderLivingEvent.Post<?, ?> event) {
        if (!LIMP.isEmpty() && LIMP.peek() == event.getEntity().getId()) {
            LIMP.pop();
            event.getPoseStack().popPose();
        }
    }

    // ------------------------------------------------------------------ pestaña en el inventario

    @SubscribeEvent
    public static void screen(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CreativeModeInventoryScreen) {
            event.addListener(new PowerTab((AbstractContainerScreen<?>) event.getScreen()));
        }
    }
}
