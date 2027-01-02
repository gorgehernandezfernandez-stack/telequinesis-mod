package com.telequinesis.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Sect;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Nueve letras que se repiten en cada apartado. Se cambian en Opciones > Controles > Telequinesis, y el cuadro se actualiza solo. */
public final class Keys {
    private static final String CATEGORY = "key.categories.telequinesis";

    public static final KeyMapping POWER = key("power", GLFW.GLFW_KEY_V);
    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_K);
    /** Enciende el magnetismo; ya encendido, pasa a su otro apartado. */
    public static final KeyMapping NEXT = key("apartado", GLFW.GLFW_KEY_M);
    /** Las letras del cuadro, en orden. Qué hace cada una depende del apartado. */
    private static final KeyMapping[] SLOT = {
            key("agarrar", GLFW.GLFW_KEY_R), key("cabeza", GLFW.GLFW_KEY_Z), key("triturar", GLFW.GLFW_KEY_X),
            key("azotar", GLFW.GLFW_KEY_C), key("corazon", GLFW.GLFW_KEY_G), key("onda", GLFW.GLFW_KEY_B),
            key("empalar", GLFW.GLFW_KEY_H), key("rebanar", GLFW.GLFW_KEY_N), key("licuadora", GLFW.GLFW_KEY_J)};

    private Keys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.telequinesis." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static KeyMapping[] slots() {
        return SLOT;
    }

    /** Lo que va escrito en el cuadrito de la tecla. */
    public static String label(Sect s, Ability a) {
        if (a == Ability.FLIGHT) return jump() + " x2";
        int i = s.slotOf(a);
        return i < 0 ? "" : text(SLOT[i]);
    }

    public static String text(KeyMapping k) {
        String s = k.getTranslatedKeyMessage().getString();
        return s.length() == 1 ? s.toUpperCase(java.util.Locale.ROOT) : s;
    }

    private static String jump() {
        KeyMapping j = Minecraft.getInstance().options.keyJump;
        // la barra espaciadora tiene un nombre muy largo para el cuadro
        if (j.getKey().getValue() == GLFW.GLFW_KEY_SPACE) return Component.translatable("key.telequinesis.space").getString();
        return text(j);
    }
}
