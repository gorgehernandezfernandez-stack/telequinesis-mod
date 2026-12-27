package com.telequinesis.core;

import com.telequinesis.Telequinesis;
import com.telequinesis.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

/** Conecta el poder con el resto del juego. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID)
public final class CommonEvents {
    private CommonEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            // no se invalida al quitar a la entidad: al revivir hay que poder leer lo que traía la anterior
            event.addCapability(Telequinesis.id("poder"), new PsiData.Provider());
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        PsiData old = PsiData.of(event.getOriginal());
        PsiData now = PsiData.of(event.getEntity());
        if (old != null && now != null) {
            old.leave(event.getEntity());
            now.copyFrom(old);
            // al revivir se empieza con la vida llena
            if (event.isWasDeath()) now.life = 1f;
        }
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
        if (event.phase != TickEvent.Phase.END) return;
        Thrown.tickAll();
        MetalShot.tickAll();
    }

    /** Antes de guardar: lo que venga de un objeto y siga en el aire cae ya, para que no se pierda. */
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        MetalShot.flush();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        Thrown.clear();
        MetalShot.clear();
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
            if (data != null) {
                Net.toPlayer(viewer, data.server(seen).snapshot());
                data.server(seen).tell(viewer);
            }
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null && data.server(sp).softenFall()) event.setCanceled(true);
    }

    /** Detrás del escudo o de las láminas los golpes ni llegan. */
    @SubscribeEvent
    public static void attack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null && data.server(sp).blocks(event.getSource(), event.getAmount())) event.setCanceled(true);
    }

    /** Las explosiones tampoco: se le saca de la lista antes de que lo empujen. */
    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        event.getAffectedEntities().removeIf(e -> {
            if (!(e instanceof ServerPlayer sp)) return false;
            PsiData data = PsiData.of(sp);
            return data != null && data.server(sp).stops(event.getExplosion().getPosition());
        });
    }

    /** Con el poder encendido el cuerpo aguanta mucho más. */
    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        PsiData data = PsiData.of(sp);
        if (data != null) event.setAmount(data.server(sp).soften(event.getAmount()));
    }

    /** Las flechas rebotan en el aire antes de tocarlo. (Se cancela así para que sirva en cualquier Forge 47.) */
    @SuppressWarnings("removal")
    @SubscribeEvent
    public static void projectile(ProjectileImpactEvent event) {
        if (!event.isCancelable() || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer sp)) return;
        PsiData data = PsiData.of(sp);
        if (data != null && data.server(sp).deflect(event.getProjectile())) event.setCanceled(true);
    }

    /** Cosas de la primera versión que ya no existen: al abrir un mundo viejo no hay que avisar de nada. */
    @SubscribeEvent
    public static void missing(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<EntityType<?>> m : event.getMappings(ForgeRegistries.Keys.ENTITY_TYPES, Telequinesis.ID)) m.ignore();
        for (MissingMappingsEvent.Mapping<SoundEvent> m : event.getMappings(ForgeRegistries.Keys.SOUND_EVENTS, Telequinesis.ID)) m.ignore();
    }

    /** Lo que está agarrado no se puede escapar teletransportándose. */
    @SubscribeEvent
    public static void teleport(EntityTeleportEvent.EnderEntity event) {
        if (Grip.isHeld(event.getEntity()) || MagPsi.isCaged(event.getEntity())) event.setCanceled(true);
    }
}
