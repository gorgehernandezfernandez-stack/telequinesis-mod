package com.telequinesis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.anim.M3;
import com.telequinesis.anim.Pose;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Cuerpo del jugador con codos y rodillas, pintado con su propia skin. */
public final class Rig {
    static final double S = 0.9375 / 16;
    private static final double EYE = 1.62 / S;

    /** Donde esta parado el cuerpo. En primera persona todo gira alrededor del ojo. */
    public static final class Place {
        final double[] pos;
        final double[][] rot;
        final double pivotY;
        private Place(double[] pos, double[][] rot, double pivotY) { this.pos = pos; this.rot = rot; this.pivotY = pivotY; }
        public static Place feet(double[] pos, float yaw) { return new Place(pos, M3.ry(-Math.toRadians(yaw)), 0); }
        public static Place eye(double[] eye, float yaw, float pitch) {
            return new Place(eye, M3.times(M3.ry(-Math.toRadians(yaw)), M3.rx(Math.toRadians(pitch))), EYE);
        }
        double[] at(double[] p) { return M3.add(pos, M3.apply(rot, M3.mul(M3.v(p[0], p[1] - pivotY, p[2]), S))); }
    }

    public double[] rightHand, leftHand, chest;

    private PoseStack.Pose stack;
    private VertexConsumer out;
    private int light;
    private boolean hurt;
    private Place place;

    /** out = null calcula solo las posiciones de las manos, sin dibujar. */
    public static Rig build(Pose p, Place place, boolean slim, boolean armsOnly, PoseStack.Pose stack, VertexConsumer out, int light, boolean hurt) {
        Rig r = new Rig();
        r.stack = stack; r.out = out; r.light = light; r.hurt = hurt; r.place = place;
        r.run(p, slim, armsOnly);
        return r;
    }

    private void run(Pose p, boolean slim, boolean armsOnly) {
        double hip = Math.max(reach(p.d[Pose.RT], p.d[Pose.RS]), reach(p.d[Pose.LT], p.d[Pose.LS]));
        double[] pelvis = M3.v(0, hip, 0);
        double[][] torso = M3.times(M3.ry(p.r[0]), M3.times(M3.rx(p.r[1]), M3.rz(p.r[2])));
        double[][] head = M3.times(M3.ry(p.r[3]), M3.rx(p.r[4]));
        if (!armsOnly) {
            part(torso, M3.add(pelvis, M3.apply(torso, M3.v(0, 6, 0))), 8, 12, 4, 16, 16, 16, 32, 0, 12, 0.25, 12);
            double[] neck = M3.add(pelvis, M3.apply(torso, M3.v(0, 12, 0)));
            part(head, M3.add(neck, M3.apply(head, M3.v(0, 4, 0))), 8, 8, 8, 0, 0, 32, 0, 0, 8, 0.5, 8);
            double[][] hips = M3.ry(p.r[0] * 0.35);
            limb(M3.add(pelvis, M3.apply(hips, M3.v(-1.98, 0, 0))), p.d[Pose.RT], p.d[Pose.RS], 4, 0, 0, 16, 0, 32);
            limb(M3.add(pelvis, M3.apply(hips, M3.v(1.98, 0, 0))), p.d[Pose.LT], p.d[Pose.LS], 4, 0, 16, 48, 0, 48);
        }
        int w = slim ? 3 : 4;
        double x = 4 + w / 2.0;
        rightHand = limb(M3.add(pelvis, M3.apply(torso, M3.v(-x, 10, 0))), p.d[Pose.RU], p.d[Pose.RL], w, 2, 40, 16, 40, 32);
        leftHand = limb(M3.add(pelvis, M3.apply(torso, M3.v(x, 10, 0))), p.d[Pose.LU], p.d[Pose.LL], w, 2, 32, 48, 48, 48);
        chest = place.at(M3.add(pelvis, M3.apply(torso, M3.v(0, 7, 2.5))));
    }
    private static double reach(double[] a, double[] b) { return -(a[1] + b[1]) * 6; }

