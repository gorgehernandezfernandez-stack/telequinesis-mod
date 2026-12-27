package com.telequinesis.client.gui;

import com.telequinesis.ModRegistry;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.Keys;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.Ability;
import com.telequinesis.fx.Palette;
import com.telequinesis.menu.PowerMenu;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/** Apartado de poderes: aquí se agarra el núcleo, se equipa, se ven las habilidades y se elige el color. */
public class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    private static final ResourceLocation TEXTURE = Telequinesis.id("textures/gui/poderes.png");
    private static final int GRID_X = 113, GRID_Y = 19, CELL = 26, COLS = 5;
    private static final int DOT_X = 17, DOT_Y = 95;

    private int hover = -1;

    public PowerScreen(PowerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PowerMenu.WIDTH;
        imageHeight = PowerMenu.HEIGHT;
    }

    private static Palette palette() {
        PsiVisual v = Visuals.local();
        return v == null ? Palette.VIOLETA : v.palette();
    }

    private static int selected() {
        PsiVisual v = Visuals.local();
        return v == null || v.state() == null ? 0 : v.state().selected();
    }

    private int cellAt(double mx, double my) {
        double x = mx - leftPos - GRID_X, y = my - topPos - GRID_Y;
        if (x < 0 || y < 0 || x >= CELL * COLS || y >= CELL * 3) return -1;
        int i = (int) (x / CELL) + (int) (y / CELL) * COLS;
        return i < Ability.ALL.length ? i : -1;
    }

    private int dotAt(double mx, double my) {
        double x = mx - leftPos - DOT_X + 6, y = my - topPos - DOT_Y + 6;
        if (y < 0 || y >= 12 || x < 0) return -1;
        int i = (int) (x / 15);
        return i < Palette.values().length && x - i * 15 < 12 ? i : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        hover = cellAt(mx, my);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        Palette pal = palette();
        int x = leftPos, y = topPos;
        float t = Util.getMillis() / 1000f;
        boolean on = menu.equipped();
        Draw2D.glow(g, x + imageWidth / 2, y + imageHeight / 2, 190, pal.main, 0.22f);
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);

        // retrato con energía
        Draw2D.glow(g, x + 56, y + 62, 42, pal.main, on ? 0.75f + 0.12f * (float) Math.sin(t * 2.2f) : 0.18f);
        for (int k = 0; k < 3; k++) {
            double a = t * (0.5 + k * 0.22) * ((k & 1) == 0 ? 1 : -1) + k;
            Draw2D.arc(g, x + 56, y + 60, 30 + k * 4, 31 + k * 4, a, a + 2.1, Draw2D.argb(on ? 0.75f : 0.20f, pal.alt), Draw2D.argb(on ? 0.30f : 0.08f, pal.main));
        }
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 56, y + 89, 30, x + 56 - mx, y + 42 - my, minecraft.player);
        }
        for (int i = 0; i < Palette.values().length; i++) {
            Palette p = Palette.byId(i);
            int cx = x + DOT_X + i * 15, cy = y + DOT_Y;
            boolean mine = p == pal, hot = dotAt(mx, my) == i;
            if (mine || hot) Draw2D.glow(g, cx, cy, 10, p.main, mine ? 1f : 0.6f);
            Draw2D.circle(g, cx, cy, mine ? 4.6f : 3.8f, 0xFF000000 | p.core, 0xFF000000 | p.main);
        }

        // altar, zócalo y flujo de energía entre los dos
        int ay = y + PowerMenu.CORE_Y + 8, a0 = x + PowerMenu.ALTAR_X + 8, a1 = x + PowerMenu.SOCKET_X + 8;
        boolean waiting = menu.altarFull() && !on;
        float beat = 0.5f + 0.5f * (float) Math.sin(t * 4f);
        if (menu.altarFull()) Draw2D.glow(g, a0, ay, 20, pal.main, waiting ? 0.55f + 0.4f * beat : 0.4f);
        Draw2D.glow(g, a1, ay, 22, on ? pal.alt : pal.main, on ? 0.95f : waiting ? 0.25f + 0.35f * beat : 0.15f);
        for (int k = 0; k < 4; k++) {
            float q = (t * 0.9f + k / 4f) % 1f;
            int px = Math.round(a0 + 13 + (a1 - a0 - 26) * q);
            Draw2D.glow(g, px, ay, 4, pal.alt, waiting ? (float) Math.sin(Math.PI * q) : 0.10f);
        }

        // habilidades
        int sel = selected();
        for (int i = 0; i < Ability.ALL.length; i++) {
            Ability a = Ability.ALL[i];
            int cx = x + GRID_X + i % COLS * CELL, cy = y + GRID_Y + i / COLS * CELL;
            boolean hot = i == hover, chosen = on && a.wheel && i == sel;
            if (chosen) Draw2D.glow(g, cx + 13, cy + 13, 19, pal.main, 0.95f);
            else if (hot) Draw2D.glow(g, cx + 13, cy + 13, 17, pal.main, 0.55f);
            if (chosen || hot) {
                int c = 0xFF000000 | (chosen ? pal.alt : pal.main);
                g.fill(cx + 2, cy + 1, cx + 24, cy + 2, c);
                g.fill(cx + 2, cy + 24, cx + 24, cy + 25, c);
                g.fill(cx + 1, cy + 2, cx + 2, cy + 24, c);
                g.fill(cx + 24, cy + 2, cx + 25, cy + 24, c);
            }
            Draw2D.icon(g, a, cx + 3, cy + 3, 20, on ? (a.wheel ? pal.core : pal.alt) : 0x6E6688, on ? 1f : 0.75f);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        Palette pal = palette();
        g.drawString(font, title, 10, 7, 0xFF000000 | pal.core, false);
        boolean on = menu.equipped();
        small(g, Component.translatable("screen.telequinesis.altar"), PowerMenu.ALTAR_X + 8, 140, 0xFFB9AEE0, true);
        small(g, Component.translatable("screen.telequinesis.socket"), PowerMenu.SOCKET_X + 8, 140, on ? 0xFF000000 | pal.alt : 0xFFB9AEE0, true);

        int x = 115, y = 101, w = 130;
        int shown = hover >= 0 ? hover : on ? selected() : -1;
        if (shown < 0) {
            Component hint = menu.altarFull() ? Component.translatable("screen.telequinesis.hint_take") : Component.translatable("screen.telequinesis.hint_empty");
            lines(g, hint, x, y + 2, w, 0xFFE6DEFF, 5);
            return;
        }
        Ability a = Ability.ALL[shown];
        g.drawString(font, Component.translatable(a.nameKey()), x, y, 0xFF000000 | pal.core, false);
        lines(g, Component.translatable(a.descKey()), x, y + 11, w, 0xFFD5CCF2, 4);
        Component how = Component.translatable("ability.telequinesis." + a.id + ".key",
                Keys.USE.getTranslatedKeyMessage(), Keys.WHEEL.getTranslatedKeyMessage(), Keys.FLIGHT.getTranslatedKeyMessage(), Keys.CRUSH.getTranslatedKeyMessage());
        small(g, how, x, 139, 0xFF000000 | pal.alt, false);
    }

    private void small(GuiGraphics g, Component text, int x, int y, int color, boolean center) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.72f, 0.72f, 1f);
        g.drawString(font, text, center ? -font.width(text) / 2 : 0, 0, color, false);
        g.pose().popPose();
    }

    private void lines(GuiGraphics g, Component text, int x, int y, int w, int color, int max) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.72f, 0.72f, 1f);
        List<FormattedCharSequence> all = font.split(text, (int) (w / 0.72f));
        for (int i = 0; i < Math.min(max, all.size()); i++) g.drawString(font, all.get(i), 0, i * 9, color, false);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int c = cellAt(mx, my);
            if (c >= 0) {
                if (Ability.ALL[c].wheel && menu.equipped()) {
                    Net.send(Action.SELECT, c);
                    click(1.3f);
                }
                return true;
            }
            int d = dotAt(mx, my);
            if (d >= 0) {
                Net.send(Action.PALETTE, d);
                click(1f + d * 0.06f);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void click(float pitch) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistry.S_TICK.get(), pitch, 0.6f));
    }
}
