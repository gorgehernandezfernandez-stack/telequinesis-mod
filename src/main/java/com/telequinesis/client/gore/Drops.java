package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.telequinesis.Config;
import com.telequinesis.core.Blood;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Sangre en el aire: gotas con gravedad y chorros (gotas encadenadas que se dibujan como un listón líquido).
 * Todo vive en arreglos planos para poder mover miles sin que el juego se trabe.
 */
final class Drops {
    private static final int MAX = 2400;
    private static final Random RND = new Random();

    private static final double[] x = new double[MAX], y = new double[MAX], z = new double[MAX];
    private static final double[] ox = new double[MAX], oy = new double[MAX], oz = new double[MAX];
    private static final float[] vx = new float[MAX], vy = new float[MAX], vz = new float[MAX], size = new float[MAX];
    private static final int[] left = new int[MAX], light = new int[MAX];
    private static final Blood[] kind = new Blood[MAX];
    /** Unida a la anterior del arreglo: juntas forman un chorro. */
    private static final boolean[] linked = new boolean[MAX];
    private static int n;

    /** Remolino que arrastra lo que está en el aire (la licuadora). */
    static Vec3 vortex;
    static double vortexRadius;

    private Drops() {}

    static void clear() {
        n = 0;
        vortex = null;
    }

    static int count() {
        return n;
    }

    /** Qué tanto sale de lo que está pasando ahora mismo: 1 = normal; el metal ensucia mucho menos. */
    static float flow = 1f;

    static int scaled(double amount) {
        double k = amount * flow * Config.BLOOD_AMOUNT.get();
        int whole = (int) k;
        return whole + (RND.nextDouble() < k - whole ? 1 : 0);
    }

    static void add(Vec3 p, Vec3 v, float s, int life, Blood b, boolean link) {
        if (n >= MAX || !b.liquid) return;
        int i = n++;
        x[i] = ox[i] = p.x;
        y[i] = oy[i] = p.y;
        z[i] = oz[i] = p.z;
        vx[i] = (float) v.x;
        vy[i] = (float) v.y;
        vz[i] = (float) v.z;
        size[i] = s;
        left[i] = life;
        kind[i] = b;
        linked[i] = link && i > 0;
        light[i] = -1;
    }

    static Vec3 ball(double r) {
        double c = RND.nextDouble() * 2 - 1, a = RND.nextDouble() * Math.PI * 2, k = Math.sqrt(1 - c * c) * r;
        return new Vec3(Math.cos(a) * k, c * r, Math.sin(a) * k);
    }

    /** Gotas sueltas alrededor de una dirección. */
    static void spray(Vec3 p, Vec3 dir, double spread, double speed, double amount, float s, Blood b) {
        int m = scaled(amount);
        for (int i = 0; i < m; i++) {
            double k = 0.25 + RND.nextDouble() * 0.95;
            Vec3 v = dir.scale(speed * k).add(ball(spread * speed * (0.3 + RND.nextDouble() * 0.7)));
            float q = s * (0.35f + (float) Math.pow(RND.nextDouble(), 2.0) * 1.3f);
            add(p.add(ball(0.12)), v, q, 90, b, false);
        }
    }

    /** Un chorro: las gotas salen en fila con velocidades casi iguales, por eso se estira y se rompe en el aire. */
    static void jet(Vec3 p, Vec3 v, double wobble, int links, float s, Blood b) {
        Vec3 drift = ball(wobble);
        for (int i = 0; i < links; i++) {
            double k = 1.0 - 0.62 * i / links;
            Vec3 q = v.scale(k).add(drift.scale(i / (double) links)).add(ball(wobble * 0.16));
            add(p, q, s * (0.55f + 0.6f * (float) Math.sin(Math.PI * (i + 0.7) / (links + 0.4))), 90, b, i > 0);
        }
    }