    /** Un brazo o pierna en dos mitades. Regresa la punta en coordenadas finales. */
    private double[] limb(double[] joint, double[] up, double[] low, int w, double off, int u, int v, int u2, int v2) {
        double[][] a = M3.arc(M3.DOWN, up), b = M3.times(M3.arc(up, low), a);
        double[] bend = M3.add(joint, M3.mul(up, 6 - off));
        part(a, M3.add(joint, M3.mul(up, 3 - off)), w, 6, 4, u, v, u2, v2, 0, 6, 0.25, 12);
        double[][] half = M3.times(M3.arc(up, M3.norm(M3.add(up, low))), a);
        part(half, bend, w * 0.98, 3, 3.92, u, v, u2, v2, 4.5, 7.5, 0.24, 12);
        part(b, M3.add(bend, M3.mul(low, 3)), w, 6, 4, u, v, u2, v2, 6, 12, 0.25, 12);
        return place.at(M3.add(bend, M3.mul(low, 6)));
    }

    /** Caja base + segunda capa de la skin. row0..row1 = que renglones de la textura usa. */
    private void part(double[][] m, double[] c, double w, double h, double d, int u, int v, int u2, int v2, double row0, double row1, double inflate, int full) {
        if (out == null) return;
        cube(m, c, w, h, d, u, v, row0, row1, 0, full);
        cube(m, c, w, h, d, u2, v2, row0, row1, inflate, full);
    }
    private void cube(double[][] m, double[] c, double w, double h, double d, int u, int v, double r0, double r1, double inf, int full) {
        double x = w / 2 + inf, y = h / 2 + inf, z = d / 2 + inf;
        double tw = Math.rint(w), td = Math.rint(d), top = v + td + r0, bot = v + td + r1;
        face(m, c, M3.v(-x, y, z), M3.v(x, y, z), M3.v(x, -y, z), M3.v(-x, -y, z), M3.v(0, 0, 1), u + td, top, u + td + tw, bot);
        face(m, c, M3.v(x, y, -z), M3.v(-x, y, -z), M3.v(-x, -y, -z), M3.v(x, -y, -z), M3.v(0, 0, -1), u + 2 * td + tw, top, u + 2 * td + 2 * tw, bot);
        face(m, c, M3.v(-x, y, -z), M3.v(-x, y, z), M3.v(-x, -y, z), M3.v(-x, -y, -z), M3.v(-1, 0, 0), u, top, u + td, bot);
        face(m, c, M3.v(x, y, z), M3.v(x, y, -z), M3.v(x, -y, -z), M3.v(x, -y, z), M3.v(1, 0, 0), u + td + tw, top, u + 2 * td + tw, bot);
        boolean realTop = r0 <= 0, realBot = r1 >= full;
        double cu = u + td;
        if (realTop) face(m, c, M3.v(-x, y, -z), M3.v(x, y, -z), M3.v(x, y, z), M3.v(-x, y, z), M3.v(0, 1, 0), cu, v, cu + tw, v + td);
        else if (inf == 0) face(m, c, M3.v(-x, y, -z), M3.v(x, y, -z), M3.v(x, y, z), M3.v(-x, y, z), M3.v(0, 1, 0), cu, top, cu + tw, top + 1);
        if (realBot) face(m, c, M3.v(-x, -y, z), M3.v(x, -y, z), M3.v(x, -y, -z), M3.v(-x, -y, -z), M3.v(0, -1, 0), cu + tw, v + td, cu + 2 * tw, v);
        else if (inf == 0) face(m, c, M3.v(-x, -y, z), M3.v(x, -y, z), M3.v(x, -y, -z), M3.v(-x, -y, -z), M3.v(0, -1, 0), cu, bot - 1, cu + tw, bot);
    }
    private void face(double[][] m, double[] c, double[] a, double[] b, double[] e, double[] f, double[] n, double u0, double v0, double u1, double v1) {
        double[] nn = M3.apply(place.rot, M3.apply(m, n));
        vert(m, c, a, nn, u0, v0); vert(m, c, b, nn, u1, v0); vert(m, c, e, nn, u1, v1); vert(m, c, f, nn, u0, v1);
    }
    private void vert(double[][] m, double[] c, double[] q, double[] n, double u, double v) {
        double[] p = place.at(M3.add(c, M3.apply(m, q)));
        Matrix4f mat = stack.pose();
        Matrix3f nor = stack.normal();
        out.vertex(mat, (float) p[0], (float) p[1], (float) p[2]).color(255, 255, 255, 255).uv((float) (u / 64), (float) (v / 64))
                .overlayCoords(OverlayTexture.pack(0, hurt ? 3 : 10)).uv2(light).normal(nor, (float) n[0], (float) n[1], (float) n[2]).endVertex();
    }
}
