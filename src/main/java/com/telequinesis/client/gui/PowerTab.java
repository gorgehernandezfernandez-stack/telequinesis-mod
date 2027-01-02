package com.telequinesis.client.gui;

import com.telequinesis.ModRegistry;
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

/** Pestaña que aparece junto al inventario y abre un poder; cada uno tiene la suya con su icono. */
public class PowerTab extends AbstractButton {
    private final AbstractContainerScreen<?> screen;
    private final boolean metal;
    private final ItemStack icon;

    public PowerTab(AbstractContainerScreen<?> screen, boolean metal) {
        super(0, 0, 26, 24, Component.translatable(metal ? "power.telequinesis.iron" : "power.telequinesis.mind"));
        this.screen = screen;
        this.metal = metal;
        icon = new ItemStack(ModRegistry.core(metal));
        setTooltip(Tooltip.create(getMessage()));
        follow();
    }

    /** El inventario se recorre cuando se abre el libro de recetas; la pestaña lo sigue. */
    private void follow() {
        if (screen instanceof CreativeModeInventoryScreen) {
            setX(screen.getGuiLeft() - 25);
            setY(screen.getGuiTop() + (metal ? 34 : 8));
        } else {
            setX(screen.getGuiLeft() + (metal ? 34 : 6));
            setY(screen.getGuiTop() - 23);
        }
    }

    @Override
    public void onPress() {
        Net.send(Action.OPEN_MENU, metal ? 1 : 0);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        follow();
        boolean hot = isHoveredOrFocused();
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        float beat = 0.5f + 0.5f * (float) Math.sin(Util.getMillis() / 420.0);
        Draw2D.glass(g, x, y, w, h, 1f);
        if (hot) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x33FFFFFF);
        Draw2D.glow(g, x + w / 2, y + h / 2, 13, 0xFFFFFF, hot ? 0.55f : 0.12f + 0.16f * beat);
        g.renderItem(icon, x + 5, y + 4);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
