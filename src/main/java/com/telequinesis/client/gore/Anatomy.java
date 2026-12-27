package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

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
        EntityRenderer<? super LivingEntity> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        List<Poly> all;
        boolean[] head = null;
        List<ModelPart> hidden = new ArrayList<>();
        boolean before = copying;
        copying = true;
        try {
            all = copy(r, e, pt, base);
            for (ModelPart h : heads(r)) h.getAllParts().filter(p -> !p.skipDraw).forEach(hidden::add);
            if (!hidden.isEmpty()) {
                for (ModelPart p : hidden) p.skipDraw = true;
                head = missing(all, copy(r, e, pt, base));
            }
        } catch (RuntimeException ex) {
            // un mod con un render especial: se queda sin pedazos, pero no truena el juego
            return new ArrayList<>();
        } finally {
            for (ModelPart p : hidden) p.skipDraw = false;
            copying = before;
        }
        List<Part> parts = boxes(all, head);
        classify(parts, Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot));
        return parts;
    }

    /** Las cajas de una pieza de armadura: lo que deja de dibujarse al quitársela. Se la quita también a la copia de este cliente. */
    static List<Part> armor(LivingEntity e, EquipmentSlot slot, float pt, PoseStack base) {
        if (e.getItemBySlot(slot).isEmpty()) return new ArrayList<>();
        EntityRenderer<? super LivingEntity> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        boolean before = copying;
        copying = true;
        try {
            List<Poly> all = copy(r, e, pt, base), mine = new ArrayList<>();
            e.setItemSlot(slot, ItemStack.EMPTY);
            boolean[] gone = missing(all, copy(r, e, pt, base));
            if (gone == null) return new ArrayList<>();
            for (int i = 0; i < gone.length; i++) if (gone[i]) mine.add(all.get(i));
            return boxes(mine, null);
        } catch (RuntimeException ex) {
            return new ArrayList<>();
        } finally {
            copying = before;
        }
    }

    private static List<Poly> copy(EntityRenderer<? super LivingEntity> r, LivingEntity e, float pt, PoseStack base) {
        Recorder rec = new Recorder();
        r.render(e, Mth.rotLerp(pt, e.yRotO, e.getYRot()), pt, base, rec, 0xF000F0);
        return rec.quads;
    }

    // ------------------------------------------------------------------ la cabeza según el modelo

    /** AgeableListModel.headParts(): caballos, vacas, gallinas, lobos... */
    @Nullable
    private static final Method HEAD_PARTS = headParts();

    @Nullable
    private static Method headParts() {
        try {
            return ObfuscationReflectionHelper.findMethod(AgeableListModel.class, "m_5607_");
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Las piezas que son cabeza; vacío si el modelo no lo dice y toca adivinar por la forma. */
    private static List<ModelPart> heads(EntityRenderer<?> r) {
        List<ModelPart> out = new ArrayList<>();
        if (!(r instanceof LivingEntityRenderer<?, ?> lr)) return out;
        Object m = lr.getModel();
        if (m instanceof HierarchicalModel<?> h) {
            for (String name : new String[]{"head", "center_head", "left_head", "right_head"}) h.getAnyDescendantWithName(name).ifPresent(out::add);
        }
        if (out.isEmpty() && m instanceof HeadedModel h) out.add(h.getHead());
        if (out.isEmpty() && m instanceof AgeableListModel<?> && HEAD_PARTS != null) {
            try {
                for (Object o : (Iterable<?>) HEAD_PARTS.invoke(m)) if (o instanceof ModelPart p) out.add(p);
            } catch (ReflectiveOperationException ex) {
                out.clear();
            }
        }
        return out;
    }

    /** Las caras que dejan de salir al esconder la cabeza; null si las dos copias no cuadran. */
    @Nullable
    private static boolean[] missing(List<Poly> all, List<Poly> rest) {
        boolean[] out = new boolean[all.size()];
        int j = 0, n = 0;
        for (int i = 0; i < out.length; i++) {
            if (j < rest.size() && same(all.get(i), rest.get(j))) {
                j++;
            } else {
                out[i] = true;
                n++;
            }
        }
        return j == rest.size() && n > 0 ? out : null;
    }

    /** Se comparan por el lugar que ocupan en la textura: no cambia aunque la criatura tiemble. */
    private static boolean same(Poly a, Poly b) {
        if (a.type != b.type) return false;
        for (int i = 3; i < 20; i += 5) if (a.v[i] != b.v[i] || a.v[i + 1] != b.v[i + 1]) return false;
        return true;
    }

    // ------------------------------------------------------------------ cajas

    /** Las caras llegan seguidas, seis por caja: se juntan mientras no se pasen de ocho esquinas. */
    private static List<Part> boxes(List<Poly> quads, @Nullable boolean[] head) {
        List<Part> out = new ArrayList<>();
        List<Poly> now = new ArrayList<>();
        List<float[]> corners = new ArrayList<>();
        boolean sure = false;
        for (int k = 0; k < quads.size(); k++) {
            Poly q = quads.get(k);
            boolean mine = head != null && head[k], fits = now.size() < 6 && (now.isEmpty() || mine == sure);
            if (fits) for (Poly o : now) if (o.type != q.type || o.nx * q.nx + o.ny * q.ny + o.nz * q.nz > 0.99f) fits = false;
            if (fits) {
                int extra = 0;
                for (int i = 0; i < 20; i += 5) if (!known(corners, q.v, i)) extra++;
                fits = corners.size() + extra <= 8;
            }
            if (!fits) {
                out.add(box(now, sure));
                now = new ArrayList<>();
                corners.clear();
            }
            sure = mine;
            now.add(q);
            for (int i = 0; i < 20; i += 5) if (!known(corners, q.v, i)) corners.add(new float[]{q.v[i], q.v[i + 1], q.v[i + 2]});
        }
        if (!now.isEmpty()) out.add(box(now, sure));
        out.removeIf(p -> p.area < 1.0e-5f);
        return out;
    }

    private static Part box(List<Poly> faces, boolean sure) {
        Part p = new Part(faces);
        p.sure = sure;
        float[] a = new float[faces.size()];
        for (int i = 0; i < a.length; i++) a[i] = faces.get(i).area();
        java.util.Arrays.sort(a);
        p.flat = a.length < 4 || a[a.length - 3] < a[a.length - 1] * 0.15f;
        return p;
    }

    private static boolean known(List<float[]> corners, float[] v, int i) {
        for (float[] c : corners) {
            float x = c[0] - v[i], y = c[1] - v[i + 1], z = c[2] - v[i + 2];
            if (x * x + y * y + z * z < 1.0e-7f) return true;
        }
        return false;
    }

    /** Junta las cajas que van pegadas (sombrero con cabeza, manga con brazo) y separa cabeza, torso y extremidades. */
    private static void classify(List<Part> parts, float bodyYaw) {
        int n = parts.size();
        List<Part> told = new ArrayList<>();
        for (Part p : parts) if (p.sure) told.add(p);
        // cascos, capas de ropa y lana: vienen de otro modelo, pero envuelven a la cabeza
        for (Part p : parts) {
            if (p.sure) continue;
            for (Part h : told) if (h.holds(p, 0.05f) > 0.98f || p.area < h.area * 2.2f && p.holds(h, 0.05f) > 0.98f) p.sure = true;
        }
        int[] root = new int[n];
        for (int i = 0; i < n; i++) root[i] = i;
        for (int i = 0; i < n; i++) {
            Part a = parts.get(i);
            for (int j = i + 1; j < n; j++) {
                Part b = parts.get(j);
                if (a.sure != b.sure) continue;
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
        int head = -1, torso = -1;
        for (int i = 0; i < n; i++) {
            Part p = parts.get(i);
            p.group = find(root, i);
            if (!p.sure) continue;
            if (head < 0) head = p.group;
            p.group = head;
        }
        float[] mass = new float[n];
        for (Part p : parts) if (!p.shell) mass[p.group] += p.volume;
        if (head < 0) head = guess(parts, mass, bodyYaw);
        for (int g = 0; g < n; g++) if (g != head && mass[g] > 0 && (torso < 0 || mass[g] > mass[torso])) torso = g;
        if (told.isEmpty() && head >= 0) gather(parts, mass, head, torso);
        for (Part p : parts) {
            p.kind = p.group == head ? Part.HEAD : p.group == torso ? Part.TORSO : Part.LIMB;
            // el ala de un sombrero va con el sombrero, no es un pedazo aparte
            if (p.flat && p.kind == Part.HEAD) p.shell = true;
        }
    }

    /** El modelo no dice cuál es la cabeza: es lo que está más arriba y más adelante, sin contar lo que casi no tiene cuerpo. */
    private static int guess(List<Part> parts, float[] mass, float bodyYaw) {
        int n = mass.length, head = -1;
        double yaw = Math.toRadians(bodyYaw);
        float fx = (float) -Math.sin(yaw), fz = (float) Math.cos(yaw), total = 0, best = -Float.MAX_VALUE;
        float[] at = new float[n];
        for (Part p : parts) {
            if (p.shell) continue;
            at[p.group] += (p.cy + 0.6f * (p.cx * fx + p.cz * fz)) * p.volume;
            total += p.volume;
        }
        for (int g = 0; g < n; g++) {
            if (mass[g] <= 0 || mass[g] < total * 0.02f || at[g] / mass[g] <= best) continue;
            best = at[g] / mass[g];
            head = g;
        }
        // si eso va montado en algo más grande (hocico, pico, sombrero), la cabeza es lo que lo carga
        for (int round = 0; round < 3 && head >= 0; round++) {
            int under = -1;
            for (Part h : parts) {
                if (h.shell || h.group == head || mass[h.group] < mass[head] * 0.9f) continue;
                for (Part p : parts) if (p.group == head && !p.shell && h.holds(p, 0.09f) >= 0.4f) under = h.group;
            }
            if (under < 0) break;
            join(parts, mass, head, under);
            head = under;
        }
        return head;
    }

    /** Orejas, cuernos, picos y alas de sombrero se van con la cabeza. */
    private static void gather(List<Part> parts, float[] mass, int head, int torso) {
        for (Part p : parts) {
            if (p.group == head || p.group == torso) continue;
            for (Part h : parts) {
                if (h.group != head || h.shell) continue;
                boolean stuck = mass[p.group] < mass[head] * 0.5f && p.cy > h.min[1] - 0.03f && h.holds(p, 0.09f) >= 0.4f;
                if (!stuck && !h.contains(p.cx, p.cy, p.cz, 0.05f)) continue;
                join(parts, mass, p.group, head);
                break;
            }
        }
    }

    private static void join(List<Part> parts, float[] mass, int from, int to) {
        for (Part o : parts) if (o.group == from) o.group = to;
        mass[to] += mass[from];
        mass[from] = 0;
    }

    private static int find(int[] root, int i) {
        while (root[i] != i) i = root[i] = root[root[i]];
        return i;
    }
}
