package com.telequinesis.client.gore;

import com.telequinesis.Config;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.gui.Draw2D;
import com.telequinesis.core.Blood;
import com.telequinesis.fx.Palette;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Gotas que quedan en la cara (la pantalla): caen de golpe, escurren y se van borrando. */
public final class ScreenBlood {
    private static final ResourceLocation TEXTURE = Telequinesis.id("textures/gui/salpicadura.png");
    private static final List<Blot> BLOTS = new ArrayList<>();
    private static final Random RND = new Random();

    private static final class Blot {
        float x, y, size, slide, age, life, turn;
        int cell, rgb;
    }

    private ScreenBlood() {}

    static void clear() {
        BLOTS.clear();
    }

    static void hit(float force, Blood kind) {
        if (!Config.SCREEN_BLOOD.get() || !kind.liquid || force <= 0.03f) return;
        int n = Math.min(15, 1 + (int) (force * 14));
        for (int i = 0; i < n && BLOTS.size() < 26; i++) {
            Blot b = new Blot();
            // casi todas en las orillas: el centro queda libre para seguir viendo
            double a = RND.nextDouble() * Math.PI * 2, r = 0.62 + RND.nextDouble() * 0.45;
            b.x = 0.5f + (float) (Math.cos(a) * r * 0.55);
            b.y = 0.5f + (float) (Math.sin(a) * r * 0.55);
            // muchas chicas y alguna grande
            b.size = (0.05f + 0.27f * (float) Math.pow(RND.nextFloat(), 1.8)) * (0.65f + 0.55f * force);
            b.slide = 0.0005f + RND.nextFloat() * 0.0024f;
            // igual que lo del piso: a los dos segundos ya no queda nada
            b.life = 26 + RND.nextInt(14);
            b.cell = RND.nextInt(8);
            b.turn = (RND.nextFloat() - 0.5f) * 0.7f;
            b.rgb = kind.fresh;
            BLOTS.add(b);
        }
    }

    static void tick() {
        BLOTS.removeIf(b -> ++b.age >= b.life);
        for (Blot b : BLOTS) b.y += b.slide * Math.min(1f, b.age / 20f);
    }

    public static void render(GuiGraphics g, float pt, int width, int height) {
        for (Blot b : BLOTS) {
            float t = b.age + pt, in = Mth.clamp(t / 1.5f, 0f, 1f), out = Mth.clamp((b.life - t) / 14f, 0f, 1f);
            int s = Math.round(b.size * height * 2f * (0.7f + 0.3f * in));
            g.pose().pushPose();
            g.pose().translate(b.x * width, (b.y + b.slide * pt) * height, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotation(b.turn));
            Draw2D.texture(g, TEXTURE, -s / 2, -s / 2, s, s, (b.cell & 3) * 128, (b.cell >> 2) * 128, 128, 128, 512, 256, Palette.mix(b.rgb, 0, 0.32f), 0.90f * in * out);
            g.pose().popPose();
        }
    }
}
