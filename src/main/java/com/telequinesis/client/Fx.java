package com.telequinesis.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.telequinesis.anim.M3;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Energia, cubitos de sangre/tierra y la cupula de la onda. Todo se dibuja en pocas llamadas para no dar lag. */
public final class Fx {
    static final int MAX = 1200;
    static final Random RND = new Random();

    /** Particula cubica. */
    static final class Bit {
        double x, y, z, px, py, pz, vx, vy, vz, size, gravity = 0.04, spin = RND.nextDouble() * 6;
        int age, life;
        float r, g, b, light = 1;
        boolean glow, rest, flat;
    }
    static final List<Bit> BITS = new ArrayList<>();

    private Fx() {}

    static double rr(double a, double b) { return a + (b - a) * RND.nextDouble(); }

    static Bit add(double x, double y, double z, double vx, double vy, double vz, double size, int life, float r, float g, float b) {
        Bit p = new Bit();
        p.x = p.px = x; p.y = p.py = y; p.z = p.pz = z;
        p.vx = vx; p.vy = vy; p.vz = vz; p.size = size; p.life = life; p.r = r; p.g = g; p.b = b;
        if (BITS.size() >= MAX) BITS.remove(0);
        BITS.add(p);
        return p;
    }
    static void spark(double[] p, int n, double speed) {
        for (int i = 0; i < n; i++) {
            Bit b = add(p[0] + rr(-.1, .1), p[1] + rr(-.1, .1), p[2] + rr(-.1, .1), rr(-speed, speed), rr(-speed, speed) + .02, rr(-speed, speed), rr(.03, .07), (int) rr(6, 18), .25f, 1f, .45f);
            b.glow = true; b.gravity = 0.004;
        }
    }
    static void blood(double x, double y, double z, double dx, double dy, double dz, int n, double speed, boolean bone) {
        for (int i = 0; i < n; i++) {
            double k = rr(.3, 1) * speed;
            float s = (float) rr(.55, 1);
            Bit b = add(x + rr(-.1, .1), y + rr(-.05, .1), z + rr(-.1, .1), dx * k + rr(-.06, .06), dy * k + rr(-.02, .09), dz * k + rr(-.06, .06),
                    rr(.04, .11), (int) rr(60, 120), bone ? .85f * s : .62f * s, bone ? .83f * s : .02f, bone ? .74f * s : .02f);
            b.flat = !bone;
        }
    }

    static void tick(ClientLevel level) {
        for (int i = BITS.size() - 1; i >= 0; i--) {
            Bit p = BITS.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z;
            if (++p.age >= p.life) { BITS.remove(i); continue; }
            if (p.age % 10 == 1) p.light = p.glow ? 1 : .25f + .75f * level.getMaxLocalRawBrightness(BlockPos.containing(p.x, p.y + .1, p.z)) / 15f;
            if (p.rest) continue;
            p.vy -= p.gravity;
            double drag = p.glow ? .9 : .98;
            p.vx *= drag; p.vy *= drag; p.vz *= drag;
            if (!p.glow && solid(level, p.x + p.vx, p.y + p.vy, p.z + p.vz)) {
                if (p.vy < 0 && solid(level, p.x, p.y + p.vy, p.z)) {
                    p.y = Math.floor(p.y + p.vy) + 1 + p.size * .5;
                    if (solid(level, p.x, p.y, p.z)) { p.life = Math.min(p.life, p.age + 5); p.rest = true; continue; }
                    p.vx *= .4; p.vz *= .4; p.vy *= -.25;
                    if (p.vy < .05) { p.rest = true; if (p.flat) p.y -= p.size * .45; }
                } else { p.vx *= -.2; p.vz *= -.2; }
                continue;
            }
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
        }
    }
    static boolean solid(ClientLevel level, double x, double y, double z) {
        BlockPos b = BlockPos.containing(x, y, z);
        return level.getBlockState(b).isCollisionShapeFullBlock(level, b);
    }

    // =================== dibujo ===================
    static final class Draw {
        final Matrix4f mat;
        final double cx, cy, cz;
        final double[] right, up;
        final BufferBuilder buf = Tesselator.getInstance().getBuilder();

