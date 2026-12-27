package com.telequinesis.core;

import com.telequinesis.Config;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Con el núcleo equipado se tiene la vida de un guardián de las profundidades (500).
 * El aumento no se guarda en el jugador, solo qué tan lleno estaba: si algún día se quita el mod, vuelve a tener sus 20 de siempre.
 */
final class Vitality {
    private static final UUID ID = UUID.fromString("5f0a1c52-7d0e-4a6b-9c1f-2b7e6a4d9e31");

    private final ServerPlayer player;
    private final PsiData data;
    private boolean fresh = true;
    private float last;
    /** Ticks sin recibir daño. */
    private int calm;
    /** Ticks para volver a mandarle su vida: si llega antes que el nuevo máximo, su juego la recorta a 20. */
    private int resend;

    Vitality(ServerPlayer player, PsiData data) {
        this.player = player;
        this.data = data;
    }

    void tick() {
        AttributeInstance a = player.getAttribute(Attributes.MAX_HEALTH);
        if (a == null || !player.isAlive()) return;
        double extra = data.hasPower() ? Math.max(0, Config.HEALTH.get() - a.getBaseValue()) : 0;
        AttributeModifier now = a.getModifier(ID);
        double has = now == null ? 0 : now.getAmount();
        if (Math.abs(has - extra) > 0.01) {
            float full = fresh && data.life >= 0 ? data.life : player.getHealth() / player.getMaxHealth();
            a.removeModifier(ID);
            if (extra > 0) a.addTransientModifier(new AttributeModifier(ID, "Vida del nucleo", extra, AttributeModifier.Operation.ADDITION));
            player.setHealth(Math.max(1f, Math.min(1f, full) * player.getMaxHealth()));
            last = player.getHealth();
            resend = 3;
        }
        if (resend > 0 && --resend == 0) player.resetSentInfo();
        fresh = false;
        float h = player.getHealth(), max = player.getMaxHealth();
        calm = h < last - 0.01f ? 0 : calm + 1;
        // con tanta vida, la regeneración normal tardaría horas
        if (extra > 0 && calm > 100 && calm % 10 == 0 && h < max && player.getFoodData().getFoodLevel() > 6) player.heal(max * 0.012f);
        last = player.getHealth();
        data.life = last / max;
    }
}
