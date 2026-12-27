package com.telequinesis.client.gui;

import com.telequinesis.ModRegistry;
import com.telequinesis.client.Keys;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.Ability;
import com.telequinesis.fx.Palette;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Rueda para elegir habilidad: mantén la tecla, apunta con el ratón y suelta. */
public class WheelScreen extends Screen {
    private static final float INNER = 46f, OUTER = 104f;

    private final long opened = Util.getMillis();
    private final float[] lift = new float[Ability.WHEEL];
    private int hover = -1;
    private long last = opened;

    public WheelScreen() {
        super(Component.translatable("screen.telequinesis.wheel"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        PsiVisual v = Visuals.local();
        if (v == null || !v.active()) {
            onClose();
            return;
        }
        Palette pal = v.palette();
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float in = Mth.clamp((now - opened) / 170f, 0f, 1f);
        float grow = 1f - (1f - in) * (1f - in) * (1f - in);
        float cx = width / 2f, cy = height / 2f;

        double dx = mx - cx, dy = my - cy;
        int n = Ability.WHEEL;
        double step = Math.PI * 2 / n;
        int old = hover;
        hover = dx * dx + dy * dy < 20 * 20 ? -1 : Math.floorMod((int) Math.floor((Math.atan2(dy, dx) + Math.PI / 2 + step / 2) / step), n);
        if (hover != old && hover >= 0 && minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistry.S_TICK.get(), 1f + hover * 0.03f, 0.35f));
        }

        g.fill(0, 0, width, height, Draw2D.argb(0.34f * grow, 0x06030F));
        Draw2D.glow(g, (int) cx, (int) cy, (int) (175 * grow), pal.main, 0.30f * grow);
        int selected = v.state().selected();
        for (int i = 0; i < n; i++) {
            lift[i] += ((i == hover ? 1f : 0f) - lift[i]) * Math.min(1f, dt * 16f);
            float l = lift[i];
            double mid = -Math.PI / 2 + i * step, a0 = mid - step / 2 + 0.030, a1 = mid + step / 2 - 0.030;
            float r0 = (INNER + l * 2f) * grow, r1 = (OUTER + l * 9f) * grow;
            boolean chosen = i == selected;
            int base = Palette.mix(0x120A26, pal.main, 0.10f + 0.48f * l + (chosen ? 0.16f : 0f));
            Draw2D.arc(g, cx, cy, r0, r1, a0, a1, Draw2D.argb(0.62f * grow, Palette.mix(base, 0x05020C, 0.45f)), Draw2D.argb((0.70f + 0.18f * l) * grow, base));
            Draw2D.arc(g, cx, cy, r1, r1 + 1.6f + l, a0, a1, Draw2D.argb((0.45f + 0.55f * l) * grow, Palette.mix(pal.main, pal.core, l)), Draw2D.argb(0.10f * grow, pal.main));
            if (chosen) Draw2D.arc(g, cx, cy, r0 - 3.5f, r0 - 1f, a0, a1, Draw2D.argb(0.95f * grow, pal.alt), Draw2D.argb(0.95f * grow, pal.alt));

            Ability a = Ability.ALL[i];
            float rm = (r0 + r1) / 2f;
            int size = (int) (28 + l * 6);
            int x = Math.round(cx + (float) Math.cos(mid) * rm), y = Math.round(cy + (float) Math.sin(mid) * rm);
            int cd = v.cooldown(i);
            boolean ready = cd <= 0 && !v.exhausted() && v.state().energy() >= a.cost;
            if (l > 0.05f) Draw2D.glow(g, x, y, 26, pal.main, 0.55f * l);
            Draw2D.icon(g, a, x - size / 2, y - size / 2, size, ready ? Palette.mix(pal.core, 0xFFFFFF, l) : 0x7A7390, (ready ? 1f : 0.65f) * grow);
            if (cd > 0) {
                String s = String.format(java.util.Locale.ROOT, "%.1f", cd / 20f);
                g.drawCenteredString(font, s, x, y + size / 2 - 3, 0xFFFFFFFF);
            }
        }

        Draw2D.circle(g, cx, cy, (INNER - 7f) * grow, Draw2D.argb(0.80f * grow, 0x0B0618), Draw2D.argb(0.62f * grow, 0x140B2B));
        Draw2D.arc(g, cx, cy, (INNER - 7f) * grow, (INNER - 6f) * grow, 0, Math.PI * 2, Draw2D.argb(0.8f * grow, pal.main), Draw2D.argb(0.2f * grow, pal.main));
        if (grow > 0.8f) {
            Ability a = Ability.ALL[hover >= 0 ? hover : selected];
            List<FormattedCharSequence> name = font.split(Component.translatable(a.nameKey()), 72);
            int y = (int) cy - name.size() * 5 - 5;
            for (FormattedCharSequence line : name) {
                g.drawString(font, line, (int) cx - font.width(line) / 2, y, 0xFF000000 | pal.core);
                y += 10;
            }
            g.drawCenteredString(font, Component.translatable("screen.telequinesis.cost", a.cost), (int) cx, y + 2, 0xFF000000 | pal.alt);

            List<FormattedCharSequence> desc = font.split(Component.translatable(a.descKey()), Math.min(300, width - 40));
            int by = (int) Math.min(height - 12 - desc.size() * 10, cy + OUTER + 20);
            for (FormattedCharSequence line : desc) {
                g.drawString(font, line, (int) cx - font.width(line) / 2, by, 0xFFE6DEFF);
                by += 10;
            }
        }
        super.render(g, mx, my, pt);
    }

    private void choose() {
        if (hover >= 0) {
            Net.send(Action.SELECT, hover);
            if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistry.S_TICK.get(), 1.5f, 0.6f));
        }
        onClose();
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        // un toque rápido la deja abierta; mantener y soltar elige
        if (Keys.WHEEL.matches(key, scan) && Util.getMillis() - opened > 180) {
            choose();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Keys.WHEEL.matches(key, scan) && Util.getMillis() - opened > 350) {
            choose();
            return true;
        }
        if (key >= 49 && key < 49 + Ability.WHEEL) {
            hover = key - 49;
            choose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        choose();
        return true;
    }
}
