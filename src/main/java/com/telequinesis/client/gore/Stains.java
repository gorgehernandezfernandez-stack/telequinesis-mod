package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.telequinesis.Config;
import com.telequinesis.core.Blood;
import com.telequinesis.fx.Palette;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/** Manchas pegadas a los bloques: salpicaduras, charcos que crecen y escurrimientos en las paredes. */
final class Stains {
    /** Celdas de textures/fx/sangre.png (4 x 4). */
    static final int SPLATS = 6, POOL = 6, DRIP = 8, DOTS = 9, SPECK = 10, DROP = 13, SMEAR = 14, FOOT = 15;
    private static final int MAX_BIG = 200, MAX_SMALL = 1000;

    private static final Deque<Stain> BIG = new ArrayDeque<>(), SMALL = new ArrayDeque<>();
    private static final Random RND = new Random();

    private Stains() {}

    static void clear() {
        BIG.clear();
        SMALL.clear();
    }

    static int count() {
        return BIG.size() + SMALL.size();
    }

    private static final class Stain {
        final Direction face;
        final int cell;
        final Blood kind;
        final float rot;
        final int life, grow;
        final boolean drip;
        /** Centro en los ejes de la cara, y su plano. */
        final double ca, cb, plane;
        final float a0, a1, b0, b1;
        int age;
        int light, nextLight;
        /** x, y, z relativos a (ox, oy, oz), más u, v; de cuatro en cuatro vértices. */
        float[] quads = new float[0];
        final double ox, oy, oz;
        final List<BlockPos> support = new ArrayList<>();
        final List<BlockState> states = new ArrayList<>();
        final float lift = 0.004f + RND.nextInt(12) * 0.0006f;
        /** Qué tan marcada está. */
        float strength = 1f;

        Stain(Vec3 at, Direction face, int cell, Blood kind, float rot, float a0, float a1, float b0, float b1, int grow, boolean drip, int life) {
            this.face = face;
            this.cell = cell;
            this.kind = kind;
            this.rot = rot;
            this.a0 = a0;
            this.a1 = a1;
            this.b0 = b0;
            this.b1 = b1;
            this.drip = drip;
            this.life = life;
            // que alcance a extenderse antes de irse
            this.grow = Math.min(grow, life / 2);
            ox = Math.floor(at.x);
            oy = Math.floor(at.y);
            oz = Math.floor(at.z);
            boolean x = face.getAxis() == Direction.Axis.X, y = face.getAxis() == Direction.Axis.Y;
            ca = x ? at.z : at.x;
            cb = y ? at.z : at.y;
            plane = x ? at.x : y ? at.y : at.z;
        }

        /** Recorta la mancha contra cada bloque que toca, para que no cuelgue en el aire. */
        void build(ClientLevel level) {
            float g = grow <= 0 ? 1f : Mth.clamp((age + 1f) / grow, 0f, 1f);
            g = 1f - (1f - g) * (1f - g);
            double ha = Mth.lerp(g, a0, a1), hb = Mth.lerp(g, b0, b1);
            double mb = drip ? cb - hb : cb;
            double c = Math.cos(rot), s = Math.sin(rot);
            double[] sq = {-ha, hb, ha, hb, ha, -hb, -ha, -hb};
            double[] poly = new double[8];
            double lo1 = 1e9, hi1 = -1e9, lo2 = 1e9, hi2 = -1e9;
            for (int i = 0; i < 4; i++) {
                double a = sq[i * 2] * c - sq[i * 2 + 1] * s + ca, b = sq[i * 2] * s + sq[i * 2 + 1] * c + mb;
                poly[i * 2] = a;
                poly[i * 2 + 1] = b;
                lo1 = Math.min(lo1, a);
                hi1 = Math.max(hi1, a);
                lo2 = Math.min(lo2, b);
                hi2 = Math.max(hi2, b);
            }
            support.clear();
            states.clear();
            List<float[]> out = new ArrayList<>();
            int dir = face.getAxisDirection().getStep();
            double at = plane + dir * lift;
            for (int i = Mth.floor(lo1); i <= Mth.floor(hi1); i++) {
                for (int j = Mth.floor(lo2); j <= Mth.floor(hi2); j++) {
                    BlockPos pos = cell(i, j, Mth.floor(plane - dir * 0.02));
                    if (!holds(level, pos)) continue;
                    double[] q = clip(clip(clip(clip(poly, 0, i, 1), 0, i + 1, -1), 1, j, 1), 1, j + 1, -1);
                    if (q.length < 6) continue;
                    support.add(pos);
                    states.add(level.getBlockState(pos));
                    int n = q.length / 2;
                    for (int k = 1; k < n - 1; k += 2) {
                        int[] id = {0, k, k + 1, Math.min(k + 2, n - 1)};
                        for (int m : id) {
                            double a = q[m * 2] - ca, b = q[m * 2 + 1] - mb;
                            float u = (float) ((a * c + b * s) / ha * 0.5 + 0.5), v = (float) (0.5 - (-a * s + b * c) / hb * 0.5);
                            out.add(point(q[m * 2], q[m * 2 + 1], at, ((this.cell & 3) + 0.004f + u * 0.992f) * 0.25f, ((this.cell >> 2) + 0.004f + v * 0.992f) * 0.25f));
                        }
                    }
                }
            }
            quads = new float[out.size() * 5];
            for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, quads, i * 5, 5);
        }

