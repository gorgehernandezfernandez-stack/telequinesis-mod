package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.Telequinesis;
import com.telequinesis.core.Blood;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Un pedazo (o un cuerpo entero) que vuela, rebota, rueda y se queda tirado. */
final class Piece {
    static final RenderType MEAT = RenderType.entityCutoutNoCull(Telequinesis.id("textures/entity/carne.png"));
    private static final Random RND = new Random();
    /** Tope para lo que nunca llega al piso, y lo que tarda en irse. */
    private static final int AIR = 300, SINK = 10;

    private final List<Poly> polys = new ArrayList<>();
    private final float[] half = new float[3];
    final Blood kind;
    private final float flow = Drops.flow;
    Vec3 pos, old, vel;
    private final Quaternionf rot = new Quaternionf(), rotO = new Quaternionf();
    private final Vector3f spin = new Vector3f();
    private final Vector3f t1 = new Vector3f(), t2 = new Vector3f();
    private int age;
    /** Ticks que le quedan: la cuenta corta empieza cuando toca el piso. */
    private int ttl = AIR;
    private boolean down;
    private final int seed = RND.nextInt(11);
    private boolean resting, stained, thud;
    private int light = 0xF000F0, restCheck;
    private int bounces;

    // cuerpo que se queda parado un instante y luego se va de espaldas
    private int stand = -1;
    private Vec3 pivot, tipDir, arm;
    private Quaternionf upright;
    private float tip, tipSpeed;
    /** Ticks clavado en una estaca. */
    int pinned;

    // herida que sigue sangrando
    private Vector3f woundAt, woundDir;
    private int wound, woundMax;
    private float woundForce;

    /** @param parts en coordenadas relativas a {@code origin} */
    Piece(List<Part> parts, Vec3 origin, Vec3 vel, Blood kind) {
        this.kind = kind;
        this.vel = vel;
        Part big = null;
        for (Part p : parts) if (!p.shell && (big == null || p.area > big.area)) big = p;
        if (big == null) big = parts.get(0);
        rot.set(frame(big));
        Quaternionf inv = new Quaternionf(rot).conjugate();
        float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
        for (Part p : parts) {
            for (Poly q : p.faces) {
                for (int i = 0; i < q.v.length; i += 5) {
                    t1.set(q.v[i], q.v[i + 1], q.v[i + 2]).rotate(inv);
                    lo[0] = Math.min(lo[0], t1.x);
                    lo[1] = Math.min(lo[1], t1.y);
                    lo[2] = Math.min(lo[2], t1.z);
                    hi[0] = Math.max(hi[0], t1.x);
                    hi[1] = Math.max(hi[1], t1.y);
                    hi[2] = Math.max(hi[2], t1.z);
                }
            }
        }
        Vector3f c = new Vector3f((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2);
        for (int i = 0; i < 3; i++) half[i] = Math.max(0.015f, (hi[i] - lo[i]) / 2);
        for (Part p : parts) {
            for (Poly q : p.faces) {
                float[] v = q.v.clone();
                for (int i = 0; i < v.length; i += 5) {
                    t1.set(v[i], v[i + 1], v[i + 2]).rotate(inv).sub(c);
                    v[i] = t1.x;
                    v[i + 1] = t1.y;
                    v[i + 2] = t1.z;
                }
                t1.set(q.nx, q.ny, q.nz).rotate(inv);
                polys.add(q.with(v, t1.x, t1.y, t1.z, q.rgb));
            }
        }
        c.rotate(rot);
        pos = old = origin.add(c.x, c.y, c.z);
        rotO.set(rot);
    }

    /** Ejes de la caja principal: así, al quedarse quieto, descansa sobre una de sus caras. */
    private static Quaternionf frame(Part p) {
        Poly a = p.faces.get(0), b = null;
        for (Poly q : p.faces) if (Math.abs(q.nx * a.nx + q.ny * a.ny + q.nz * a.nz) < 0.2f) b = q;
        if (b == null) return new Quaternionf();
        Vector3f x = new Vector3f(a.nx, a.ny, a.nz).normalize();
        Vector3f y = new Vector3f(b.nx, b.ny, b.nz);
        y.sub(new Vector3f(x).mul(x.dot(y))).normalize();
        Vector3f z = new Vector3f(x).cross(y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)).normalize();
    }

    Piece spin(double k) {
        spin.set((float) ((RND.nextDouble() - 0.5) * k), (float) ((RND.nextDouble() - 0.5) * k), (float) ((RND.nextDouble() - 0.5) * k));
        return this;
    }

    /** El cuerpo se queda de pie {@code ticks} y después cae hacia {@code dir}. */
    Piece stand(int ticks, Vec3 feet, Vec3 dir) {
        stand = ticks;
        pivot = feet;
        Vec3 f = new Vec3(dir.x, 0, dir.z);
        tipDir = f.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : f.normalize();
        arm = pos.subtract(feet);
        upright = new Quaternionf(rot);
        return this;
    }

