package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * En lugar de dibujar a la criatura, apunta cada cara de su modelo.
 * Sirve para cualquier mob, también los de otros mods, sin conocer su forma de antemano.
 */
final class Recorder implements MultiBufferSource {
    private static final Map<RenderType, Boolean> USEFUL = new IdentityHashMap<>();

    final List<Poly> quads = new ArrayList<>();
    private final Map<RenderType, VertexConsumer> sinks = new IdentityHashMap<>();

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return sinks.computeIfAbsent(type, t -> new Sink(USEFUL.computeIfAbsent(t, Recorder::useful) ? t : null));
    }

    /** Solo piel, ropa y armadura: nada de brillos, textos ni objetos en la mano. */
    private static boolean useful(RenderType t) {
        if (t.format() != DefaultVertexFormat.NEW_ENTITY || t.mode() != VertexFormat.Mode.QUADS) return false;
        String s = t.toString();
        // la descripción completa trae la palabra "outline" en todos: para eso solo cuenta el nombre
        int end = s.indexOf(':');
        String name = end > 0 ? s.substring(0, end) : s;
        return !name.contains("glint") && !name.contains("swirl") && !name.contains("outline") && !name.contains("crumbling") && !s.contains("textures/atlas/");
    }

    private final class Sink implements VertexConsumer {
        private final RenderType type;
        private float[] v = new float[20];
        private int n;
        private float x, y, z, u, w, nx, ny, nz;
        private int rgb = 0xFFFFFF, fixed = -1;

        Sink(RenderType type) {
            this.type = type;
        }

        @Override
        public VertexConsumer vertex(double a, double b, double c) {
            x = (float) a;
            y = (float) b;
            z = (float) c;
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            rgb = r << 16 | g << 8 | b;
            return this;
        }

        @Override
        public VertexConsumer uv(float a, float b) {
            u = a;
            w = b;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int a, int b) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int a, int b) {
            return this;
        }

        @Override
        public VertexConsumer normal(float a, float b, float c) {
            nx = a;
            ny = b;
            nz = c;
            return this;
        }

        @Override
        public void endVertex() {
            if (type == null) return;
            int k = n++ * 5;
            v[k] = x;
            v[k + 1] = y;
            v[k + 2] = z;
            v[k + 3] = u;
            v[k + 4] = w;
            if (n < 4) return;
            n = 0;
            quads.add(new Poly(type, v, nx, ny, nz, fixed >= 0 ? fixed : rgb));
            v = new float[20];
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            fixed = r << 16 | g << 8 | b;
        }

        @Override
        public void unsetDefaultColor() {
            fixed = -1;
        }
    }
}