    static void tick(ClientLevel level, LocalPlayer who) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int k = 0;
        boolean cut = false;
        for (int i = 0; i < n; i++) {
            if (!step(level, who, m, i)) {
                // la siguiente del chorro se queda sin a quién seguir
                cut = true;
                continue;
            }
            if (k != i) move(i, k);
            if (cut) linked[k] = false;
            cut = false;
            k++;
        }
        n = k;
    }

    private static void move(int a, int b) {
        x[b] = x[a];
        y[b] = y[a];
        z[b] = z[a];
        ox[b] = ox[a];
        oy[b] = oy[a];
        oz[b] = oz[a];
        vx[b] = vx[a];
        vy[b] = vy[a];
        vz[b] = vz[a];
        size[b] = size[a];
        left[b] = left[a];
        light[b] = light[a];
        kind[b] = kind[a];
        linked[b] = linked[a];
    }

    private static boolean step(ClientLevel level, LocalPlayer who, BlockPos.MutableBlockPos m, int i) {
        if (--left[i] <= 0) return false;
        ox[i] = x[i];
        oy[i] = y[i];
        oz[i] = z[i];
        vy[i] = vy[i] * 0.985f - 0.045f;
        vx[i] *= 0.985f;
        vz[i] *= 0.985f;
        if (vortex != null) swirl(i);
        double nx = x[i] + vx[i], ny = y[i] + vy[i], nz = z[i] + vz[i];
        m.set(Mth.floor(nx), Mth.floor(ny), Mth.floor(nz));
        BlockState s = level.getBlockState(m);
        if (!s.isAir()) {
            // en el agua se deshace en una nube
            if (!s.getFluidState().isEmpty()) {
                if (RND.nextInt(5) == 0) GoreEngine.cloudInWater(new Vec3(nx, ny, nz), kind[i]);
                return false;
            }
            if (!s.getCollisionShape(level, m).isEmpty()) {
                Vec3 a = new Vec3(x[i], y[i], z[i]), b = new Vec3(nx + vx[i] * 0.3, ny + vy[i] * 0.3, nz + vz[i] * 0.3);
                BlockHitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    if (hit.isInside()) return false;
                    float force = Math.abs(vx[i]) + Math.abs(vy[i]) + Math.abs(vz[i]);
                    // no todas dejan mancha, o el suelo se llenaría en un momento
                    if (!linked[i] || RND.nextInt(3) > 0) {
                        Stains.speck(level, hit.getLocation(), hit.getDirection(), size[i] * (1.5f + RND.nextFloat() * 1.8f) * (0.8f + Math.min(1f, force) * 0.6f), kind[i]);
                    }
                    if (size[i] > 0.05f && force > 0.35f && RND.nextInt(3) == 0 && hit.getDirection() == Direction.UP) {
                        add(hit.getLocation().add(0, 0.03, 0), new Vec3(vx[i] * 0.3, 0.06 + RND.nextFloat() * 0.08, vz[i] * 0.3), size[i] * 0.45f, 30, kind[i], false);
                    }
                    return false;
                }
            }
        }
        x[i] = nx;
        y[i] = ny;
        z[i] = nz;
        if (light[i] < 0 || (left[i] + i) % 6 == 0) light[i] = kind[i] == Blood.LAVA ? 0xF000F0 : LevelRenderer.getLightColor(level, m);
        return true;
    }

    private static void swirl(int i) {
        double dx = vortex.x - x[i], dz = vortex.z - z[i], d = Math.sqrt(dx * dx + dz * dz);
        if (d > vortexRadius || y[i] < vortex.y - 1 || y[i] > vortex.y + 7.4 || d < 0.05) return;
        double k = 1 - d / (vortexRadius + 0.5), w = 0.35 + 0.75 * k;
        dx /= d;
        dz /= d;
        // embudo: angosto abajo, ancho arriba; al llegar a la boca sale volando y cae
        double h = Math.max(0, (y[i] - vortex.y) / 6.8), r = (d - 0.7 - 2.5 * h * h - (i % 7) * 0.10) * 0.22;
        vx[i] += (float) ((-dz * w + dx * r - vx[i]) * 0.34);
        vz[i] += (float) ((dx * w + dz * r - vz[i]) * 0.34);
        if (h < 1) {
            vy[i] += (float) (0.045 + (0.10 + 0.14 * k - vy[i]) * 0.14);
            if (left[i] < 30) left[i] = 30;
        }
    }

    static void render(BufferBuilder b, Matrix4f m, Vec3 cam, float pt) {
        float u0 = (Stains.DROP & 3) * 0.25f, v0 = (Stains.DROP >> 2) * 0.25f;
        float uc = u0 + 0.125f, vc = v0 + 0.125f;
        for (int i = 0; i < n; i++) {
            float px = (float) (ox[i] + (x[i] - ox[i]) * pt - cam.x), py = (float) (oy[i] + (y[i] - oy[i]) * pt - cam.y), pz = (float) (oz[i] + (z[i] - oz[i]) * pt - cam.z);
            int rgb = kind[i].fresh, r = rgb >> 16 & 255, g = rgb >> 8 & 255, l = rgb & 255;
            float fade = Math.min(1f, left[i] / 8f), s = size[i] * fade;
            int lt = light[i] < 0 ? 0xF000F0 : light[i];
            float dx = vx[i], dy = vy[i], dz = vz[i];
            if (linked[i]) {
                float qx = (float) (ox[i - 1] + (x[i - 1] - ox[i - 1]) * pt - cam.x), qy = (float) (oy[i - 1] + (y[i - 1] - oy[i - 1]) * pt - cam.y), qz = (float) (oz[i - 1] + (z[i - 1] - oz[i - 1]) * pt - cam.z);
                float ex = qx - px, ey = qy - py, ez = qz - pz;
                float gap = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
                if (gap > 1.1f) {
                    linked[i] = false;
                } else {
                    // mientras más se estira, más se adelgaza
                    float thin = 1.7f / (1f + gap * 1.9f);
                    ribbon(b, m, px, py, pz, s * thin, qx, qy, qz, size[i - 1] * thin * Math.min(1f, left[i - 1] / 8f), uc, vc, r, g, l, lt);
                    s *= 0.8f;
                }
            }
            float sp = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (sp < 1.0e-4f) {
                dy = 1;
                sp = 1;
            }
            dx /= sp;
            dy /= sp;
            dz /= sp;
            // lado = dirección x vista
            float sx = dy * pz - dz * py, sy = dz * px - dx * pz, sz = dx * py - dy * px;
            float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (sl < 1.0e-5f) continue;
            float w = s * 0.62f / sl, h = s * (0.62f + Math.min(2.2f, sp * 2.6f));
            sx *= w;
            sy *= w;
            sz *= w;
            dx *= h;
            dy *= h;
            dz *= h;
            b.vertex(m, px - sx + dx, py - sy + dy, pz - sz + dz).uv(u0, v0).color(r, g, l, 255).uv2(lt).endVertex();
            b.vertex(m, px + sx + dx, py + sy + dy, pz + sz + dz).uv(u0 + 0.25f, v0).color(r, g, l, 255).uv2(lt).endVertex();
            b.vertex(m, px + sx - dx, py + sy - dy, pz + sz - dz).uv(u0 + 0.25f, v0 + 0.25f).color(r, g, l, 255).uv2(lt).endVertex();
            b.vertex(m, px - sx - dx, py - sy - dy, pz - sz - dz).uv(u0, v0 + 0.25f).color(r, g, l, 255).uv2(lt).endVertex();
        }
    }

    /** Listón que mira a la cámara. Usa el centro de la gota como color sólido. */
    static void ribbon(BufferBuilder b, Matrix4f m, float ax, float ay, float az, float wa, float bx, float by, float bz, float wb, float u, float v, int r, int g, int l, int light) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f, mz = (az + bz) * 0.5f;
        float sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
        float q = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (q < 1.0e-6f) return;
        sx /= q;
        sy /= q;
        sz /= q;
        wa *= 0.5f;
        wb *= 0.5f;
        float e = 0.012f;
        b.vertex(m, ax - sx * wa, ay - sy * wa, az - sz * wa).uv(u - e, v - e).color(r, g, l, 255).uv2(light).endVertex();
        b.vertex(m, ax + sx * wa, ay + sy * wa, az + sz * wa).uv(u + e, v - e).color(r, g, l, 255).uv2(light).endVertex();
        b.vertex(m, bx + sx * wb, by + sy * wb, bz + sz * wb).uv(u + e, v + e).color(r, g, l, 255).uv2(light).endVertex();
        b.vertex(m, bx - sx * wb, by - sy * wb, bz - sz * wb).uv(u - e, v + e).color(r, g, l, 255).uv2(light).endVertex();
    }
}
