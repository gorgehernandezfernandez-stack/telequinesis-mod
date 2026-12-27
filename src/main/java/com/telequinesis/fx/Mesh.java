package com.telequinesis.fx;

import java.util.Arrays;

/** Pieza rígida ya calculada: para dibujarla solo se gira y se mueve, sin crear nada en cada cuadro. */
public final class Mesh {
    /** x y z u v de cada esquina, cuatro esquinas por cara. */
    final float[] v;
    /** Normal y centro de cada cara. */
    final float[] n;
    /** Qué textura lleva cada cara. */
    final byte[] sheet;
    final int faces;
    /** Sin huecos: las caras que miran para el otro lado no se dibujan. */
    final boolean closed;

    private Mesh(Maker m, boolean closed) {
        faces = m.faces;
        v = Arrays.copyOf(m.v, faces * 20);
        n = Arrays.copyOf(m.n, faces * 6);
        sheet = Arrays.copyOf(m.sheet, faces);
        this.closed = closed;
    }

    public int faces() {
        return faces;
    }

    public static final class Maker {
        private float[] v = new float[20 * 64], n = new float[6 * 64];
        private byte[] sheet = new byte[64];
        private int faces;

        /**
         * @param in   un punto de adentro, para saber hacia dónde mira la cara
         * @param u0   la textura va de (u0, v0) en {@code a} a (u1, v1) en {@code c}
         */
        public Maker quad(double[] a, double[] b, double[] c, double[] d, double[] in, int tex, double u0, double v0, double u1, double v1) {
            double px = c[0] - a[0], py = c[1] - a[1], pz = c[2] - a[2], qx = d[0] - b[0], qy = d[1] - b[1], qz = d[2] - b[2];
            double nx = py * qz - pz * qy, ny = pz * qx - px * qz, nz = px * qy - py * qx, l = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1.0e-9) return this;
            if (faces == sheet.length) {
                v = Arrays.copyOf(v, v.length * 2);
                n = Arrays.copyOf(n, n.length * 2);
                sheet = Arrays.copyOf(sheet, sheet.length * 2);
            }
            double cx = (a[0] + b[0] + c[0] + d[0]) / 4, cy = (a[1] + b[1] + c[1] + d[1]) / 4, cz = (a[2] + b[2] + c[2] + d[2]) / 4;
            if (nx * (cx - in[0]) + ny * (cy - in[1]) + nz * (cz - in[2]) < 0) l = -l;
            put(0, a, u0, v0);
            put(1, b, u1, v0);
            put(2, c, u1, v1);
            put(3, d, u0, v1);
            int i = faces * 6;
            n[i] = (float) (nx / l);
            n[i + 1] = (float) (ny / l);
            n[i + 2] = (float) (nz / l);
            n[i + 3] = (float) cx;
            n[i + 4] = (float) cy;
            n[i + 5] = (float) cz;
            sheet[faces++] = (byte) tex;
            return this;
        }

        private void put(int k, double[] p, double s, double t) {
            int i = faces * 20 + k * 5;
            v[i] = (float) p[0];
            v[i + 1] = (float) p[1];
            v[i + 2] = (float) p[2];
            v[i + 3] = (float) s;
            v[i + 4] = (float) t;
        }

        /** Agrega otra pieza ya hecha, movida y girada. */
        public Maker add(Mesh m, double[] o, double[] x, double[] y, double[] z) {
            double[][] q = new double[4][];
            for (int f = 0; f < m.faces; f++) {
                for (int k = 0; k < 4; k++) q[k] = at(m.v, f * 20 + k * 5, o, x, y, z);
                double[] c = at(m.n, f * 6 + 3, o, x, y, z), w = {m.n[f * 6], m.n[f * 6 + 1], m.n[f * 6 + 2]};
                double[] in = {c[0] - w[0] * x[0] - w[1] * y[0] - w[2] * z[0], c[1] - w[0] * x[1] - w[1] * y[1] - w[2] * z[1], c[2] - w[0] * x[2] - w[1] * y[2] - w[2] * z[2]};
                quad(q[0], q[1], q[2], q[3], in, m.sheet[f], m.v[f * 20 + 3], m.v[f * 20 + 4], m.v[f * 20 + 13], m.v[f * 20 + 14]);
            }
            return this;
        }

        private static double[] at(float[] p, int i, double[] o, double[] x, double[] y, double[] z) {
            return new double[]{o[0] + p[i] * x[0] + p[i + 1] * y[0] + p[i + 2] * z[0], o[1] + p[i] * x[1] + p[i + 1] * y[1] + p[i + 2] * z[1], o[2] + p[i] * x[2] + p[i + 1] * y[2] + p[i + 2] * z[2]};
        }

        public Mesh done(boolean closed) {
            return new Mesh(this, closed);
        }
    }
}
