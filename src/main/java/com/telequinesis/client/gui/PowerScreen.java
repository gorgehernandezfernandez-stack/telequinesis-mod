package com.telequinesis.client.gui;

import com.telequinesis.client.Keys;
import com.telequinesis.core.Ability;
import com.telequinesis.menu.PowerMenu;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/** Apartado de poderes, todo de vidrio: aquí se agarra el núcleo, se equipa y se ve la lista completa con sus letras. */
public class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    /** Orden de la lista: agarrar y lo que se hace con quien está agarrado van juntos. */
    private static final Ability[] ORDER = {
            Ability.GRAB, Ability.TEAR, Ability.HURL, Ability.HEAD, Ability.CRUSH, Ability.SLAM,
            Ability.HEART, Ability.WAVE, Ability.SPIKES, Ability.SLICE, Ability.BLENDER, Ability.FLIGHT};
    private static final int LIST_X = 97, LIST_Y = 19, CELL_W = 76, CELL_H = 14, ROWS = 6;

    private int hover = -1;

    public PowerScreen(PowerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PowerMenu.WIDTH;
        imageHeight = PowerMenu.HEIGHT;
    }

    private int cellAt(double mx, double my) {
        double x = mx - leftPos - LIST_X, y = my - topPos - LIST_Y;
        if (x < 0 || y < 0 || x >= CELL_W * 2 || y >= CELL_H * ROWS) return -1;
        int i = (int) (x / CELL_W) * ROWS + (int) (y / CELL_H);
        return i < ORDER.length ? i : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // apenas una sombra: el mundo se sigue viendo detrás
        g.fill(0, 0, width, height, 0x38000000);
        hover = cellAt(mx, my);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        float t = Util.getMillis() / 1000f;
        boolean on = menu.equipped(), waiting = menu.altarFull() && !on;
        float beat = 0.5f + 0.5f * (float) Math.sin(t * 4f);

        Draw2D.glass(g, x, y, imageWidth, imageHeight, 1f);
        // retrato
        Draw2D.glass(g, x + 8, y + 18, 84, 88, 0.8f);
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 50, y + 99, 36, x + 50 - mx, y + 42 - my, minecraft.player);
        }
        // núcleo y zócalo
        slot(g, x + PowerMenu.ALTAR_X, y + PowerMenu.CORE_Y, waiting ? 0.35f + 0.45f * beat : 0.15f);
        slot(g, x + PowerMenu.SOCKET_X, y + PowerMenu.CORE_Y, on ? 0.95f : waiting ? 0.25f + 0.55f * beat : 0.35f);
        int ay = y + PowerMenu.CORE_Y + 8, a0 = x + PowerMenu.ALTAR_X + 21, a1 = x + PowerMenu.SOCKET_X - 6;
        for (int k = 0; k < 3; k++) {
            float q = (t * 0.8f + k / 3f) % 1f;
            int px = Math.round(a0 + (a1 - a0) * q);
            int c = Draw2D.argb(waiting ? 0.9f * (float) Math.sin(Math.PI * q) : 0.18f, 0xFFFFFF);
            g.fill(px, ay - 1, px + 3, ay + 1, c);
        }

        // lista de poderes
        Draw2D.glass(g, x + LIST_X - 2, y + LIST_Y - 1, CELL_W * 2 + 4, CELL_H * ROWS + 3, 0.8f);
        for (int i = 0; i < ORDER.length; i++) {
            Ability a = ORDER[i];
            int cx = x + LIST_X + i / ROWS * CELL_W, cy = y + LIST_Y + i % ROWS * CELL_H;
            float dim = on ? 1f : 0.55f;
            if (i == hover) g.fill(cx, cy + 1, cx + CELL_W, cy + CELL_H, 0x2EFFFFFF);
            int kw;
            if (a == Ability.TEAR || a == Ability.HURL) {
                Draw2D.mouse(g, cx + 4, cy + 2, a == Ability.HURL, i == hover ? 1f : 0.4f, dim);
                kw = 13;
            } else {
                kw = Draw2D.keycap(g, font, Keys.label(a), cx + 2, cy + 2, i == hover ? 1f : 0.15f, dim);
            }
            fit(g, Component.translatable(a.nameKey()).getString(), cx + kw + 5, cy + 4, CELL_W - kw - 7, Draw2D.argb((i == hover ? 1f : 0.88f) * dim, 0xFFFFFF));
        }
        // explicación
        Draw2D.glass(g, x + LIST_X - 2, y + 107, CELL_W * 2 + 4, 36, 0.8f);

        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) slot(g, x + PowerMenu.INV_X + c * 18, y + PowerMenu.INV_Y + r * 18, 0.12f);
        for (int c = 0; c < 9; c++) slot(g, x + PowerMenu.INV_X + c * 18, y + PowerMenu.HOTBAR_Y, 0.20f);
    }

    /** Casilla de vidrio. */
    private static void slot(GuiGraphics g, int x, int y, float bright) {
        g.fill(x, y, x + 16, y + 16, 0x30000000);
        g.fill(x, y, x + 16, y + 16, Draw2D.argb(0.05f + 0.10f * bright, 0xFFFFFF));
        Draw2D.frame(g, x - 1, y - 1, 18, 18, Draw2D.argb(0.14f + 0.75f * bright, 0xFFFFFF), Draw2D.argb(0.08f + 0.55f * bright, 0xFFFFFF));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 9, 6, 0xF2FFFFFF, false);
        boolean on = menu.equipped();
        small(g, Component.translatable("screen.telequinesis.altar"), PowerMenu.ALTAR_X + 8, 133, 0xB0FFFFFF, true);
        small(g, Component.translatable("screen.telequinesis.socket"), PowerMenu.SOCKET_X + 8, 133, on ? 0xFFFFFFFF : 0xB0FFFFFF, true);
        Component text;
        if (hover >= 0) text = Component.translatable(ORDER[hover].descKey());
        else if (on) text = Component.translatable("screen.telequinesis.hint_on", Keys.text(Keys.POWER));
        else text = Component.translatable(menu.altarFull() ? "screen.telequinesis.hint_take" : "screen.telequinesis.hint_empty");
        lines(g, text, LIST_X + 3, 111, CELL_W * 2 - 6, 0xE6FFFFFF, 4);
    }

    private void fit(GuiGraphics g, String s, int x, int y, int max, int color) {
        float k = Math.min(0.85f, max / (float) Math.max(1, font.width(s)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - k) * 4f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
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
        g.pose().scale(0.75f, 0.75f, 1f);
        List<FormattedCharSequence> all = font.split(text, (int) (w / 0.75f));
        for (int i = 0; i < Math.min(max, all.size()); i++) g.drawString(font, all.get(i), 0, i * 10, color, false);
        g.pose().popPose();
    }
}
