package com.telequinesis.client.gore;

import java.util.List;

/** Una caja del modelo (o lo que quede de ella después de cortarla). */
final class Part {
    static final int LIMB = 0, TORSO = 1, HEAD = 2, INNER = 3;

    final List<Poly> faces;
    /** Capa hueca encima de otra caja (sombrero, ropa, armadura): al cortarla no lleva carne. */
    boolean shell;
    /** Lámina (ala, aleta, ala de sombrero): al cortarla no se ve carne. */
    boolean flat;
    /** El propio modelo dice que es de la cabeza. */
    boolean sure;
    int group;
    int kind;
    float cx, cy, cz, area;
    /** Volumen aproximado: las cosas planas (alas, bigotes, alas de sombrero) casi no cuentan. */
    float volume;
    final float[] min = new float[3], max = new float[3];

    Part(List<Poly> faces) {
        this.faces = faces;
        measure();
    }

    Part(List<Poly> faces, Part like) {
        this(faces);
        shell = like.shell;
        flat = like.flat;
        sure = like.sure;
        group = like.group;
        kind = like.kind;
    }

    void measure() {
        for (int k = 0; k < 3; k++) {
            min[k] = Float.MAX_VALUE;
            max[k] = -Float.MAX_VALUE;
        }
        double sx = 0, sy = 0, sz = 0;
        int n = 0;
        area = 0;
        for (Poly p : faces) {
            for (int i = 0; i < p.v.length; i += 5) {
                sx += p.v[i];
                sy += p.v[i + 1];
                sz += p.v[i + 2];
                n++;
                for (int k = 0; k < 3; k++) {
                    min[k] = Math.min(min[k], p.v[i + k]);
                    max[k] = Math.max(max[k], p.v[i + k]);
                }
            }
            area += p.area();
        }
        if (n == 0) return;
        cx = (float) (sx / n);
        cy = (float) (sy / n);
        cz = (float) (sz / n);
        volume = 0;
        for (Poly p : faces) volume += Math.abs((p.v[0] - cx) * p.nx + (p.v[1] - cy) * p.ny + (p.v[2] - cz) * p.nz) * p.area() / 3f;
    }

    /** Qué fracción de las esquinas de la otra caja queda dentro de esta. */
    float holds(Part o, float margin) {
        int in = 0, n = 0;
        for (Poly p : o.faces) {
            for (int i = 0; i < p.v.length; i += 5) {
                n++;
                if (contains(p.v[i], p.v[i + 1], p.v[i + 2], margin)) in++;
            }
        }
        return n == 0 ? 0f : in / (float) n;
    }

    /** ¿Ese punto está dentro de la caja, con un margen? */
    boolean contains(float x, float y, float z, float margin) {
        for (Poly p : faces) {
            float s = (cx - p.v[0]) * p.nx + (cy - p.v[1]) * p.ny + (cz - p.v[2]) * p.nz;
            float d = (x - p.v[0]) * p.nx + (y - p.v[1]) * p.ny + (z - p.v[2]) * p.nz;
            // la normal puede venir volteada: "afuera" es el lado contrario al centro
            if ((s <= 0 ? d : -d) > margin) return false;
        }
        return true;
    }
}
