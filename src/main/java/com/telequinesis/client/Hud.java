package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.gore.ScreenBlood;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.client.gui.Draw2D;
import com.telequinesis.core.Ability;
import com.telequinesis.core.PsiData;
import com.telequinesis.entity.DebrisEntity;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** El cuadro transparente con los poderes y sus letras, y lo que se puede hacer con quien está agarrado. */
public class Hud implements IGuiOverlay {
    private static final ResourceLocation VIGNETTE = Telequinesis.id("textures/gui/vineta.png");
    private static final int ROW = 13, WIDTH = 118, HEAD = 17;
    /** Ticks desde que terminó lo último que hizo a la fuerza. */
    private static int sinceAct = 100;
    private static final Smooth ENERGY = new Smooth(), SHOW = new Smooth(), HOLD = new Smooth(), OFF = new Smooth();
    /** Destello de cada renglón al usarlo. */
    private static final Map<Ability, Integer> FLASH = new EnumMap<>(Ability.class);

    static void pressed(Ability a) {
        FLASH.put(a, 8);
    }

    static void tick() {
        PsiVisual v = Visuals.local();
        boolean on = v != null && v.active();
        SHOW.to(on ? 1f : 0f, 0.25f);
        OFF.to(v != null && v.hasPower() && !on ? 1f : 0f, 0.25f);
        ENERGY.to(v == null || v.state() == null ? 1f : v.state().energy() / PsiData.MAX_ENERGY, 0.35f);
        HOLD.to(on && v.held() >= 0 ? 1f : 0f, 0.35f);
        FLASH.replaceAll((k, t) -> Math.max(0, t - 1));
        sinceAct = Minecraft.getInstance().player != null && Victims.of(Minecraft.getInstance().player.getId()) != null ? 0 : sinceAct + 1;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ScreenBlood.render(g, pt, width, height);
        PsiVisual v = Visuals.local();
        if (mc.options.hideGui || v == null || v.state() == null) return;
        float show = SHOW.get(pt), off = OFF.get(pt);

        // mientras hace fuerza la vista se cierra y late en rojo
        float force = v.effortAmount(pt) * v.effortProgress(pt);
        if (force > 0.02f) {
            float beat = (float) Math.pow(Math.max(0, Math.sin(v.time(pt) * 0.55)), 4);
            Draw2D.texture(g, VIGNETTE, 0, 0, width, height, 0, 0, 256, 256, 256, 256, Config.BLOOD.get() ? 0x5A0A0A : 0x101418, force * (0.55f + 0.35f * beat));
        }
        if (show > 0.02f && Config.LIST.get()) list(g, mc.font, v, pt, show, width, height);
        if (off > 0.02f && show < 0.3f && Config.LIST.get()) hint(g, mc.font, off, width, height);
        if (show <= 0.02f) return;
        if (HOLD.get(pt) > 0.02f) target(g, mc, v, pt, HOLD.get(pt), width, height);
    }

    // ------------------------------------------------------------------ la lista

