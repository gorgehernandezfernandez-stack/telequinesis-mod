package com.telequinesis.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.telequinesis.core.Ability;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Una tecla por poder. Se cambian en Opciones > Controles > Telequinesis, y el cuadro se actualiza solo. */
public final class Keys {
    private static final String CATEGORY = "key.categories.telequinesis";

    public static final KeyMapping POWER = key("power", GLFW.GLFW_KEY_V);
    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_K);
    private static final Map<Ability, KeyMapping> CAST = new EnumMap<>(Ability.class);

    static {
        CAST.put(Ability.GRAB, key("agarrar", GLFW.GLFW_KEY_R));
        CAST.put(Ability.HEAD, key("cabeza", GLFW.GLFW_KEY_Z));
        CAST.put(Ability.CRUSH, key("triturar", GLFW.GLFW_KEY_X));
        CAST.put(Ability.SLAM, key("azotar", GLFW.GLFW_KEY_C));
        CAST.put(Ability.HEART, key("corazon", GLFW.GLFW_KEY_G));
        CAST.put(Ability.WAVE, key("onda", GLFW.GLFW_KEY_B));
        CAST.put(Ability.SPIKES, key("empalar", GLFW.GLFW_KEY_H));
        CAST.put(Ability.SLICE, key("rebanar", GLFW.GLFW_KEY_N));
        CAST.put(Ability.BLENDER, key("licuadora", GLFW.GLFW_KEY_J));
    }

    private Keys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.telequinesis." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static Map<Ability, KeyMapping> cast() {
        return CAST;
    }

    @Nullable
    public static KeyMapping of(Ability a) {
        return CAST.get(a);
    }

    /** Lo que va escrito en el cuadrito de la tecla. */
    public static String label(Ability a) {
        if (a == Ability.FLIGHT) return jump() + " x2";
        KeyMapping k = CAST.get(a);
        return k == null ? "" : text(k);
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
