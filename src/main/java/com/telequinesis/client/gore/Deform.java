package com.telequinesis.client.gore;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Lo que se le ve al cuerpo mientras dura el esfuerzo: se abre, se hincha o se arruga. */
final class Deform {
    private Deform() {}

    interface Move {
        /** Cambia el punto {@code p} en su lugar. */
        void apply(float[] p);
    }

    static float smooth(float t) {
        t = t < 0 ? 0 : t > 1 ? 1 : t;
        return t * t * (3 - 2 * t);
    }

    /** Avance a jalones, igual que los brazos de quien lo hace. */
    static float pulls(float u, int n) {
        u = u < 0 ? 0 : u > 1 ? 1 : u;
        if (u >= 1) return 1;
        float x = u * n, i = (float) Math.floor(x), q = x - i;
        float step = q < 0.45f ? smooth(q / 0.45f) : 1f - 0.12f * smooth((q - 0.45f) / 0.55f);
        return Math.min(1f, (i + step) / n);
    }

    static Part move(Part p, Move m, int tint) {
        List<Poly> out = new ArrayList<>(p.faces.size());
        float[] q = new float[3];
        for (Poly f : p.faces) {
            float[] v = f.v.clone();
            for (int i = 0; i < v.length; i += 5) {
                q[0] = v[i];
                q[1] = v[i + 1];
                q[2] = v[i + 2];
                m.apply(q);
                v[i] = q[0];
                v[i + 1] = q[1];
                v[i + 2] = q[2];
            }
            // la normal se vuelve a sacar de la cara ya movida, del mismo lado que antes
            float[] n = normal(v);
            if (n == null) n = new float[]{f.nx, f.ny, f.nz};
            float[] o = normal(f.v);
            if (o != null && o[0] * f.nx + o[1] * f.ny + o[2] * f.nz < 0) {
                n[0] = -n[0];
                n[1] = -n[1];
                n[2] = -n[2];
            }
            out.add(f.with(v, n[0], n[1], n[2], tint == 0xFFFFFF ? f.rgb : mul(f.rgb, tint)));
        }
        return new Part(out, p);
    }

    static int mul(int a, int b) {
        return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
    }

    private static float[] normal(float[] v) {
        float ax = v[5] - v[0], ay = v[6] - v[1], az = v[7] - v[2];
        for (int i = 10; i < v.length; i += 5) {
            float bx = v[i] - v[0], by = v[i + 1] - v[1], bz = v[i + 2] - v[2];
            float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
            float l = (float) Math.sqrt(x * x + y * y + z * z);
            if (l > 1.0e-7f) return new float[]{x / l, y / l, z / l};
        }
        return null;
    }

    /** Medidas del conjunto: centro en x y z, y abajo/arriba. */
    static float[] bounds(List<Part> parts) {
        float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
        for (Part p : parts) {
            if (p.shell) continue;
            for (int k = 0; k < 3; k++) {
                b[k] = Math.min(b[k], p.min[k]);
                b[k + 3] = Math.max(b[k + 3], p.max[k]);
            }
        }
        return b;
    }

    // ------------------------------------------------------------------ abrirlo

    /** Qué tan abierto va: 0 hasta que la piel cede, 1 justo antes de reventar. */
    static float opening(float p) {
        return pulls((p - 0.26f) / 0.74f, 3);
    }

    /** Todo lo necesario para poner las dos mitades en su sitio. */
    static final class Split {
        final float cx, cy, cz, rx, rz, fx, fz, angle, gap;

        Split(float[] b, Vec3 right, float p) {
            cx = (b[0] + b[3]) / 2;
            cz = (b[2] + b[5]) / 2;
            float h = b[4] - b[1], g = opening(p);
            cy = b[1] + h * 0.10f;
            rx = (float) right.x;
            rz = (float) right.z;
            // eje de giro: horizontal, perpendicular a "derecha"; lleva lo de arriba hacia la derecha
            fx = rz;
            fz = -rx;
            float w = Math.max(b[3] - b[0], b[5] - b[2]);
            // a los chaparros y anchos se les separa más y se les gira menos
            float slim = Math.min(1f, h / Math.max(0.2f, w) * 0.75f);
            angle = (float) Math.toRadians(17 + 21 * slim) * g;
            gap = g * (0.05f + 0.22f * (1f - slim) * w);
        }

