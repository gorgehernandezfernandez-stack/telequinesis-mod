package com.telequinesis.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.telequinesis.Telequinesis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Formas suaves para la interfaz: arcos, sectores e íconos. */
public final class Draw2D {
    private static final ResourceLocation GLOW = Telequinesis.id("textures/gui/brillo.png");

    private Draw2D() {}

    public static int argb(float alpha, int rgb) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return a << 24 | rgb & 0xFFFFFF;
    }

    /** Arco con degradado de adentro hacia afuera. Ángulos en radianes; 0 = derecha, crece hacia abajo. */
    public static void arc(GuiGraphics g, float cx, float cy, float r0, float r1, double a0, double a1, int inner, int outer) {
        if (Math.abs(a1 - a0) < 1.0e-3) return;
        g.flush();
        Matrix4f m = g.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int n = Math.max(2, (int) Math.ceil(Math.abs(a1 - a0) / (Math.PI / 40)));
        for (int i = 0; i <= n; i++) {
            double a = a0 + (a1 - a0) * i / n;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            point(b, m, cx + c * r0, cy + s * r0, inner);
            point(b, m, cx + c * r1, cy + s * r1, outer);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    private static void point(BufferBuilder b, Matrix4f m, float x, float y, int argb) {
        b.vertex(m, x, y, 0f).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    public static void circle(GuiGraphics g, float cx, float cy, float r, int inner, int outer) {
        arc(g, cx, cy, 0f, r, 0, Math.PI * 2, inner, outer);
    }

    // ------------------------------------------------------------------ vidrio

    /** Placa transparente: se ve todo atrás, con una orilla de luz como de vidrio. */
    public static void glass(GuiGraphics g, int x, int y, int w, int h, float show) {
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, argb(0.30f * show, 0x0B0F14), argb(0.42f * show, 0x05070A));
        frame(g, x, y, w, h, argb(0.42f * show, 0xFFFFFF), argb(0.13f * show, 0xFFFFFF));
        // reflejo de arriba
        g.fillGradient(x + 1, y + 1, x + w - 1, y + Math.min(h - 1, 12), argb(0.10f * show, 0xFFFFFF), argb(0f, 0xFFFFFF));
    }

    /** Orilla de un pixel con las esquinas abiertas, clara arriba y tenue abajo. */
    public static void frame(GuiGraphics g, int x, int y, int w, int h, int top, int bottom) {
        g.fill(x + 1, y, x + w - 1, y + 1, top);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, bottom);
        g.fillGradient(x, y + 1, x + 1, y + h - 1, top, bottom);
        g.fillGradient(x + w - 1, y + 1, x + w, y + h - 1, top, bottom);
    }

    /** Cuadrito con la letra de una tecla. Devuelve su ancho. */
    public static int keycap(GuiGraphics g, Font font, String text, int x, int y, float bright, float show) {
        int w = Math.max(11, font.width(text) + 5);
        g.fill(x + 1, y + 1, x + w - 1, y + 10, argb((0.10f + 0.30f * bright) * show, 0xFFFFFF));
        frame(g, x, y, w, 11, argb((0.45f + 0.5f * bright) * show, 0xFFFFFF), argb((0.25f + 0.4f * bright) * show, 0xFFFFFF));
        g.drawString(font, text, x + (w - font.width(text) + 1) / 2, y + 2, argb((0.62f + 0.38f * bright) * show, 0xFFFFFF), false);
        return w;
    }

    /** Ratoncito con el botón izquierdo o derecho encendido. */
    public static void mouse(GuiGraphics g, int x, int y, boolean right, float bright, float show) {
        int line = argb((0.5f + 0.4f * bright) * show, 0xFFFFFF), on = argb((0.55f + 0.45f * bright) * show, 0xFFFFFF), body = argb(0.12f * show, 0xFFFFFF);
        g.fill(x + 1, y + 1, x + 8, y + 10, body);
        g.fill(x + 1, y, x + 8, y + 1, line);
        g.fill(x + 1, y + 10, x + 8, y + 11, line);
        g.fill(x, y + 1, x + 1, y + 10, line);
        g.fill(x + 8, y + 1, x + 9, y + 10, line);
        g.fill(x + 1, y + 5, x + 8, y + 6, line);
        g.fill(right ? x + 5 : x + 1, y + 1, right ? x + 8 : x + 4, y + 5, on);
    }

    /** Resplandor suave detrás de un elemento. */
    public static void glow(GuiGraphics g, int cx, int cy, int r, int rgb, float alpha) {
        texture(g, GLOW, cx - r, cy - r, r * 2, r * 2, 0, 0, 64, 64, 64, 64, rgb, alpha);
    }

    public static void texture(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, float u, float v, int uw, int vh, int tw, int th, int rgb, float alpha) {
        if (alpha <= 0.004f) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
        g.blit(tex, x, y, w, h, u, v, uw, vh, tw, th);
        g.setColor(1f, 1f, 1f, 1f);
    }
}
