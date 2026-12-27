package com.telequinesis.core;

import com.telequinesis.Telequinesis;
import com.telequinesis.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Conecta el poder con el resto del juego. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID)
public final class CommonEvents {
    private CommonEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            PsiData.Provider provider = new PsiData.Provider();
            event.addCapability(Telequinesis.id("poder"), provider);
            event.addListener(provider::invalidate);
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        PsiData old = PsiData.of(event.getOriginal());
        PsiData now = PsiData.of(event.getEntity());
        if (old != null && now != null) now.copyFrom(old);
        event.getOriginal().invalidateCaps();
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null) data.server(sp).tick();
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) Thrown.tickAll();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        Thrown.clear();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        resync(event.getEntity());
    }

    private static void resync(Player player) {
        if (!(player instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null) data.server(sp).resync();
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null) data.server(sp).shutdown();
    }

    /** Cuando alguien empieza a ver a otro jugador, se entera de su poder. */
    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer viewer) {
            PsiData data = PsiData.of(seen);
            if (data != null) Net.toPlayer(viewer, data.server(seen).snapshot());
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null && data.server(sp).softenFall(event.getDistance())) event.setCanceled(true);
    }

    /** El escudo detiene el golpe completo mientras haya energía. */
    @SubscribeEvent
    public static void attacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Vec3 from = event.getSource().getSourcePosition();
        if (from == null) return;
        PsiData data = PsiData.of(sp);
        if (data != null && data.server(sp).absorb(event.getAmount(), from)) event.setCanceled(true);
    }

    /** Lo que está agarrado no se puede escapar teletransportándose. */
    @SubscribeEvent
    public static void teleport(EntityTeleportEvent.EnderEntity event) {
        if (Grip.isHeld(event.getEntity())) event.setCanceled(true);
    }
}
