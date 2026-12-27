package com.telequinesis.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Teclas del mod. Se cambian en Opciones > Controles > Telequinesis. */
public final class Keys {
    private static final String CATEGORY = "key.categories.telequinesis";

    public static final KeyMapping POWER = key("power", GLFW.GLFW_KEY_V);
    public static final KeyMapping FLIGHT = key("flight", GLFW.GLFW_KEY_G);
    public static final KeyMapping USE = key("use", GLFW.GLFW_KEY_Z);
    public static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_R);
    public static final KeyMapping CRUSH = key("crush", GLFW.GLFW_KEY_C);
    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_K);

    static final KeyMapping[] ALL = {POWER, FLIGHT, USE, WHEEL, CRUSH, MENU};

    private Keys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.telequinesis." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }
}
