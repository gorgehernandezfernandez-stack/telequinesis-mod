package com.telequinesis;

import net.minecraftforge.fml.common.Mod;

@Mod(Telequinesis.ID)
public class Telequinesis {
    public static final String ID = "telequinesis";

    public Telequinesis() {
        Net.register();
    }
}
