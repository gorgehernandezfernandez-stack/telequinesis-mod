package com.telequinesis.client;

import com.telequinesis.ModRegistry;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.gui.PowerScreen;
import com.telequinesis.client.model.ModelSwap;
import com.telequinesis.client.render.DebrisRenderer;
import com.telequinesis.client.render.EnergyLayer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Registro de lo que solo existe en el cliente. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModRegistry.POWER_MENU.get(), PowerScreen::new));
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        for (KeyMapping k : Keys.ALL) event.register(k);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("poder", new Hud());
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.DEBRIS.get(), DebrisRenderer::new);
        event.registerEntityRenderer(ModRegistry.SINGULARITY.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) ModelSwap.install(renderer, "slim".equals(skin), event.getEntityModels());
        }
        for (EntityType<?> type : ForgeRegistries.ENTITY_TYPES.getValues()) {
            if (type != EntityType.PLAYER && DefaultAttributes.hasSupplier(type)) addEnergy(event, type);
        }
    }

    /** Cualquier criatura, también las de otros mods, puede verse envuelta en energía. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addEnergy(EntityRenderersEvent.AddLayers event, EntityType type) {
        try {
            LivingEntityRenderer renderer = event.getRenderer(type);
            if (renderer != null) renderer.addLayer(new EnergyLayer(renderer));
        } catch (ClassCastException ignored) {
            // algunas criaturas (como el dragón) no usan el render normal
        }
    }
}
