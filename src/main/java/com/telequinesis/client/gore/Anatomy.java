package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Pasa a la criatura, tal como se ve en este instante, a cajas que se pueden cortar. */
final class Anatomy {
    /** true mientras se está copiando el modelo: los ganchos de dibujo no deben meterse. */
    static boolean copying;

    private Anatomy() {}

    /**
     * @param base inclinación extra que ya traía (por estar colgando del agarre)
     * @return cajas en coordenadas relativas a los pies, con los ejes del mundo
     */
    static List<Part> of(LivingEntity e, float pt, PoseStack base) {
        Recorder rec = new Recorder();
        EntityRenderer<? super LivingEntity> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        boolean before = copying;
        copying = true;
        try {
            r.render(e, Mth.rotLerp(pt, e.yRotO, e.getYRot()), pt, base, rec, 0xF000F0);
        } catch (RuntimeException ex) {
            // un mod con un render especial: se queda sin pedazos, pero no truena el juego
            return new ArrayList<>();
        } finally {
            copying = before;
        }
        List<Part> parts = boxes(rec.quads);
        classify(parts, Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot));
        return parts;
    }

    /** Las caras llegan seguidas, seis por caja: se juntan mientras no se pasen de ocho esquinas. */
    private static List<Part> boxes(List<Poly> quads) {
        List<Part> out = new ArrayList<>();
        List<Poly> now = new ArrayList<>();
        List<float[]> corners = new ArrayList<>();
        for (Poly q : quads) {
            boolean fits = now.size() < 6;
            if (fits) for (Poly o : now) if (o.type != q.type || o.nx * q.nx + o.ny * q.ny + o.nz * q.nz > 0.99f) fits = false;
            if (fits) {
                int extra = 0;
                for (int i = 0; i < 20; i += 5) if (!known(corners, q.v, i)) extra++;
                fits = corners.size() + extra <= 8;
            }
            if (!fits) {
                out.add(new Part(now));
                now = new ArrayList<>();
                corners.clear();
            }
            now.add(q);
            for (int i = 0; i < 20; i += 5) if (!known(corners, q.v, i)) corners.add(new float[]{q.v[i], q.v[i + 1], q.v[i + 2]});
        }
        if (!now.isEmpty()) out.add(new Part(now));
        out.removeIf(p -> p.area < 1.0e-5f);
        return out;
    }

    private static boolean known(List<float[]> corners, float[] v, int i) {
        for (float[] c : corners) {
            float x = c[0] - v[i], y = c[1] - v[i + 1], z = c[2] - v[i + 2];
            if (x * x + y * y + z * z < 1.0e-7f) return true;
        }
        return false;
    }

    /** Junta las cajas que van pegadas (sombrero con cabeza, manga con brazo) y averigua cuál es la cabeza y cuál el torso. */
    private static void classify(List<Part> parts, float bodyYaw) {
        int n = parts.size();
        int[] root = new int[n];
        for (int i = 0; i < n; i++) root[i] = i;
        for (int i = 0; i < n; i++) {
            Part a = parts.get(i);
            for (int j = i + 1; j < n; j++) {
                Part b = parts.get(j);
                Part big = a.area >= b.area ? a : b, small = big == a ? b : a;
                float in = big.holds(small, 0.09f), ratio = small.area / big.area;
                if (in < 0.5f) continue;
                boolean whole = in > 0.98f;
                // si la envuelve completa, la de afuera es ropa
                if (whole && ratio > 0.3f) big.shell = true;
                // las piernas también tocan al torso: solo se pega lo que está adentro o es chiquito (nariz, cuernos)
                if (whole || ratio < 0.13f) root[find(root, i)] = find(root, j);
            }
        }
        double yaw = Math.toRadians(bodyYaw);
        float fx = (float) -Math.sin(yaw), fz = (float) Math.cos(yaw), total = 0;
        float[] mass = new float[n], cy = new float[n], cf = new float[n];
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            p.group = find(root, i);
            if (p.shell) continue;
            mass[p.group] += p.volume;
            cy[p.group] += p.cy * p.volume;
            cf[p.group] += (p.cx * fx + p.cz * fz) * p.volume;
            total += p.volume;
        }
        // la cabeza es lo que está más arriba y más adelante, sin contar lo que casi no tiene cuerpo
        int head = -1, torso = -1;
        float best = -Float.MAX_VALUE;
        for (int g = 0; g < n; g++) {
            if (mass[g] < total * 0.02f || mass[g] <= 0) continue;
            float score = cy[g] / mass[g] + 0.6f * cf[g] / mass[g];
            if (score > best) {
                best = score;
                head = g;
            }
        }
        // si eso va montado en algo más grande (hocico, pico, sombrero), la cabeza es lo que lo carga
        for (int round = 0; round < 3 && head >= 0; round++) {
            int under = -1;
            for (Part h : parts) {
                if (h.shell || h.group == head || mass[h.group] < mass[head] * 0.9f) continue;
                for (Part p : parts) if (p.group == head && !p.shell && h.holds(p, 0.09f) >= 0.4f) under = h.group;
            }
            if (under < 0) break;
            int old = head;
            for (Part o : parts) if (o.group == old) o.group = under;
            mass[under] += mass[old];
            mass[old] = 0;
            head = under;
        }
        for (int g = 0; g < n; g++) if (g != head && mass[g] > 0 && (torso < 0 || mass[g] > mass[torso])) torso = g;
        // orejas, cuernos, picos y alas de sombrero se van con la cabeza
        for (Part p : parts) {
            if (head < 0 || p.group == head || p.group == torso) continue;
            for (Part h : parts) {
                if (h.group != head || h.shell) continue;
                boolean stuck = mass[p.group] < mass[head] * 0.5f && p.cy > h.min[1] - 0.03f && h.holds(p, 0.09f) >= 0.4f;
                if (!stuck && !h.contains(p.cx, p.cy, p.cz, 0.05f)) continue;
                int old = p.group;
                for (Part o : parts) if (o.group == old) o.group = head;
                break;
            }
        }
        for (Part p : parts) p.kind = p.group == head ? Part.HEAD : p.group == torso ? Part.TORSO : Part.LIMB;
    }

    private static int find(int[] root, int i) {
        while (root[i] != i) i = root[i] = root[root[i]];
        return i;
    }
}