        /** {@code side}: +1 mitad derecha, -1 mitad izquierda. */
        void apply(float[] q, float side) {
            float a = angle * side, c = (float) Math.cos(a), s = (float) Math.sin(a);
            float x = q[0] - cx, y = q[1] - cy, z = q[2] - cz;
            float dot = (x * fx + z * fz) * (1 - c);
            // rotación alrededor de (fx, 0, fz)
            float kx = -fz * y, ky = fz * x - fx * z, kz = fx * y;
            q[0] = cx + x * c + kx * s + fx * dot + rx * gap * side;
            q[1] = cy + y * c + ky * s;
            q[2] = cz + z * c + kz * s + fz * dot + rz * gap * side;
        }
    }

    /** @param sides sale +1 o -1 por cada parte devuelta */
    static List<Part> tear(List<Part> parts, Vec3 right, float p, float time, long seed, int row, List<Integer> sides) {
        float[] b = bounds(parts);
        float cx = (b[0] + b[3]) / 2, cz = (b[2] + b[5]) / 2, h = b[4] - b[1];
        float rx = (float) right.x, rz = (float) right.z;
        // primero se estira como si fuera a ceder
        float s = 1f + 0.20f * smooth(p / 0.26f) * (1f - 0.5f * smooth((p - 0.26f) / 0.3f));
        float j = 0.012f + 0.030f * p;
        float jx = (float) Math.sin(time * 5.1) * j, jy = (float) Math.sin(time * 6.7 + 1) * j, jz = (float) Math.cos(time * 5.9) * j;
        List<Part> soft = new ArrayList<>();
        for (Part q : parts) {
            soft.add(move(q, v -> {
                float d = (v[0] - cx) * rx + (v[2] - cz) * rz;
                v[0] += rx * d * (s - 1) + jx;
                v[1] += jy;
                v[2] += rz * d * (s - 1) + jz;
            }, 0xFFFFFF));
        }
        List<Part> out = new ArrayList<>();
        if (opening(p) <= 0.001f) {
            for (Part q : soft) {
                out.add(q);
                sides.add(q.cx * rx + q.cz * rz >= cx * rx + cz * rz ? 1 : -1);
            }
            return out;
        }
        // la rotura no es derecha: cada tramo del cuerpo cede por un lugar distinto
        Random r = new Random(seed);
        int bands = Math.max(3, Math.min(7, Math.round(h * 3.2f)));
        Split split = new Split(b, right, p);
        List<Part> rest = soft;
        float d0 = cx * rx + cz * rz;
        for (int i = 0; i < bands; i++) {
            List<Part> slab = new ArrayList<>(), above = new ArrayList<>();
            if (i < bands - 1) Slicer.cut(rest, 0, 1, 0, b[1] + h * (i + 1) / bands + (r.nextFloat() - 0.5f) * h * 0.05f, -1, above, slab);
            else slab = rest;
            rest = above;
            List<Part> right1 = new ArrayList<>(), left1 = new ArrayList<>();
            float off = ((i & 1) == 0 ? 1 : -1) * (0.02f + r.nextFloat() * 0.055f);
            Slicer.cut(slab, rx, 0, rz, d0 + off, row, right1, left1);
            for (Part q : right1) {
                out.add(move(q, v -> split.apply(v, 1), 0xFFFFFF));
                sides.add(1);
            }
            for (Part q : left1) {
                out.add(move(q, v -> split.apply(v, -1), 0xFFFFFF));
                sides.add(-1);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ cabeza

    static List<Part> swell(List<Part> parts, float p, float time) {
        float q = smooth((p - 0.10f) / 0.90f);
        q *= q;
        float cx = 0, cy = 0, cz = 0, a = 0;
        for (Part s : parts) {
            if (s.kind != Part.HEAD || s.shell) continue;
            cx += s.cx * s.area;
            cy += s.cy * s.area;
            cz += s.cz * s.area;
            a += s.area;
        }
        if (a <= 0) return parts;
        float x = cx / a, y = cy / a, z = cz / a;
        float k = 0.62f * q + (float) Math.sin(time * 2.4) * 0.05f * p;
        float jx = (float) Math.sin(time * 7.3) * 0.035f * p, jz = (float) Math.cos(time * 8.1) * 0.035f * p;
        int g = (int) (255 * (1 - 0.55f * q)), tint = 0xFF0000 | g << 8 | g;
        List<Part> out = new ArrayList<>();
        for (Part s : parts) {
            if (s.kind != Part.HEAD) {
                out.add(s);
                continue;
            }
            out.add(move(s, v -> {
                // se hincha disparejo
                float w = 1 + k * (0.75f + 0.5f * (float) Math.sin(v[0] * 31 + v[1] * 17 + v[2] * 23));
                v[0] = x + (v[0] - x) * w + jx;
                v[1] = y + (v[1] - y) * w + 0.04f * k;
                v[2] = z + (v[2] - z) * w + jz;
            }, tint));
        }
        return out;
    }

    // ------------------------------------------------------------------ triturar

    /** @param size de qué tamaño queda la bola, en bloques */
    static List<Part> crumple(List<Part> parts, float p, float time, long seed, int flesh, float size) {
        float[] b = bounds(parts);
        float cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
        float g = pulls(p, 4);
        float big = Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2]));
        float end = Math.min(0.6f, size / Math.max(0.3f, big));
        float sy = lerp(1, end, smooth(g * 1.25f)), sx = lerp(1, end * 1.5f, smooth(g * 1.1f)), sz = lerp(1, end * 1.5f, smooth((g - 0.1f) * 1.2f));
        float n = 0.16f * g * big, turn = g * 2.6f, c = (float) Math.cos(turn), s = (float) Math.sin(turn);
        float j = 0.03f * p, jx = (float) Math.sin(time * 6.1) * j, jy = (float) Math.sin(time * 7.7) * j;
        int tint = com.telequinesis.fx.Palette.mix(0xFFFFFF, com.telequinesis.fx.Palette.mix(flesh, 0xFFFFFF, 0.22f), g * 0.92f);
        float k = (seed & 1023) * 0.1f;
        List<Part> out = new ArrayList<>();
        for (Part q : parts) {
            out.add(move(q, v -> {
                float x = (v[0] - cx) * sx, y = (v[1] - cy) * sy, z = (v[2] - cz) * sz;
                // arrugas: cada esquina se mete distinto
                x += n * (float) Math.sin(v[1] * 9 + v[2] * 7 + k) * 0.5f;
                y += n * (float) Math.sin(v[0] * 11 + v[2] * 5 + k * 1.7f) * 0.35f;
                z += n * (float) Math.sin(v[1] * 8 + v[0] * 9 + k * 2.3f) * 0.5f;
                v[0] = cx + x * c - z * s + jx;
                v[1] = cy + y + jy;
                v[2] = cz + x * s + z * c;
            }, tint));
        }
        return out;
    }