    Piece pin(int ticks) {
        pinned = ticks;
        return this;
    }

    /** Herida en un punto del mundo, por donde sale un chorro que late. */
    Piece bleed(Vec3 at, Vec3 dir, int ticks, float force) {
        Quaternionf inv = new Quaternionf(rot).conjugate();
        Vec3 d = at.subtract(pos);
        woundAt = new Vector3f((float) d.x, (float) d.y, (float) d.z).rotate(inv);
        woundDir = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z).normalize().rotate(inv);
        wound = woundMax = ticks;
        woundForce = force;
        return this;
    }

    private float reach(float x, float y, float z) {
        t1.set(x, y, z).rotate(t2q.set(rot).conjugate());
        return Math.abs(t1.x) * half[0] + Math.abs(t1.y) * half[1] + Math.abs(t1.z) * half[2];
    }

    private final Quaternionf t2q = new Quaternionf();

    // ------------------------------------------------------------------ física

    /** Llegó al piso: de aquí en adelante solo le quedan un par de segundos. */
    private void touch() {
        if (down) return;
        down = true;
        ttl = Config.floorTicks();
        // ya tirado, deja de echar sangre: si no, seguiría ensuciando cuando él ya no está
        wound = Math.min(wound, 5);
    }

    boolean tick(ClientLevel level, LocalPlayer who) {
        age++;
        if (--ttl <= 0) return false;
        old = pos;
        rotO.set(rot);
        if (age % 5 == 1) light = kind == Blood.LAVA ? 0xF000F0 : LevelRenderer.getLightColor(level, BlockPos.containing(pos.x, pos.y + 0.1, pos.z));
        gush();
        if (pinned > 0) {
            pinned--;
            if (age % 9 == 0) Drops.add(pos.add(Drops.ball(0.15)), new Vec3(0, -0.05, 0), 0.05f, 80, kind, false);
            return true;
        }
        if (stand >= 0) {
            topple(level, who);
            return true;
        }
        if (resting) {
            if (++restCheck % 25 == 0 && level.clip(new ClipContext(pos, pos.add(0, -reach(0, 1, 0) - 0.12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS) resting = false;
            return true;
        }
        fly(level, who);
        return true;
    }

    private void fly(ClientLevel level, LocalPlayer who) {
        vel = new Vec3(vel.x * 0.985, vel.y * 0.985 - 0.048, vel.z * 0.985);
        if (!level.getFluidState(BlockPos.containing(pos)).isEmpty()) {
            vel = vel.scale(0.82).add(0, 0.028, 0);
            touch();
        }
        swirl();
        double speed = vel.length();
        if (speed > 0.16 && kind.liquid && age < 50 && RND.nextFloat() < 0.5f * flow) {
            Drops.add(pos.add(Drops.ball(half[0] * 0.5)), vel.scale(0.45).add(Drops.ball(0.03)), 0.035f + RND.nextFloat() * 0.045f, 60, kind, false);
        }
        // giro
        float w = spin.length();
        if (w > 1.0e-4f) rot.premul(new Quaternionf().rotationAxis(w, spin.x / w, spin.y / w, spin.z / w)).normalize();

        Vec3 d = speed < 1.0e-5 ? new Vec3(0, -1, 0) : vel.scale(1 / speed);
        float r = reach((float) d.x, (float) d.y, (float) d.z);
        BlockHitResult hit = level.clip(new ClipContext(pos, pos.add(d.scale(speed + r)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
        if (hit.getType() == HitResult.Type.BLOCK && !hit.isInside()) {
            Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            double vn = vel.dot(n);
            pos = hit.getLocation().subtract(d.scale(r));
            if (hit.getDirection() == Direction.UP) touch();
            if (vn < 0) {
                bounce(level, hit, n, -vn);
                Vec3 slide = vel.subtract(n.scale(vn));
                vel = slide.scale(0.58).add(n.scale(-vn * 0.27));
            }
        } else {
            pos = pos.add(vel);
        }
        // suelo: nunca hundirse
        float h = reach(0, 1, 0);
        BlockHitResult floor = level.clip(new ClipContext(pos.add(0, 0.05, 0), pos.add(0, -h - 0.02, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
        if (floor.getType() == HitResult.Type.BLOCK && !floor.isInside() && floor.getDirection() == Direction.UP) {
            touch();
            pos = new Vec3(pos.x, floor.getLocation().y + h, pos.z);
            if (vel.y < 0) vel = new Vec3(vel.x, 0, vel.z);
            vel = new Vec3(vel.x * 0.72, vel.y, vel.z * 0.72);
            if (vel.length() < 0.11) settle(floor.getLocation(), level);
            else spin.mul(0.80f);
        }
        if (pos.y < level.getMinBuildHeight() - 20) ttl = 0;
    }

    private void bounce(ClientLevel level, BlockHitResult hit, Vec3 n, double force) {
        bounces++;
        // al rodar gira en el sentido en que avanza
        Vec3 roll = n.cross(vel).scale(0.9);
        spin.set((float) roll.x, (float) roll.y, (float) roll.z).add((RND.nextFloat() - 0.5f) * 0.3f, (RND.nextFloat() - 0.5f) * 0.3f, (RND.nextFloat() - 0.5f) * 0.3f);
        if (force < 0.16) return;
        float big = Math.max(half[0], Math.max(half[1], half[2]));
        if (bounces <= 3) Stains.splat(level, hit.getLocation(), hit.getDirection(), Mth.clamp(big * 1.7f * (0.6f + (float) force), 0.14f, 0.9f), kind);
        if (bounces <= 2) {
            Drops.spray(hit.getLocation().add(n.scale(0.05)), n, 1.1, 0.16 + force * 0.25, (3 + big * 9) * flow, 0.045f, kind);
            if (big > 0.12f) level.playLocalSound(pos.x, pos.y, pos.z, ModRegistry.S_SPLAT.get(), SoundSource.PLAYERS, Math.min(0.8f, 0.2f + (float) force * 0.5f), 0.9f + RND.nextFloat() * 0.5f, false);
        }
    }

    /** Se acomoda sobre la cara más cercana al suelo, de preferencia acostado. */
    private void settle(Vec3 floor, ClientLevel level) {
        t2q.set(rot).conjugate();
        t1.set(0, 1, 0).rotate(t2q);
        float[] u = {t1.x, t1.y, t1.z};
        int best = 0;
        float score = -1;
        for (int i = 0; i < 3; i++) {
            float s = Math.abs(u[i]) * (float) Math.pow(1f / half[i], 0.6);
            if (s > score) {
                score = s;
                best = i;
            }
        }
        float sg = u[best] >= 0 ? 1 : -1;
        t1.set(best == 0 ? sg : 0, best == 1 ? sg : 0, best == 2 ? sg : 0).rotate(rot);
        Quaternionf to = new Quaternionf().rotationTo(t1, t2.set(0, 1, 0)).mul(rot).normalize();
        float off = t1.y;
        rot.slerp(to, 0.42f);
        spin.mul(0.3f);
        vel = vel.scale(0.6);
        if (off > 0.9995f) {
            rot.set(to);
            resting = true;
            pos = new Vec3(pos.x, floor.y + half[best], pos.z);
            if (!stained) {
                stained = true;
                float big = (float) Math.sqrt(half[(best + 1) % 3] * half[(best + 2) % 3]);
                Stains.pool(level, floor, Mth.clamp(big * 2.6f, 0.16f, 1.7f), 16, kind, ttl);
            }
        }
    }

    private void topple(ClientLevel level, LocalPlayer who) {
        // si estaba en el aire, primero cae de pie
        BlockHitResult under = level.clip(new ClipContext(pivot.add(0, 0.3, 0), pivot.add(0, -0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
        if (under.getType() == HitResult.Type.MISS) {
            vel = new Vec3(0, Math.max(-1.2, vel.y - 0.06), 0);
            pivot = pivot.add(vel);
        } else {
            vel = Vec3.ZERO;
            pivot = new Vec3(pivot.x, Math.max(under.getLocation().y, pivot.y - 0.3), pivot.z);
        }
        if (stand > 0) {
            stand--;
            // se tambalea
            tip = (float) (Math.sin(age * 0.45) * 0.035);
        } else {
            if (tip < 0.02f) tip = 0.02f;
            tipSpeed += 0.018f + 0.05f * (float) Math.sin(tip);
            tip += tipSpeed;
            float end = (float) (Math.PI / 2);
            if (tip >= end) {
                tip = end;
                if (!thud) {
                    thud = true;
                    touch();
                    level.playLocalSound(pos.x, pos.y, pos.z, ModRegistry.S_SPLAT.get(), SoundSource.PLAYERS, 0.8f, 0.75f, false);
                    Stains.pool(level, pivot.add(arm.y * tipDir.x, 0.0, arm.y * tipDir.z), (1.1f + half[0]) * (flow < 0.5f ? 0.55f : 1f), 20, kind, ttl);
                }
                place(end);
                if (tipSpeed > 0) tipSpeed = 0;
                resting = true;
                stand = -1;
                return;
            }
        }
        place(tip);
    }

    /** Gira alrededor de los pies; al final queda acostado sobre su espalda y no hundido en el piso. */
    private void place(float a) {
        Vector3f ax = new Vector3f((float) tipDir.z, 0, (float) -tipDir.x);
        Quaternionf q = new Quaternionf().rotationAxis(a, ax.x, ax.y, ax.z);
        rot.set(new Quaternionf(q).mul(upright)).normalize();
        t1.set((float) arm.x, (float) arm.y, (float) arm.z).rotate(q);
        pos = pivot.add(t1.x, t1.y, t1.z);
        float low = reach(0, 1, 0);
        if (pos.y - low < pivot.y) pos = new Vec3(pos.x, pivot.y + low, pos.z);
    }

    private void swirl() {
        if (Drops.vortex == null) return;
        double dx = Drops.vortex.x - pos.x, dz = Drops.vortex.z - pos.z, d = Math.sqrt(dx * dx + dz * dz);
        if (d > Drops.vortexRadius || Math.abs(pos.y - Drops.vortex.y - 3) > 6 || d < 0.05) return;
        // otra vez en el aire: la cuenta empieza de nuevo cuando caiga
        if (pos.y > Drops.vortex.y + 1.2) {
            down = false;
            ttl = AIR;
        }
        double k = 1 - d / (Drops.vortexRadius + 0.5), w = 0.35 + 0.8 * k;
        dx /= d;
        dz /= d;
        // cada pedazo busca su altura dentro del embudo
        double want = Drops.vortex.y + 1.2 + seed * 0.42, h = Math.max(0, (pos.y - Drops.vortex.y) / 6.8), r = (d - 0.9 - 2.4 * h * h) * 0.18;
        vel = vel.lerp(new Vec3(-dz * w + dx * r, Mth.clamp((want - pos.y) * 0.10, -0.25, 0.30) + 0.05, dx * w + dz * r), 0.26);
        spin.lerp(new Vector3f(0.25f, 0.35f, 0.15f), 0.1f);
    }

    private void gush() {
        if (wound <= 0) return;
        wound--;
        float left = wound / (float) woundMax;
        // late como el corazón: fuerte, y cada vez menos
        float beat = 0.35f + 0.65f * (float) Math.pow(Math.abs(Math.sin(age * 0.30)), 1.5);
        t1.set(woundAt).rotate(rot);
        t2.set(woundDir).rotate(rot);
        Vec3 at = pos.add(t1.x, t1.y, t1.z), d = new Vec3(t2.x, t2.y, t2.z);
        double f = woundForce * beat * (0.25 + 0.75 * left);
        if (age % (flow < 0.5f ? 5 : 2) == 0) Drops.jet(at, d.scale(f).add(Drops.ball(f * 0.22)), 0.03, 4 + RND.nextInt(3), 0.075f * (0.5f + 0.5f * left), kind);
        Drops.spray(at, d, 0.5, f * 0.8, 1.6 * left * flow, 0.045f, kind);
    }

    // ------------------------------------------------------------------ dibujo

    void render(PoseStack ps, MultiBufferSource buffers, Vec3 cam, float pt) {
        float left = ttl - pt;
        float sink = left < SINK ? (1f - left / SINK) * 2.1f * Math.min(half[0], Math.min(half[1], half[2])) : 0f;
        Quaternionf q = new Quaternionf(rotO).slerp(rot, pt);
        float x = (float) (Mth.lerp(pt, old.x, pos.x) - cam.x), y = (float) (Mth.lerp(pt, old.y, pos.y) - cam.y) - sink, z = (float) (Mth.lerp(pt, old.z, pos.z) - cam.z);
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(q);
        for (Poly p : polys) emit(p, ps.last().pose(), ps.last().normal(), buffers, kind == Blood.LAVA && p.type == null ? 0xF000F0 : light, 0xFFFFFF);
        ps.popPose();
    }

    /** Un polígono de varios lados se manda como cuadriláteros. */
    static void emit(Poly p, Matrix4f m, Matrix3f n, MultiBufferSource buffers, int light, int tint) {
        VertexConsumer vc = buffers.getBuffer(p.type instanceof RenderType t ? t : MEAT);
        int c = p.count(), r = (p.rgb >> 16 & 255) * (tint >> 16 & 255) / 255, g = (p.rgb >> 8 & 255) * (tint >> 8 & 255) / 255, b = (p.rgb & 255) * (tint & 255) / 255;
        for (int k = 1; k < c - 1; k += 2) {
            vertex(vc, m, n, p, 0, r, g, b, light);
            vertex(vc, m, n, p, k, r, g, b, light);
            vertex(vc, m, n, p, k + 1, r, g, b, light);
            vertex(vc, m, n, p, Math.min(k + 2, c - 1), r, g, b, light);
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, Poly p, int i, int r, int g, int b, int light) {
        int k = i * 5;
        vc.vertex(m, p.v[k], p.v[k + 1], p.v[k + 2]).color(r, g, b, 255).uv(p.v[k + 3], p.v[k + 4]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, p.nx, p.ny, p.nz).endVertex();
    }
}
