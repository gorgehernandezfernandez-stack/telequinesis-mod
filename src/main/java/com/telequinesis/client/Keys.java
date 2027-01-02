package com.telequinesis.client;

import com.telequinesis.Telequinesis;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Telequinesis.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Keys {
    public static final KeyMapping GRAB = new KeyMapping("key.telequinesis.grab", GLFW.GLFW_KEY_R, "key.categories.telequinesis");
    public static final KeyMapping WAVE = new KeyMapping("key.telequinesis.wave", GLFW.GLFW_KEY_B, "key.categories.telequinesis");

    private Keys() {}

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent ev) {
        ev.register(GRAB);
        ev.register(WAVE);
    }
}