    // ------------------------------------------------------------------ gólem

    /** Se le van levantando las caras, cada una por su lado, como lámina que se despega. */
    static List<Part> bristle(List<Part> parts, float p, float time, long seed) {
        float g = pulls(p, 4), j = 0.02f + 0.05f * p;
        Random r = new Random(seed);
        List<Part> out = new ArrayList<>();
        for (Part q : parts) {
            List<Poly> f = new ArrayList<>(q.faces.size());
            for (Poly o : q.faces) {
                float k = g * g * (0.06f + 0.46f * r.nextFloat()), s = r.nextFloat() * 6.28f;
                float dx = o.nx * k + (float) Math.sin(time * 5.3 + s) * j * 0.5f, dy = o.ny * k + (float) Math.sin(time * 6.1 + s * 2) * j * 0.5f + 0.10f * k, dz = o.nz * k + (float) Math.cos(time * 5.7 + s) * j * 0.5f;
                float[] v = o.v.clone();
                for (int i = 0; i < v.length; i += 5) {
                    v[i] += dx;
                    v[i + 1] += dy;
                    v[i + 2] += dz;
                }
                f.add(o.with(v, o.nx, o.ny, o.nz, o.rgb));
            }
            out.add(new Part(f, q));
        }
        return out;
    }

    /** Cabeza, brazos y piernas se van separando del torso a jalones. */
    static List<Part> apart(List<Part> parts, float p, float time) {
        float[] b = bounds(parts);
        float cx = (b[0] + b[3]) / 2, cy = b[1] + (b[4] - b[1]) * 0.60f, cz = (b[2] + b[5]) / 2, big = b[4] - b[1];
        float g = pulls(p, 5), gap = 0.26f * big * g, j = 0.010f + 0.030f * p;
        java.util.Map<Integer, float[]> mid = new java.util.HashMap<>();
        for (Part q : parts) {
            if (q.shell) continue;
            float[] m = mid.computeIfAbsent(q.group, k -> new float[4]);
            m[0] += q.cx * q.area;
            m[1] += q.cy * q.area;
            m[2] += q.cz * q.area;
            m[3] += q.area;
        }
        List<Part> out = new ArrayList<>();
        for (Part q : parts) {
            float[] m = mid.get(q.group);
            if (q.kind == Part.TORSO || m == null || m[3] <= 0) {
                out.add(q);
                continue;
            }
            float x = m[0] / m[3] - cx, y = m[1] / m[3] - cy, z = m[2] / m[3] - cz, l = Math.max(0.05f, (float) Math.sqrt(x * x + y * y + z * z)), s = q.group * 1.7f;
            float dx = x / l * gap + (float) Math.sin(time * 6.3 + s) * j, dy = y / l * gap + (float) Math.sin(time * 7.1 + s) * j, dz = z / l * gap + (float) Math.cos(time * 5.9 + s) * j;
            out.add(move(q, v -> {
                v[0] += dx;
                v[1] += dy;
                v[2] += dz;
            }, 0xFFFFFF));
        }
        return out;
    }

