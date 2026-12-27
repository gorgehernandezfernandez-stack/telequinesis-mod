package com.telequinesis.client.gore;

/** Polígono convexo con textura. Cinco números por vértice: x, y, z, u, v. */
final class Poly {
    /** Con qué se dibuja (un RenderType); null = interior, con la textura de carne. */
    final Object type;
    final float[] v;
    final float nx, ny, nz;
    final int rgb;

    Poly(Object type, float[] v, float nx, float ny, float nz, int rgb) {
        this.type = type;
        this.v = v;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.rgb = rgb;
    }

    int count() {
        return v.length / 5;
    }

    float area() {
        float s = 0;
        for (int i = 2; i < count(); i++) {
            int a = (i - 1) * 5, b = i * 5;
            float ax = v[a] - v[0], ay = v[a + 1] - v[1], az = v[a + 2] - v[2];
            float bx = v[b] - v[0], by = v[b + 1] - v[1], bz = v[b + 2] - v[2];
            float cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
            s += (float) Math.sqrt(cx * cx + cy * cy + cz * cz) * 0.5f;
        }
        return s;
    }

    Poly with(float[] nv, float x, float y, float z, int color) {
        return new Poly(type, nv, x, y, z, color);
    }
}