    private static void list(GuiGraphics g, Font font, PsiVisual v, float pt, float show, int width, int height) {
        int h = HEAD + ROW * Ability.LISTED + 4;
        // si la ventana es chica, el cuadro se encoge para no tapar la barra de abajo
        float k = (float) Math.min(Config.LIST_SIZE.get(), (height - 46.0) / h);
        boolean left = Config.LIST_LEFT.get();
        float slide = (1f - show) * (WIDTH + 10) * k;
        g.pose().pushPose();
        g.pose().translate(left ? 5 - slide : width - 5 - WIDTH * k + slide, Math.max(4, (height - h * k) * 0.42f), 0);
        g.pose().scale(k, k, 1f);
        Draw2D.glass(g, 0, 0, WIDTH, h, show);

        g.pose().pushPose();
        g.pose().translate(6, 4, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(font, Component.translatable("hud.telequinesis.title"), 0, 0, Draw2D.argb(0.92f * show, 0xFFFFFF), false);
        g.pose().popPose();
        // energía: una línea que se vacía
        float e = Mth.clamp(ENERGY.get(pt), 0f, 1f);
        boolean tired = v.exhausted();
        g.fill(6, 12, WIDTH - 6, 14, Draw2D.argb(0.16f * show, 0xFFFFFF));
        g.fill(6, 12, 6 + Math.round((WIDTH - 12) * e), 14, Draw2D.argb((tired ? 0.9f : 0.85f) * show, tired || e < 0.2f ? 0xE24A4A : 0xFFFFFF));

        for (int i = 0; i < Ability.LISTED; i++) {
            Ability a = Ability.ALL[i];
            int y = HEAD + i * ROW;
            int wait = v.cooldown(i);
            boolean using = a == Ability.GRAB && v.held() >= 0 || a == Ability.FLIGHT && v.flying();
            float flash = Math.max(0f, (FLASH.getOrDefault(a, 0) - pt) / 8f);
            boolean ready = wait <= 0 && !tired;
            float bright = using ? 1f : flash;
            if (using) g.fill(3, y, WIDTH - 3, y + ROW - 1, Draw2D.argb(0.16f * show, 0xFFFFFF));
            if (flash > 0f) g.fill(3, y, WIDTH - 3, y + ROW - 1, Draw2D.argb(0.34f * flash * show, 0xFFFFFF));
            if (wait > 0) {
                float t = 1f - Mth.clamp((wait - pt) / a.cooldown, 0f, 1f);
                g.fill(3, y, 3 + Math.round((WIDTH - 6) * t), y + ROW - 1, Draw2D.argb(0.12f * show, 0xFFFFFF));
            }
            float dim = ready || using ? 1f : 0.45f;
            int kw = Draw2D.keycap(g, font, Keys.label(a), 5, y + 1, bright, show * dim);
            String key = a == Ability.GRAB && using ? "ability.telequinesis.soltar" : a.nameKey();
            boolean speed = a == Ability.FLIGHT && using;
            if (!speed) text(g, font, Component.translatable(key).getString(), 5 + Math.max(kw, 14) + 4, y + 3, WIDTH - 14 - Math.max(kw, 14) - (wait > 8 ? 18 : 0), Draw2D.argb((0.62f + 0.38f * Math.max(bright, 0.75f)) * dim * show, 0xFFFFFF));
            if (wait > 8 || speed) {
                String s = speed ? Math.round(FlightController.speed() * 72) + " km/h" : String.format(java.util.Locale.ROOT, "%.1f", wait / 20f);
                g.drawString(font, s, WIDTH - 6 - font.width(s), y + 3, Draw2D.argb(0.75f * show, 0xFFFFFF), false);
            }
        }
        g.pose().popPose();
    }

    /** Escribe y, si no cabe, encoge la letra. */
    private static void text(GuiGraphics g, Font font, String s, int x, int y, int max, int color) {
        float k = Math.min(1f, max / (float) Math.max(1, font.width(s)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - k) * 4f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Con el poder apagado: recordatorio de cómo encenderlo. */
    private static void hint(GuiGraphics g, Font font, float show, int width, int height) {
        String key = Keys.text(Keys.POWER), s = Component.translatable("hud.telequinesis.wake").getString();
        int w = Math.max(11, font.width(key) + 5) + font.width(s) + 14, x = Config.LIST_LEFT.get() ? 5 : width - 5 - w, y = (int) ((height - 17) * 0.42f);
        Draw2D.glass(g, x, y, w, 17, show * 0.8f);
        int kw = Draw2D.keycap(g, font, key, x + 4, y + 3, 0.4f, show);
        g.drawString(font, s, x + kw + 9, y + 5, Draw2D.argb(0.85f * show, 0xFFFFFF), false);
    }

    // ------------------------------------------------------------------ con alguien agarrado

    private static void target(GuiGraphics g, Minecraft mc, PsiVisual v, float pt, float show, int width, int height) {
        Font font = mc.font;
        int cx = width / 2, cy = height / 2;
        Victims.Act act = Victims.of(mc.player.getId());
        float force = act != null ? 1f : v.effortAmount(pt), p = act != null ? act.progress(pt) : v.effortProgress(pt);
        if (force > 0.03f) {
            // anillo de esfuerzo alrededor de la mira
            double a = -Math.PI / 2;
            Draw2D.arc(g, cx, cy, 11.5f, 14f, 0, Math.PI * 2, Draw2D.argb(0.30f * force, 0), Draw2D.argb(0.30f * force, 0));
            int c = com.telequinesis.fx.Palette.mix(0xFFFFFF, 0xE03030, p);
            Draw2D.arc(g, cx, cy, 11.5f, 14f, a, a + Math.PI * 2 * p, Draw2D.argb(0.95f * force, c), Draw2D.argb(0.95f * force, c));
            return;
        }
        if (sinceAct < 12) return;
        Entity e = mc.level == null ? null : mc.level.getEntity(v.held());
        boolean block = e instanceof DebrisEntity;
        String l = Component.translatable(block ? "ability.telequinesis.pulverizar" : Ability.TEAR.nameKey()).getString();
        String r = Component.translatable(block ? "ability.telequinesis.aventar" : Ability.HURL.nameKey()).getString();
        int wl = font.width(l) + 20, wr = font.width(r) + 20, y = cy + 20;
        Draw2D.glass(g, cx - 5 - wl, y, wl, 15, show);
        Draw2D.mouse(g, cx - 5 - wl + 4, y + 2, false, 0.6f, show);
        g.drawString(font, l, cx - 5 - wl + 16, y + 4, Draw2D.argb(0.95f * show, 0xFFFFFF), false);
        Draw2D.glass(g, cx + 5, y, wr, 15, show);
        Draw2D.mouse(g, cx + 9, y + 2, true, 0.6f, show);
        g.drawString(font, r, cx + 21, y + 4, Draw2D.argb(0.95f * show, 0xFFFFFF), false);
    }
}