        private float[] point(double a, double b, double p, float u, float v) {
            return switch (face.getAxis()) {
                case X -> new float[]{(float) (p - ox), (float) (b - oy), (float) (a - oz), u, v};
                case Y -> new float[]{(float) (a - ox), (float) (p - oy), (float) (b - oz), u, v};
                default -> new float[]{(float) (a - ox), (float) (b - oy), (float) (p - oz), u, v};
            };
        }

        private BlockPos cell(int i, int j, int k) {
            return switch (face.getAxis()) {
                case X -> new BlockPos(k, j, i);
                case Y -> new BlockPos(i, k, j);
                default -> new BlockPos(i, j, k);
            };
        }

        /** ¿Hay una superficie justo ahí para sostener la mancha? */
        private boolean holds(ClientLevel level, BlockPos pos) {
            BlockState s = level.getBlockState(pos);
            if (s.isAir()) return false;
            VoxelShape shape = s.getBlock() instanceof SnowLayerBlock ? s.getShape(level, pos) : s.getCollisionShape(level, pos);
            if (shape.isEmpty()) return false;
            Direction.Axis ax = face.getAxis();
            boolean plus = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            double edge = (plus ? shape.max(ax) : shape.min(ax)) + pos.get(ax);
            if (Math.abs(edge - plane) > 0.03) return false;
            BlockPos front = pos.relative(face);
            return !level.getBlockState(front).isCollisionShapeFullBlock(level, front);
        }

        /** @return false cuando ya se secó o se quedó sin bloque. */
        boolean tick(ClientLevel level) {
            age++;
            if (age >= life) return false;
            if (grow > 0 && age <= grow && age % 3 == 0 || age == grow) build(level);
            if (age % 20 == 7) {
                for (int i = 0; i < support.size(); i++) {
                    if (level.getBlockState(support.get(i)) != states.get(i)) {
                        build(level);
                        break;
                    }
                }
            }
            if (--nextLight <= 0) {
                nextLight = 30 + RND.nextInt(20);
                light = kind == Blood.LAVA ? 0xF000F0 : LevelRenderer.getLightColor(level, BlockPos.containing(world(0.08)));
            }
            // del techo gotea un buen rato
            if (face == Direction.DOWN && a1 > 0.2f && age < 500 && RND.nextInt(26 + age / 6) == 0) {
                Vec3 p = world(0.06);
                Drops.add(p.add((RND.nextDouble() - 0.5) * a1, 0, (RND.nextDouble() - 0.5) * a1), new Vec3(0, -0.02, 0), 0.045f + RND.nextFloat() * 0.03f, 90, kind, false);
            }
            return quads.length > 0 || age < 3;
        }

        private Vec3 world(double out) {
            double p = plane + face.getAxisDirection().getStep() * out;
            return switch (face.getAxis()) {
                case X -> new Vec3(p, cb, ca);
                case Y -> new Vec3(ca, p, cb);
                default -> new Vec3(ca, cb, p);
            };
        }