    // ------------------------------------------------------------------ corazón

    /** El pecho jala hacia el que se lo arranca. */
    static List<Part> chest(List<Part> parts, Vec3 toOwner, float p, float time, int row) {
        float[] b = bounds(parts);
        float cx = (b[0] + b[3]) / 2, cz = (b[2] + b[5]) / 2, h = b[4] - b[1], low = b[1];
        float a = smooth(p * 1.4f), lean = 0.30f * a * h;
        float dx = (float) toOwner.x, dz = (float) toOwner.z, j = 0.02f * p;
        float jx = (float) Math.sin(time * 6.3) * j, jz = (float) Math.cos(time * 7.1) * j;
        List<Part> out = new ArrayList<>();
        for (Part q : parts) {
            out.add(move(q, v -> {
                float t = (v[1] - low) / Math.max(0.1f, h);
                // se arquea: el pecho adelante, la cabeza atrás
                float w = (float) Math.sin(Math.min(1.2f, t * 1.35f) * Math.PI * 0.62f) - 0.75f * t * t;
                v[0] += dx * lean * w + jx;
                v[2] += dz * lean * w + jz;
            }, 0xFFFFFF));
        }
        float g = smooth((p - 0.35f) / 0.65f);
        if (g > 0) {
            Vec3 c = wound(parts, toOwner);
            float o = lean * 0.55f + 0.05f * g, x = (float) c.x + dx * o + jx, z = (float) c.z + dz * o + jz;
            // la piel se abre alrededor y el bulto empuja hacia afuera
            out.add(Slicer.plate(x, (float) c.y, z, dx, dz, 0.05f + 0.07f * g, 0.06f + 0.08f * g, 0.018f, Part.INNER, row, 0x8A7070));
            out.add(Slicer.plate(x + dx * 0.05f * g, (float) c.y, z + dz * 0.05f * g, dx, dz, 0.025f + 0.045f * g, 0.03f + 0.05f * g, 0.02f + 0.06f * g, Part.INNER, row, 0xFFFFFF));
        }
        return out;
    }

    /** Punto del pecho del lado del atacante, relativo a los pies. */
    static Vec3 wound(List<Part> parts, Vec3 toOwner) {
        Part t = null;
        for (Part q : parts) if (!q.shell && (q.kind == Part.TORSO || t == null) && (t == null || t.kind != Part.TORSO || q.area > t.area)) t = q;
        if (t == null) return Vec3.ZERO;
        double r = Math.abs(toOwner.x) * (t.max[0] - t.min[0]) / 2 + Math.abs(toOwner.z) * (t.max[2] - t.min[2]) / 2;
        return new Vec3((t.min[0] + t.max[0]) / 2 + toOwner.x * r, t.min[1] + (t.max[1] - t.min[1]) * 0.66, (t.min[2] + t.max[2]) / 2 + toOwner.z * r);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
