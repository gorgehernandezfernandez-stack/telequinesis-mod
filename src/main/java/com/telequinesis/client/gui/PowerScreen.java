package com.telequinesis.client.gui;

import com.telequinesis.ModRegistry;
import com.telequinesis.client.Keys;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Sect;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Apartado de poderes, todo de vidrio: aquí se agarra el núcleo, se equipa y se ve la lista completa con sus letras. */
public class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    /** Un renglón: el nombre de lo que hace, y la letra o el botón del ratón (1 izquierdo, 2 derecho) con que se usa. */
    private record Cell(String id, Ability key, int mouse) {
        Cell(Ability a) {
            this(a.id, a, 0);
        }

        String name() {
            return "ability.telequinesis." + id;
        }
    }

    private static Cell click(Ability a, int mouse) {
        return new Cell(a.id, a, mouse);
    }

    /** Una hoja por apartado; lo que se hace con clics va junto a lo que lo prepara. */
    private static final Cell[][] PAGES = {
            {new Cell(Ability.GRAB), click(Ability.TEAR, 1), click(Ability.HURL, 2), new Cell(Ability.HEAD), new Cell(Ability.CRUSH), new Cell(Ability.SLAM),
                    new Cell(Ability.HEART), new Cell(Ability.WAVE), new Cell(Ability.SPIKES), new Cell(Ability.SLICE), new Cell(Ability.BLENDER), new Cell(Ability.FLIGHT)},
            {new Cell(Ability.BLADES), new Cell("tirar", Ability.BLADES, 1), click(Ability.GATHER, 2), new Cell(Ability.SHIELD), new Cell(Ability.RAIN), new Cell(Ability.CAGE),
                    new Cell(Ability.FORGE), new Cell(Ability.UPROOT), new Cell(Ability.FLIGHT)},
            {new Cell(Ability.STRIP), new Cell("quitar", Ability.STRIP, 1), new Cell(Ability.METEOR), new Cell("caer", Ability.METEOR, 1), new Cell(Ability.WALL), new Cell(Ability.DOME),
                    new Cell(Ability.BURY), new Cell(Ability.FLIGHT)},
            {new Cell("soltar", Ability.GRAB, 0), new Cell("lata", Ability.CRUSH, 0), new Cell(Ability.SPLINTER), new Cell(Ability.BALL), new Cell(Ability.DISMANTLE)}};
    /** Las hojas de cada poder: la telequinesis tiene la suya y la del gólem; el magnetismo, sus dos apartados. */
    private static final int[][] TABS = {{0, 3}, {1, 2}};
    private static final int TAB_W = 56, TAB_H = 12, TAB_Y = 5;
    /** Los iconos de los dos poderes, arriba a la derecha. */
    private static final int ICON_X = 211, ICON_W = 20, ICON_H = 14, ICON_Y = 4;
    private static final int LIST_X = 97, LIST_Y = 19, CELL_W = 76, CELL_H = 14, ROWS = 6;

    private final ItemStack mind = new ItemStack(ModRegistry.core(false)), iron = new ItemStack(ModRegistry.core(true));
    private int hover = -1, page;

    private Cell[] cells() {
        return PAGES[page];
    }

    private Sect sect() {
        return Sect.byId(page);
    }

    public PowerScreen(PowerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PowerMenu.WIDTH;
        imageHeight = PowerMenu.HEIGHT;
        PsiVisual v = Visuals.local();
        page = tabs()[0];
        if (v != null) for (int t : tabs()) if (t == v.sect().ordinal()) page = t;
    }

    private int[] tabs() {
        return TABS[menu.metal ? 1 : 0];
    }

    private int iconAt(double mx, double my) {
        double x = mx - leftPos - ICON_X, y = my - topPos - ICON_Y;
        return x < 0 || y < 0 || x >= ICON_W * 2 || y >= ICON_H ? -1 : (int) (x / ICON_W);
    }

    private int tabAt(double mx, double my) {
        double x = mx - leftPos - LIST_X, y = my - topPos - TAB_Y;
        return x < 0 || y < 0 || x >= TAB_W * tabs().length || y >= TAB_H ? -1 : tabs()[(int) (x / TAB_W)];
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int icon = iconAt(mx, my);
        if (icon >= 0) {
            if (icon != (menu.metal ? 1 : 0)) Net.send(Action.OPEN_MENU, icon);
            return true;
        }
        int t = tabAt(mx, my);
        if (t < 0) return super.mouseClicked(mx, my, button);
        if (t != page && minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistry.S_TICK.get(), 1.1f));
        page = t;
        return true;
    }

    private int cellAt(double mx, double my) {
        double x = mx - leftPos - LIST_X, y = my - topPos - LIST_Y;
        if (x < 0 || y < 0 || x >= CELL_W * 2 || y >= CELL_H * ROWS) return -1;
        int i = (int) (x / CELL_W) * ROWS + (int) (y / CELL_H);
        return i < cells().length ? i : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // apenas una sombra: el mundo se sigue viendo detrás
        g.fill(0, 0, width, height, 0x38000000);
        hover = cellAt(mx, my);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        int icon = iconAt(mx, my);
        if (icon >= 0) g.renderTooltip(font, Component.translatable(icon == 1 ? "power.telequinesis.iron" : "power.telequinesis.mind"), mx, my);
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
        for (int k = 0; k < 2; k++) {
            int ix = x + ICON_X + k * ICON_W, iy = y + ICON_Y;
            boolean here = k == (menu.metal ? 1 : 0), hot = iconAt(mx, my) == k;
            Draw2D.glass(g, ix, iy, ICON_W - 1, ICON_H, here ? 1f : 0.5f);
            if (here || hot) g.fill(ix + 1, iy + 1, ix + ICON_W - 2, iy + ICON_H - 1, Draw2D.argb(here ? 0.22f : 0.12f, 0xFFFFFF));
            g.pose().pushPose();
            g.pose().translate(ix + 3.5f, iy + 1, 0);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.renderItem(k == 1 ? iron : mind, 0, 0);
            g.pose().popPose();
        }
        for (int n = 0; n < tabs().length; n++) {
            int i = tabs()[n], tx = x + LIST_X - 1 + n * TAB_W, ty = y + TAB_Y;
            boolean here = i == page, hot = tabAt(mx, my) == i;
            Draw2D.glass(g, tx, ty, TAB_W - 1, TAB_H, here ? 1f : 0.5f);
            if (here || hot) g.fill(tx + 1, ty + 1, tx + TAB_W - 2, ty + TAB_H - 1, Draw2D.argb(here ? 0.22f : 0.12f, 0xFFFFFF));
            String s = Component.translatable("screen.telequinesis.page" + i).getString();
            float k = Math.min(0.75f, (TAB_W - 5) / (float) Math.max(1, font.width(s)));
            g.pose().pushPose();
            g.pose().translate(tx + (TAB_W - 1) / 2f, ty + TAB_H / 2f - 4 * k + 0.5f, 0);
            g.pose().scale(k, k, 1f);
            g.drawString(font, s, -font.width(s) / 2, 0, Draw2D.argb(here ? 1f : 0.7f, 0xFFFFFF), false);
            g.pose().popPose();
        }
        for (int i = 0; i < cells().length; i++) {
            Cell a = cells()[i];
            int cx = x + LIST_X + i / ROWS * CELL_W, cy = y + LIST_Y + i % ROWS * CELL_H;
            float dim = on ? 1f : 0.55f;
            if (i == hover) g.fill(cx, cy + 1, cx + CELL_W, cy + CELL_H, 0x2EFFFFFF);
            int kw;
            if (a.mouse() > 0) {
                Draw2D.mouse(g, cx + 4, cy + 2, a.mouse() == 2, i == hover ? 1f : 0.4f, dim);
                kw = 13;
            } else {
                kw = Draw2D.keycap(g, font, Keys.label(sect(), a.key()), cx + 2, cy + 2, i == hover ? 1f : 0.15f, dim);
            }
            fit(g, Component.translatable(a.name()).getString(), cx + kw + 5, cy + 4, CELL_W - kw - 7, Draw2D.argb((i == hover ? 1f : 0.88f) * dim, 0xFFFFFF));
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
        if (hover >= 0) text = Component.translatable(cells()[hover].name() + ".desc");
        else if (on && sect() == Sect.GOLEM) text = Component.translatable("screen.telequinesis.hint_golem");
        else if (on) text = Component.translatable(menu.metal ? "screen.telequinesis.hint_metal" : "screen.telequinesis.hint_on", Keys.text(menu.metal ? Keys.NEXT : Keys.POWER), Keys.text(Keys.POWER));
        else text = Component.translatable(menu.altarFull() ? "screen.telequinesis.hint_take" : menu.metal ? "screen.telequinesis.hint_empty_metal" : "screen.telequinesis.hint_empty");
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