        void render(BufferBuilder b, Matrix4f m, Vec3 cam, float pt) {
            float left = life - age - pt;
            float fade = Math.min(12f, life * 0.3f);
            int alpha = (int) (255 * strength * Mth.clamp(left / fade, 0f, 1f));
            if (alpha < 26) return;
            // recién caída brilla; en un rato se oscurece
            int rgb = Palette.mix(kind.fresh, kind.dry, Mth.clamp((age + pt) / 900f, 0f, 1f));
            float shade = switch (face) {
                case UP -> 1f;
                case DOWN -> 0.55f;
                case NORTH, SOUTH -> 0.84f;
                default -> 0.68f;
            };
            int r = (int) ((rgb >> 16 & 255) * shade), g = (int) ((rgb >> 8 & 255) * shade), l = (int) ((rgb & 255) * shade);
            float x = (float) (ox - cam.x), y = (float) (oy - cam.y), z = (float) (oz - cam.z);
            for (int i = 0; i < quads.length; i += 5) {
                b.vertex(m, quads[i] + x, quads[i + 1] + y, quads[i + 2] + z).uv(quads[i + 3], quads[i + 4]).color(r, g, l, alpha).uv2(light).endVertex();
            }
        }
    }

    /** Recorta un polígono plano contra la recta eje = valor, y se queda con el lado {@code sign}. */
    private static double[] clip(double[] p, int axis, double value, int sign) {
        int n = p.length / 2;
        double[] out = new double[(n + 2) * 2];
        int k = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double s = (p[i * 2 + axis] - value) * sign, t = (p[j * 2 + axis] - value) * sign;
            if (s >= 0) {
                out[k++] = p[i * 2];
                out[k++] = p[i * 2 + 1];
            }
            if (s > 0 && t < 0 || s < 0 && t > 0) {
                double u = s / (s - t);
                out[k++] = p[i * 2] + (p[j * 2] - p[i * 2]) * u;
                out[k++] = p[i * 2 + 1] + (p[j * 2 + 1] - p[i * 2 + 1]) * u;
            }
        }
        return java.util.Arrays.copyOf(out, k);
    }

    // ------------------------------------------------------------------ crear

    private static int life() {
        return Config.floorTicks();
    }

    /** Sobre una capa de nieve, la mancha va encima de la nieve. */
    private static Vec3 onSnow(ClientLevel level, Vec3 at, Direction face) {
        if (face != Direction.UP) return at;
        BlockPos p = BlockPos.containing(at.x, at.y + 0.01, at.z);
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof SnowLayerBlock ? new Vec3(at.x, p.getY() + s.getShape(level, p).max(Direction.Axis.Y), at.z) : at;
    }

    private static void put(ClientLevel level, Deque<Stain> list, int max, Stain s) {
        s.build(level);
        if (s.quads.length == 0) return;
        list.addLast(s);
        while (list.size() > max) list.removeFirst();
    }

    /** Gota que cayó. */
    static void speck(ClientLevel level, Vec3 at, Direction face, float size, Blood kind) {
        if (!kind.liquid) return;
        int cell = SPECK + RND.nextInt(3);
        put(level, SMALL, MAX_SMALL, new Stain(onSnow(level, at, face), face, cell, kind, RND.nextFloat() * 6.28f, size, size, size, size, 0, false, life()));
    }

    /** Salpicadura grande. En las paredes además escurre. */
    static void splat(ClientLevel level, Vec3 at, Direction face, float size, Blood kind) {
        if (!kind.liquid) return;
        put(level, BIG, MAX_BIG, new Stain(onSnow(level, at, face), face, RND.nextInt(SPLATS), kind, RND.nextFloat() * 6.28f, size, size, size, size, 0, false, life()));
        if (face.getAxis() == Direction.Axis.Y || size < 0.4f) return;
        int n = 2 + (int) (size * 4 + RND.nextFloat() * 2);
        Vec3 side = face.getAxis() == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        for (int i = 0; i < n; i++) {
            double o = (RND.nextDouble() * 2 - 1) * size * 0.62;
            float len = (0.18f + RND.nextFloat() * 0.75f) * (0.5f + size * 0.5f), w = 0.022f + RND.nextFloat() * 0.035f;
            put(level, BIG, MAX_BIG, new Stain(at.add(side.scale(o)).add(0, size * 0.25 * (RND.nextDouble() - 0.2), 0), face, DRIP, kind, 0,
                    w, w, 0.03f, len, 50 + RND.nextInt(110), true, life()));
        }
    }

    /** Charco que se extiende poco a poco. */
    static void pool(ClientLevel level, Vec3 at, float size, int ticks, Blood kind) {
        pool(level, at, size, ticks, kind, life());
    }

    /** @param life para que se vaya junto con el pedazo que lo dejó */
    static void pool(ClientLevel level, Vec3 at, float size, int ticks, Blood kind, int life) {
        if (!kind.liquid || life < 8) return;
        put(level, BIG, MAX_BIG, new Stain(onSnow(level, at, Direction.UP), Direction.UP, POOL + RND.nextInt(2), kind, RND.nextFloat() * 6.28f, size * 0.25f, size, size * 0.25f, size, ticks, false, life));
    }

    /** Sangre todavía fresca donde está parado alguien, o null. */
    static Blood wet(Vec3 feet) {
        for (Stain s : BIG) {
            if (s.face != Direction.UP || s.drip || s.age > 900 || Math.abs(s.plane - feet.y) > 0.12) continue;
            double x = s.ca - feet.x, z = s.cb - feet.z, r = s.a1 * 0.62;
            if (x * x + z * z < r * r) return s.kind;
        }
        return null;
    }

    static void foot(ClientLevel level, Vec3 at, float yaw, boolean right, float strength, Blood kind) {
        float w = right ? 0.085f : -0.085f;
        Stain s = new Stain(onSnow(level, at, Direction.UP), Direction.UP, FOOT, kind, yaw, w, w, 0.16f, 0.16f, 0, false, life());
        s.strength = 0.25f + 0.70f * strength;
        put(level, SMALL, MAX_SMALL, s);
    }

    static void tick(ClientLevel level) {
        BIG.removeIf(s -> !s.tick(level));
        SMALL.removeIf(s -> !s.tick(level));
    }

    static void render(BufferBuilder b, Matrix4f m, Vec3 cam, float pt) {
        for (Stain s : BIG) s.render(b, m, cam, pt);
        for (Stain s : SMALL) s.render(b, m, cam, pt);
    }
}
