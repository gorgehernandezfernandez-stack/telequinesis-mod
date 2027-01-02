package com.telequinesis;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Telequinesis.ID)
public class Telequinesis {
    public static final String ID = "telequinesis";

    public Telequinesis() {
        ModStuff.register(FMLJavaModLoadingContext.get().getModEventBus());
        Net.register();
    }
}
