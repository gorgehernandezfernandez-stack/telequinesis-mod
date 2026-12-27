package com.telequinesis;

import com.mojang.logging.LogUtils;
import com.telequinesis.core.PsiData;
import com.telequinesis.net.Net;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(Telequinesis.ID)
public class Telequinesis {
    public static final String ID = "telequinesis";
    public static final Logger LOG = LogUtils.getLogger();

    public Telequinesis() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        bus.addListener(this::commonSetup);
        bus.addListener(this::registerCaps);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
    }

    private void registerCaps(RegisterCapabilitiesEvent event) {
        event.register(PsiData.class);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