        Draw(Matrix4f mat, double cx, double cy, double cz, double[] right, double[] up) {
            this.mat = mat; this.cx = cx; this.cy = cy; this.cz = cz; this.right = right; this.up = up;
        }
        void begin(boolean additive) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        }
        void end() { Tesselator.getInstance().end(); }
        void v(double[] p, float r, float g, float b, float a) {
            buf.vertex(mat, (float) (p[0] - cx), (float) (p[1] - cy), (float) (p[2] - cz)).color(Math.min(r, 1), Math.min(g, 1), Math.min(b, 1), Math.max(0, Math.min(a, 1))).endVertex();
        }
        /** Liston que mira a la camara, fuerte en medio y transparente en la orilla. */
        void ribbon(double[][] pts, double[] width, float[] alpha, float r, float g, float b) {
            double[] cam = {cx, cy, cz}, la = null, lb = null;
            // cerca de la camara se adelgaza y se apaga, para no tapar la pantalla
            width = width.clone(); alpha = alpha.clone();
            for (int i = 0; i < pts.length; i++) {
                double near = M3.len(M3.sub(pts[i], cam));
                width[i] *= Math.min(1, near / 5);
                alpha[i] *= (float) M3.smooth(.25, 2.2, near);
            }
            for (int i = 0; i < pts.length; i++) {
                double[] d = M3.sub(pts[Math.min(i + 1, pts.length - 1)], pts[Math.max(i - 1, 0)]);
                double[] s = M3.mul(M3.norm(M3.cross(d, M3.sub(pts[i], cam))), width[i]);
                double[] a = M3.sub(pts[i], s), c = M3.add(pts[i], s);
                if (i > 0) {
                    v(la, r, g, b, 0); v(pts[i - 1], r, g, b, alpha[i - 1]); v(pts[i], r, g, b, alpha[i]); v(a, r, g, b, 0);
                    v(pts[i - 1], r, g, b, alpha[i - 1]); v(lb, r, g, b, 0); v(c, r, g, b, 0); v(pts[i], r, g, b, alpha[i]);
                }
                la = a; lb = c;
            }
        }
        void glow(double[] p, double radius, float r, float g, float b, float a) {
            int n = 12;
            double[] prev = null;
            for (int i = 0; i <= n; i++) {
                double an = i * Math.PI * 2 / n;
                double[] q = M3.add(p, M3.add(M3.mul(right, Math.cos(an) * radius), M3.mul(up, Math.sin(an) * radius)));
                if (prev != null) { v(p, r, g, b, a); v(prev, r, g, b, 0); v(q, r, g, b, 0); v(p, r, g, b, a); }
                prev = q;
            }
        }
        void cube(double x, double y, double z, double sx, double sy, double sz, double yaw, float r, float g, float b, float a) {
            double c = Math.cos(yaw) * .5, s = Math.sin(yaw) * .5;
            double[][] k = new double[8][];
            for (int i = 0; i < 8; i++) {
                double qx = (i & 1) == 0 ? -sx : sx, qy = (i & 2) == 0 ? -sy : sy, qz = (i & 4) == 0 ? -sz : sz;
                k[i] = M3.v(x + qx * c + qz * s, y + qy * .5, z - qx * s + qz * c);
            }
            quad(k[2], k[3], k[7], k[6], r, g, b, a);
            quad(k[0], k[1], k[5], k[4], r * .5f, g * .5f, b * .5f, a);
            quad(k[0], k[1], k[3], k[2], r * .8f, g * .8f, b * .8f, a);
            quad(k[4], k[5], k[7], k[6], r * .8f, g * .8f, b * .8f, a);
            quad(k[0], k[4], k[6], k[2], r * .65f, g * .65f, b * .65f, a);
            quad(k[1], k[5], k[7], k[3], r * .65f, g * .65f, b * .65f, a);
        }
        void quad(double[] a, double[] b, double[] c, double[] d, float r, float g, float bl, float al) {
            v(a, r, g, bl, al); v(b, r, g, bl, al); v(c, r, g, bl, al); v(d, r, g, bl, al);
        }
    }

    static void drawBits(Draw d, float pt, boolean glowing) {
        for (Bit p : BITS) {
            if (p.glow != glowing) continue;
            double x = M3.mix(p.px, p.x, pt), y = M3.mix(p.py, p.y, pt), z = M3.mix(p.pz, p.z, pt);
            double f = Math.min(1, (p.life - p.age - pt) / 7.0);
            if (f <= 0) continue;
            double s = p.size * f;
            if (glowing) {
                d.glow(new double[]{x, y, z}, s * 2.6, p.r, p.g, p.b, .45f);
                d.cube(x, y, z, s, s, s, p.spin, .7f, 1, .8f, .9f);
            } else {
                boolean puddle = p.rest && p.flat;
                d.cube(x, y, z, puddle ? s * 2 : s, puddle ? .02 : s, puddle ? s * 2 : s, p.spin + (p.rest ? 0 : p.age * .3), p.r * p.light, p.g * p.light, p.b * p.light, 1);
            }
        }
    }

    /** Hilos de la mano al mob. dark = los hilos negros (van en otra pasada). */
    static void tentacles(Draw d, double[] hand, double[] mob, double w, double h, double t, double k, int n, double seed, boolean dark) {
        if (k <= 0.01) return;
        double[] dir = M3.sub(mob, hand), f = M3.norm(dir);
        double[] a = M3.norm(M3.cross(f, M3.v(0, 1, .001))), b = M3.cross(a, f);
        double length = M3.len(dir);
        int from = dark ? n : 0, to = dark ? n + 4 : n, seg = 26;
        for (int i = from; i < to; i++) {
            double ph = i * 2.4 + seed, sp = (i % 3 - 1) * .3 * h, rd = w * .6 + .1 + .1 * Math.sin(t * 3 + i);
            double[][] pts = new double[seg + 1][];
            double[] wide = new double[seg + 1], thin = new double[seg + 1];
            float[] al = new float[seg + 1], core = new float[seg + 1];
            double size = (.016 + .018 * (i % 3)) * (dark ? 1.7 : 1), flick = .7 + .3 * Math.sin(t * 17 + i * 3);
            for (int j = 0; j <= seg; j++) {
                double u = j / (double) seg;
                double[] p;
                if (u < .68) {
                    double x = u / .68, am = Math.sin(x * Math.PI) * (.24 + .04 * length) * (.6 + .4 * Math.sin(i * 5.1));
                    p = M3.add(hand, M3.mul(dir, x));
                    p = M3.add(p, M3.mul(a, am * Math.cos(ph + x * 5 - t * 5) + .04 * Math.sin(x * 23 + t * 13 + i) * Math.sin(x * Math.PI)));
                    p = M3.add(p, M3.mul(b, am * Math.sin(ph + x * 4 - t * 4) + .04 * Math.cos(x * 19 - t * 11 + i) * Math.sin(x * Math.PI)));
                    double e = M3.smooth(.6, 1, x), an = ph - t * 3;
                    p = M3.add(p, M3.mul(M3.v(Math.cos(an) * rd, sp, Math.sin(an) * rd), e));
                } else {
                    double x = (u - .68) / .32, an = ph - t * 3 + x * 5.5;
                    p = M3.add(mob, M3.v(Math.cos(an) * rd, sp + x * .2 * h, Math.sin(an) * rd));
                }
                pts[j] = p;
                double e = (1 - M3.smooth(.85, 1, u)) * k * flick;
                wide[j] = size * 3.2; thin[j] = size;
                al[j] = (float) (e * (dark ? .6 * (1 - .6 * M3.smooth(.6, .8, u)) : .38)); core[j] = (float) (e * .95);
            }
            if (dark) d.ribbon(pts, wide, al, 0, .03f, .01f);
            else { d.ribbon(pts, wide, al, .03f, .9f, .22f); d.ribbon(pts, thin, core, .45f, 1, .6f); }
        }
        if (!dark) {
            double near = Math.min(1, M3.len(M3.sub(hand, M3.v(d.cx, d.cy, d.cz))) / 3);
            d.glow(hand, .32 * k * near, .08f, .9f, .25f, .55f); d.glow(hand, .11 * k * near, .75f, 1, .8f, .95f);
            d.glow(mob, (w + h) * .5 * k, .02f, .55f, .12f, .2f);
        }
    }

    /** Energia que se junta en el pecho antes de la onda. */
    static void charge(Draw d, double[] c, double t, double k, boolean dark) {
        if (k <= 0) return;
        int seg = 16;
        for (int i = dark ? 9 : 0; i < (dark ? 12 : 9); i++) {
            double[][] pts = new double[seg + 1][];
            double[] wd = new double[seg + 1];
            float[] al = new float[seg + 1];
            for (int j = 0; j <= seg; j++) {
                double u = j / (double) seg, an = i * .7 + t * 4 + u * 4, rd = (1 - u) * (1.5 + .4 * Math.sin(i * 3));
                pts[j] = M3.add(c, M3.v(Math.cos(an) * rd, (1 - u) * Math.sin(i * 2.3 + t) * .9, Math.sin(an) * rd));
                wd[j] = dark ? .09 : .05; al[j] = (float) (k * u * .8);
            }
            if (dark) d.ribbon(pts, wd, al, 0, .02f, .01f); else d.ribbon(pts, wd, al, .15f, 1, .4f);
        }
        if (!dark) { d.glow(c, .9 * k, .05f, .9f, .25f, (float) (.5 * k)); d.glow(c, .3 * k, .7f, 1, .8f, (float) (.9 * k)); }
    }

    /** Cupula y anillos de la onda. age en segundos desde la explosion. */
    static void dome(Draw d, double[] o, double age, double range, boolean dark) {
        if (age < 0 || age > 1) return;
        double f = Math.pow(1 - age, 1.6), u = Math.min(1, age / .6), rad = range * (1 - Math.pow(1 - u, 3)) + age * 1.2;
        double[] cam = {d.cx, d.cy, d.cz};
        double inside = .3 + .7 * M3.smooth(.8, 1.15, M3.len(M3.sub(cam, o)) / Math.max(rad, .1));
        int n = 40, m = 9;
        if (!dark) {
            double[][][] p = new double[n + 1][m + 1][];
            float[][] al = new float[n + 1][m + 1];
            for (int i = 0; i <= n; i++) for (int j = 0; j <= m; j++) {
                double a = i * Math.PI * 2 / n, e = j * 1.45 / m;
                double[] q = M3.v(Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e));
                p[i][j] = M3.add(o, M3.v(q[0] * rad, q[1] * rad * .62 + .05, q[2] * rad));
                double nd = Math.abs(M3.dot(M3.norm(M3.v(q[0], q[1] / .62, q[2])), M3.norm(M3.sub(cam, p[i][j]))));
                al[i][j] = (float) ((Math.pow(1 - nd, 2.5) * .75 + .05) * f * inside);
            }
            for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
                d.v(p[i][j], .05f, .95f, .25f, al[i][j]); d.v(p[i][j + 1], .05f, .95f, .25f, al[i][j + 1]);
                d.v(p[i + 1][j + 1], .05f, .95f, .25f, al[i + 1][j + 1]); d.v(p[i + 1][j], .05f, .95f, .25f, al[i + 1][j]);
            }
        }
        for (int q = dark ? 5 : 0; q < (dark ? 7 : 5); q++) {
            int seg = 64;
            double[][] pts = new double[seg + 1][];
            double[] wd = new double[seg + 1];
            float[] al = new float[seg + 1];
            for (int i = 0; i <= seg; i++) {
                double a = i * Math.PI * 2 / seg, r = rad * (1 - q * .035) + .16 * Math.sin(a * 9 + q * 2 + age * 20);
                pts[i] = M3.add(o, M3.v(Math.cos(a) * r, .15 + q * .13 + .14 * Math.sin(a * 7 + q - age * 16), Math.sin(a) * r));
                wd[i] = dark ? .28 : .13; al[i] = (float) (f * .85);
            }
            if (dark) d.ribbon(pts, wd, al, 0, .02f, .01f); else d.ribbon(pts, wd, al, .35f, 1, .5f);
        }
    }
}
