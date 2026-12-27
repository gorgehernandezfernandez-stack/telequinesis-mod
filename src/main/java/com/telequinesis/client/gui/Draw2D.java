package com.telequinesis.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.telequinesis.Telequinesis;
import com.telequinesis.core.Ability;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Formas suaves para la interfaz: arcos, sectores e íconos. */
public final class Draw2D {
    private static final ResourceLocation ICONS = Telequinesis.id("textures/gui/iconos.png");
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

    public static void icon(GuiGraphics g, Ability a, int x, int y, int size, int rgb, float alpha) {
        texture(g, ICONS, x, y, size, size, a.ordinal() % 8 * 64, a.ordinal() / 8 * 64, 64, 64, 512, 128, rgb, alpha);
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
