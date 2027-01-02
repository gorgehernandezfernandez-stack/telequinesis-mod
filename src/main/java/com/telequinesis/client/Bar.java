package com.telequinesis.client;

import com.telequinesis.Telequinesis;
import com.telequinesis.anim.Act;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Barra de habilidades, a la derecha de la pantalla. */
@Mod.EventBusSubscriber(modid = Telequinesis.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Bar {
    private static final ResourceLocation ICONS = new ResourceLocation(Telequinesis.ID, "textures/gui/iconos.png");
    private static final int ROW = 22, WAVE_TICKS = 160;
    private static float slide;

    private Bar() {}

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent ev) {
        ev.registerAboveAll("habilidades", Bar::draw);
    }

    private static void draw(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        slide += ((ClientState.power ? 1 : 0) - slide) * .15f;
        if (slide < .02f) return;
        ClientState.Playing p = ClientState.PLAYING.get(mc.player.getId());
        boolean busy = p != null && p.act != Act.RELEASE;
        boolean held = p != null && p.act == Act.GRAB && p.secs(0) >= p.act.hitTime();
        double left = Math.max(0, WAVE_TICKS - (ClientState.ticks + pt - ClientState.waveAt)) / WAVE_TICKS;

        String[] keys = {Keys.GRAB.getTranslatedKeyMessage().getString(), t("izq"), t("der"), t("rueda"), Keys.WAVE.getTranslatedKeyMessage().getString()};
        String[] names = {t(held ? "soltar" : "agarrar"), t("arrancar"), t("aventar"), t("distancia"), t("onda")};
        boolean[] can = {held || !busy, held, held, held, !busy && left <= 0};
        boolean[] on = {p != null && p.act == Act.GRAB, p != null && p.act == Act.RIP, p != null && p.act == Act.THROW,
                ClientState.ticks - ClientState.scrollAt < 6, p != null && p.act == Act.WAVE};

        Font f = mc.font;
        int text = 0;
        for (int i = 0; i < 5; i++) text = Math.max(text, Math.max(f.width(names[i]), f.width(keys[i])));
        int width = text + 31, x = w - Math.round((width + 4) * slide), y = (h - ROW * 5) / 2;
        for (int i = 0; i < 5; i++) {
            int top = y + i * ROW;
            g.fill(x, top, x + width, top + ROW - 2, on[i] ? 0xD0103A1E : 0xA0060A07);
            g.fill(x, top, x + 2, top + ROW - 2, on[i] ? 0xFF7CFFA4 : can[i] ? 0xFF22B14C : 0xFF2C3A30);
            if (i == 4 && left > 0 && !on[4]) {
                int full = width - 2;
                g.fill(x + 2, top, x + 2 + (int) (full * (1 - left)), top + ROW - 2, 0x6022B14C);
            }
            g.blit(ICONS, x + 5, top + 2, i * 16, can[i] || on[i] ? 0 : 16, 16, 16, 80, 32);
            int tone = can[i] || on[i] ? 0xFFFFFF : 0x9AA59D;
            g.drawString(f, names[i], x + 25, top + 2, tone, true);
            String k = i == 4 && left > 0 && !on[4] ? (int) Math.ceil(left * WAVE_TICKS / 20) + " s" : keys[i];
            g.drawString(f, k, x + 25, top + 11, can[i] || on[i] ? 0x6BE58F : 0x7D8A81, true);
        }
    }
    private static String t(String k) { return Component.translatable("bar.telequinesis." + k).getString(); }
}
