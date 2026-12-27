package com.telequinesis.client.gui;

import com.telequinesis.ModRegistry;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.fx.Palette;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Pestaña que aparece junto al inventario y abre el apartado de poderes. */
public class PowerTab extends AbstractButton {
    private final AbstractContainerScreen<?> screen;
    private final ItemStack icon = new ItemStack(ModRegistry.CORE.get());

    public PowerTab(AbstractContainerScreen<?> screen) {
        super(0, 0, 26, 24, Component.translatable("screen.telequinesis.title"));
        this.screen = screen;
        setTooltip(Tooltip.create(Component.translatable("screen.telequinesis.tab")));
        follow();
    }

    /** El inventario se recorre cuando se abre el libro de recetas; la pestaña lo sigue. */
    private void follow() {
        if (screen instanceof CreativeModeInventoryScreen) {
            setX(screen.getGuiLeft() - 25);
            setY(screen.getGuiTop() + 8);
        } else {
            setX(screen.getGuiLeft() + 6);
            setY(screen.getGuiTop() - 23);
        }
    }

    @Override
    public void onPress() {
        Net.send(Action.OPEN_MENU);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        follow();
        PsiVisual v = Visuals.local();
        Palette pal = v == null ? Palette.VIOLETA : v.palette();
        boolean hot = isHoveredOrFocused();
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        float beat = 0.5f + 0.5f * (float) Math.sin(Util.getMillis() / 420.0);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF0D0719);
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF0D0719);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | Palette.mix(0x23143F, pal.main, hot ? 0.45f : 0.15f), 0xFF120A24);
        int line = 0xFF000000 | Palette.mix(pal.main, pal.core, hot ? 0.7f : 0.15f * beat);
        g.fill(x + 1, y, x + w - 1, y + 1, line);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, line);
        g.fill(x, y + 1, x + 1, y + h - 1, line);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
        Draw2D.glow(g, x + w / 2, y + h / 2, 15, pal.main, hot ? 0.9f : 0.35f + 0.25f * beat);
        g.renderItem(icon, x + 5, y + 4);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
