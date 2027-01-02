package com.telequinesis.fx;

import java.util.Random;

/** Metal en movimiento: lo que vuela, se clava, llueve, encierra o protege. */
public final class MetalFx {
    public static final int STEEL = 0xD6DBE2, DARK = 0xB4BAC4, SCRAP = 0xB9BDC4;
    /** Lo que se queda clavado antes de deshacerse, en ticks. */
    private static final int STAY = 58, FADE = 8;

    private MetalFx() {}

    static float ease(double t) {
        t = t < 0 ? 0 : t > 1 ? 1 : t;
        return (float) (t * t * (3 - 2 * t));
    }

    /** Avance a jalones, igual que el cuerpo de quien lo hace. */
    static float pulls(double u, int n) {
        if (u <= 0) return 0;
        if (u >= 1) return 1;
        double x = u * n, i = Math.floor(x), q = x - i;
        double step = q < 0.45 ? ease(q / 0.45) : 1 - 0.12 * ease((q - 0.45) / 0.55);
        return (float) Math.min(1, (i + step) / n);
    }

    private static V3 flat(double a) {
        return new V3(Math.sin(a), 0, Math.cos(a));
    }

    private static V3 ball(Random r, double k) {
        return new V3((r.nextDouble() * 2 - 1) * k, (r.nextDouble() * 2 - 1) * k, (r.nextDouble() * 2 - 1) * k);
    }

    /** Dibuja una pieza que apunta hacia {@code d}. */
    static void piece(FxCanvas c, Mesh m, V3 p, V3 d, V3 up, double size, int tint, float light) {
        V3 z = d.norm(), y = up.sub(z.mul(up.dot(z)));
        y = y.len() < 1.0e-4 ? z.side() : y.norm();
        c.mesh(m, p, y.cross(z), y, z, size, tint, light);
    }

    /** Un puñito de tierra donde sale cada pieza. */
    static void sprout(FxWorld w, V3 at) {
        Random r = w.random();
        int m = w.groundMaterial(at.x, at.y + 0.2, at.z);
        if (m < 0) return;
        float l = w.light(at.x, at.y + 0.6, at.z);
        int dust = Palette.mix(0, w.groundColor(at.x, at.y + 0.2, at.z), 0.3f + 0.7f * l);
        w.add(new Shapes.Puff(16 + r.nextInt(8), at.add(0, 0.1, 0), new V3(0, 0.05, 0), 0.18f, 0.55f, dust, 0.42f, r.nextFloat() * 6.28f, 0.002f, true));
        for (int i = 0; i < 2; i++) w.add(new Shapes.Chunk(36, at.add(0, 0.08, 0), new V3((r.nextDouble() - 0.5) * 0.2, 0.16 + r.nextDouble() * 0.16, (r.nextDouble() - 0.5) * 0.2), 0.03f + r.nextFloat() * 0.035f, m, l, at.y, r));
    }

    /** El piso revienta donde sale algo grande: tierra para arriba, polvo y chispas. */
    public static void burst(FxWorld w, V3 at, int n) {
        for (int i = 0; i < n; i++) sprout(w, at.add(ball(w.random(), 0.3).x, 0, ball(w.random(), 0.3).z));
        int m = w.groundMaterial(at.x, at.y + 0.2, at.z);
        Random r = w.random();
        float l = w.light(at.x, at.y + 0.6, at.z);
        for (int i = 0; i < n && m >= 0; i++) w.add(new Shapes.Chunk(44, at.add(0, 0.1, 0), new V3((r.nextDouble() - 0.5) * 0.5, 0.25 + r.nextDouble() * 0.35, (r.nextDouble() - 0.5) * 0.5), 0.07f + r.nextFloat() * 0.09f, m, l, at.y, r));
        sparks(w, at.add(0, 0.2, 0), V3.UP, 2, 0.3);
    }

    /** Se clavó: chispas, polvo y una vibración. */
    static void stick(FxWorld w, V3 at, V3 dir, boolean big) {
        Random r = w.random();
        sparks(w, at.mad(dir, -0.1), dir.mul(-1), big ? 12 : 3, big ? 0.42 : 0.24);
        int dust = Palette.mix(0, w.groundColor(at.x, at.y, at.z), 0.3f + 0.7f * w.light(at.x, at.y + 0.5, at.z));
        for (int i = 0; i < (big ? 7 : 1); i++) w.add(new Shapes.Puff(14 + r.nextInt(10), at.mad(dir, -0.15), dir.mul(-0.05).add(ball(r, big ? 0.10 : 0.03)), 0.16f, big ? 0.9f : 0.42f, dust, 0.42f, r.nextFloat() * 6.28f, 0.002f, true));
        if (big) w.crack(at.x, at.y - 0.3, at.z, 2.0, 1f);
    }

    /** Chispas de metal contra metal. */
    public static void sparks(FxWorld w, V3 at, V3 out, int n, double speed) {
        Random r = w.random();
        for (int i = 0; i < n; i++) {
            V3 v = out.mul(speed * (0.4 + r.nextDouble())).add(ball(r, speed * 0.7));
            w.add(new Shapes.Mote(6 + r.nextInt(7), at, v, FxCanvas.STREAK, 0.018f, 0.006f, 0xFFF3D0, 0xFF9A3C, 0.95f).stretch(0.7f).drag(0.88f).gravity(0.02f));
        }
    }

    // ------------------------------------------------------------------ disparos

    /** Una pieza aventada: vuela derecha, se clava y ahí se queda un par de segundos. */
    public static final class Flyer extends Fx {
        public final int shape;
        private final int variant, tint;
        private final float size, turn;
        private final V3 from, dir, start;
        private final double len;
        private final boolean wall;
        private int stuck = -1;
        private Body body;
        private V3 rel, relDir;
        private float light = 1f;
        private final FxWorld w;

        public Flyer(int shape, int tint, float size, V3 from, V3 dir, double len, boolean wall, V3 start, FxWorld w) {
            super(900);
            this.shape = shape;
            this.tint = tint;
            this.size = size;
            this.from = from;
            this.dir = dir.norm();
            this.len = len;
            this.wall = wall;
            this.start = start == null ? from : start;
            this.w = w;
            variant = w.random().nextInt(64);
            turn = w.random().nextFloat() * 6.28f;
        }

        /** Le dio a alguien: se va con él. */
        public void hit(Body b, V3 at) {
            body = b;
            stuck = (int) age;
            V3 f = b.feet(1f);
            float yaw = b.yaw(1f);
            // que quede metida en el cuerpo, no flotando junto a él
            V3 in = at.mad(dir, Math.min(0.35, b.wide() * 0.35));
            rel = unturn(in.sub(f), yaw);
            relDir = unturn(dir, yaw);
            stick(w, at, dir, false);
        }

        private static V3 unturn(V3 v, float yaw) {
            return v.rot(V3.UP, Math.toRadians(yaw));
        }

        private static V3 turn(V3 v, float yaw) {
            return v.rot(V3.UP, -Math.toRadians(yaw));
        }

        private double length() {
            return shape == MetalPath.LANCE ? 3.6 * size : size;
        }

        /** Dónde va la punta (o el centro, si es el meteoro). */
        private V3 tip(float pt) {
            double s = Math.min(len, MetalPath.travelled(shape, Math.max(0, age + pt)));
            // sale de donde se estaba viendo y, antes de llegar, ya va por el camino que calculó el servidor
            float k = ease(s / Math.max(0.1, Math.min(len, 9)));
            V3 p = from.mad(dir, s);
            return k >= 1 ? p : start.mad(dir, s).lerp(p, k);
        }

        private boolean gone;

        /** Ya se acabó y no falta nada por saber de ella. */
        public boolean gone() {
            return gone;
        }

        @Override
        public boolean tick() {
            boolean live = step();
            gone = !live;
            return live;
        }

        private boolean step() {
            super.tick();
            V3 p = stuck >= 0 && body == null ? from.mad(dir, len) : tip(0f);
            if (((int) age & 3) == 1) light = w.light(p.x - dir.x * 0.4, p.y - dir.y * 0.4 + 0.2, p.z - dir.z * 0.4);
            if (shape == MetalPath.METEOR && stuck < 0) trail(p);
            if (stuck < 0 && MetalPath.travelled(shape, age) >= len) {
                // el meteoro no se clava: revienta, y de eso se encarga el aviso del servidor
                if (!wall || shape == MetalPath.METEOR) return false;
                stuck = (int) age;
                stick(w, from.mad(dir, len), dir, shape == MetalPath.LANCE);
            }
            if (body != null && !body.here()) {
                // el cuerpo ya no está: lo que traía clavado cae
                w.add(new Loose(shape, variant, tint, size, place(1f), new V3(0, 0.05, 0), dir, w));
                return false;
            }
            return stuck < 0 || age - stuck < STAY + FADE;
        }

        private void trail(V3 p) {
            Random r = w.random();
            for (int i = 0; i < 2; i++) {
                V3 q = p.add(ball(r, MetalPath.METEOR_RADIUS * size * 0.6));
                w.add(new Shapes.Puff(18 + r.nextInt(14), q, dir.mul(-0.05), 0.8f * size, 2.2f * size, 0x6E6A66, 0.34f, r.nextFloat() * 6.28f, 0.004f, (i & 1) == 0));
            }
            if (((int) age & 3) == 0) w.add(new Loose(MetalPath.BLADE, r.nextInt(5), SCRAP, 0.5f, p.add(ball(r, 1.6)), dir.mul(0.1), dir, w));
        }

        private V3 place(float pt) {
            if (body != null) return body.feet(pt).add(turn(rel, body.yaw(pt)));
            return tip(pt);
        }

        @Override
        public void render(FxCanvas c, float pt) {
            double L = length();
            if (shape == MetalPath.METEOR) {
                V3 p = tip(pt);
                float t = (age + pt) * 0.03f;
                V3 axis = dir.side(), y = V3.UP.rot(axis, -t), z = axis.cross(y);
                c.mesh(Metal.METEOR, p, axis, y, z, MetalPath.METEOR_RADIUS * size, SCRAP, 0.35f + 0.65f * light);
                return;
            }
            V3 d = body != null ? turn(relDir, body.yaw(pt)) : dir, p = place(pt);
            float left = stuck < 0 ? 1f : Math.min(1f, (stuck + STAY + FADE - age - pt) / FADE);
            if (left <= 0) return;
            double in = 0;
            if (stuck >= 0) {
                float s = age + pt - stuck;
                in = (shape == MetalPath.LANCE ? 0.24 : 0.30) * L * Math.min(1, s / 1.2);
                // se queda vibrando
                double q = Math.sin(s * 2.7) * 0.16 * Math.exp(-s * 0.30);
                d = d.rot(d.side(), q);
            }
            V3 o = p.mad(d, in - L * 0.5);
            Mesh m = shape == MetalPath.LANCE ? Metal.LANCE : Swarm.mesh(shape, variant);
            piece(c, m, o, d, d.side().rot(d, turn + (stuck < 0 ? (age + pt) * 0.5 : stuck * 0.5)), L * left, tint, light);
        }
    }

    /** Pieza suelta: cae, rebota tantito y se va a los dos segundos. */
    public static final class Loose extends Fx {
        private final Mesh mesh;
        private final int tint;
        private final float size, light;
        private V3 p, o, v, d;
        private final V3 axis;
        private float turn, turnO, spin;
        private final double floor;
        private float end;
        private boolean down;

        public Loose(int shape, int variant, int tint, float size, V3 p, V3 v, V3 d, FxWorld w) {
            this(shape == MetalPath.LANCE ? Metal.LANCE : shape == MetalPath.METEOR ? Metal.SLAB[variant % 3] : Swarm.mesh(shape, variant), tint, shape == MetalPath.LANCE ? size * 3.6f : size, p, v, d, w);
        }

        Loose(Mesh mesh, int tint, float size, V3 p, V3 v, V3 d, FxWorld w) {
            super(200);
            Random r = w.random();
            this.mesh = mesh;
            this.tint = tint;
            this.size = size;
            this.p = this.o = p;
            this.v = v;
            this.d = d.norm();
            this.axis = this.d.side();
            this.spin = (r.nextFloat() - 0.5f) * 0.7f;
            this.light = w.light(p.x, p.y + 0.3, p.z);
            this.floor = w.groundY(p.x, p.y, p.z);
            this.end = 200;
        }

        @Override
        public boolean tick() {
            o = p;
            turnO = turn;
            v = new V3(v.x * 0.98, v.y * 0.98 - 0.05, v.z * 0.98);
            p = p.add(v);
            turn += spin;
            double low = floor + 0.05;
            if (p.y < low && v.y <= 0) {
                p = new V3(p.x, low, p.z);
                if (!down) {
                    down = true;
                    end = Math.min(end, age + Shapes.Chunk.floorLife);
                }
                // termina acostada
                V3 lie = d.rot(axis, turn);
                d = new V3(lie.x, 0, lie.z).len() < 0.05 ? new V3(1, 0, 0) : new V3(lie.x, lie.y * 0.25, lie.z).norm();
                turn = turnO = 0;
                spin *= -0.3f;
                v = v.y < -0.16 ? new V3(v.x * 0.5, -v.y * 0.28, v.z * 0.5) : V3.ZERO;
                if (v == V3.ZERO) spin = 0;
            }
            return super.tick() && age < end;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float k = Math.min(1f, (end - age - pt) / 8f);
            if (k <= 0) return;
            V3 z = d.rot(axis, turnO + (turn - turnO) * pt);
            piece(c, mesh, o.lerp(p, pt), z, V3.UP, size * k, tint, light);
        }
    }

    /** Vuela del suelo a un punto que se mueve, cada vez más rápido. */
    private static final class Feeder extends Fx {
        private final V3 from, bend;
        private final Mesh mesh;
        private final float size, seed, light;
        private final Meteor to;

        Feeder(float life, V3 from, Mesh mesh, float size, Meteor to, FxWorld w) {
            super(life);
            this.from = from;
            this.mesh = mesh;
            this.size = size;
            this.to = to;
            this.seed = w.random().nextFloat() * 6.28f;
            this.bend = ball(w.random(), 2.4);
            this.light = w.light(from.x, from.y + 0.6, from.z);
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt), k = t * t * (0.4f + 0.6f * t);
            V3 p = from.lerp(to.at(pt), k).mad(bend, Math.sin(Math.PI * k)).add(0, 1.2 * Math.sin(Math.PI * Math.min(1, t * 1.3)) * (1 - t), 0);
            double a = seed + (age + pt) * 0.35;
            V3 z = new V3(Math.cos(a), Math.sin(a * 0.7), Math.sin(a)).norm();
            piece(c, mesh, p, z, z.side().rot(z, a), size * Math.min(1, t * 6), SCRAP, light);
        }
    }

    // ------------------------------------------------------------------ lluvia

    /** Sube el metal de todo el terreno, se queda un momento arriba y cae de punta. */
    public static final class Rain extends Fx {
        private final V3 c;
        private final double high;
        private final FxWorld w;
        private final V3[] ground = new V3[MetalPath.RAIN_COUNT], sky = new V3[MetalPath.RAIN_COUNT], to = new V3[MetalPath.RAIN_COUNT];
        private final float[] seed = new float[MetalPath.RAIN_COUNT], size = new float[MetalPath.RAIN_COUNT];
        private final boolean[] done = new boolean[MetalPath.RAIN_COUNT];
        private final int[] victim = new int[MetalPath.RAIN_COUNT];
        private Body[] bodies = {};
        private int fall = -1;
        private final float light;

        public Rain(V3 c, double radius, double high, int seed, FxWorld w) {
            super(MetalPath.RAIN_UP + MetalPath.RAIN_HANG + 40);
            this.c = c;
            this.high = Math.max(1.2, high);
            this.w = w;
            light = w.light(c.x, c.y + 1, c.z);
            Random r = new Random(seed);
            for (int i = 0; i < ground.length; i++) {
                double a = i * 2.39996 + r.nextDouble() * 0.5, q = radius * Math.sqrt((i + 0.6) / ground.length);
                double x = c.x + Math.cos(a) * q, z = c.z + Math.sin(a) * q;
                ground[i] = new V3(x, w.groundY(x, c.y + 2.5, z), z);
                sky[i] = new V3(x + (r.nextDouble() - 0.5) * 1.4, c.y + this.high * (0.90 + 0.10 * r.nextDouble()) + (this.high > 8 ? r.nextDouble() * 2.4 - 1.2 : 0), z + (r.nextDouble() - 0.5) * 1.4);
                this.seed[i] = r.nextFloat() * 6.28f;
                size[i] = 1.7f + r.nextFloat() * 0.8f;
                victim[i] = -1;
            }
        }

        private static double late(int i) {
            return i * 7 % 12 * 0.45;
        }

        /** Ya se sabe a quién le toca: se viene abajo. */
        public void fall(Body[] who) {
            bodies = who;
            fall = (int) age;
            int each = MetalPath.rainEach(who.length);
            Random r = w.random();
            for (int i = 0; i < to.length; i++) {
                if (who.length > 0 && i < who.length * each) {
                    victim[i] = i % who.length;
                } else {
                    double x = ground[i].x + (r.nextDouble() - 0.5) * 3, z = ground[i].z + (r.nextDouble() - 0.5) * 3;
                    to[i] = new V3(x, w.groundY(x, c.y + 2.5, z), z);
                }
            }
        }

        @Override
        public boolean tick() {
            super.tick();
            for (int i = 0; i < ground.length; i++) if (age == (int) late(i) + 1 && i % 2 == 0) sprout(w, ground[i]);
            if (fall < 0) return age < life;
            boolean any = false;
            for (int i = 0; i < to.length; i++) {
                if (done[i]) continue;
                if (age - fall < MetalPath.rainDelay(i) + MetalPath.RAIN_FALL) {
                    any = true;
                    continue;
                }
                done[i] = true;
                land(i);
            }
            return any;
        }

        private void land(int i) {
            V3 dir = new V3(0, -1, 0);
            Body b = victim[i] < 0 ? null : bodies[victim[i]];
            V3 at = target(i, 1f);
            Flyer f = new Flyer(MetalPath.BLADE, STEEL, size[i], at.add(0, 2, 0), dir, 2, true, null, w);
            f.age = 5;
            if (b != null && b.here()) {
                f.hit(b, at);
            } else {
                f.stuck = 5;
                stick(w, at, dir, false);
                if (i % 3 == 0) w.crack(at.x, at.y - 0.5, at.z, 0.9, 0.7f);
            }
            w.add(f);
        }

        private V3 target(int i, float pt) {
            if (victim[i] >= 0) {
                Body b = bodies[victim[i]];
                if (b.here()) return b.feet(pt).add(0, b.tall() * 0.80, 0);
                if (to[i] == null) to[i] = ground[i];
            }
            return to[i];
        }

        @Override
        public void render(FxCanvas cv, float pt) {
            float t = age + pt;
            for (int i = 0; i < ground.length; i++) {
                if (done[i]) continue;
                double u = (t - late(i)) / (MetalPath.RAIN_UP - 5);
                if (u <= 0) continue;
                double e = 1 - Math.pow(1 - Math.min(1, u), 2.6), bob = Math.sin(t * 0.22 + seed[i]) * 0.14;
                V3 p = ground[i].add(0, -0.4, 0).lerp(sky[i], e).add(0, bob * e, 0);
                // de subida gira; arriba voltea la punta hacia el suelo
                float flip = ease((t - MetalPath.RAIN_UP + 6) / 9.0);
                V3 side = flat(seed[i]);
                V3 d = V3.UP.rot(side, Math.PI * flip + Math.sin(t * 0.35 + seed[i]) * 0.22 * (1 - flip));
                double spin = seed[i] + t * 0.30;
                if (fall >= 0) {
                    double q = (t - fall - MetalPath.rainDelay(i)) / MetalPath.RAIN_FALL;
                    if (q > 0) {
                        q = Math.min(1, q);
                        V3 end = target(i, pt).add(0, size[i] * 0.5, 0), aim = end.sub(p);
                        p = p.lerp(end, Math.pow(q, 1.7));
                        d = d.lerp(aim.norm(), ease(q * 3)).norm();
                    }
                }
                piece(cv, Metal.BLADE[i % 5], p, d, d.side().rot(d, spin), size[i], STEEL, Math.min(1f, light + 0.1f));
            }
        }
    }

    // ------------------------------------------------------------------ prisión

    /** Barrotes que suben alrededor de alguien y dos aros que los aprietan. */
    public static final class Cage extends Fx {
        private final Body b;
        private float a, aO;
        private boolean open;
        private final FxWorld w;
        private float light = 1f;
        /** Se abrió porque ya no hay nadie adentro. */
        private V3 last;

        public Cage(Body b, FxWorld w) {
            super(1.0e9f);
            this.b = b;
            this.w = w;
            last = b.feet(1f);
            V3 g = new V3(last.x, w.groundY(last.x, last.y + 0.4, last.z), last.z);
            for (int i = 0; i < 6; i++) sprout(w, g.mad(flat(i * 1.047), b.wide() * 0.5 + 0.4));
            w.crack(g.x, g.y - 0.5, g.z, 1.3, 0.7f);
        }

        public void open() {
            open = true;
        }

        @Override
        public boolean tick() {
            age++;
            aO = a;
            if (!b.here()) open = true;
            else last = b.feet(1f);
            a = Math.max(0f, Math.min(1f, a + (open ? -0.14f : 0.125f)));
            if (!open && a >= 1f && aO < 1f) sparks(w, last.add(0, b.tall() * 0.5, 0).mad(flat(age), b.wide() * 0.5 + 0.4), flat(age), 6, 0.2);
            if (((int) age & 7) == 1) light = w.light(last.x, last.y + 0.8, last.z);
            return !open || a > 0f;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float k = aO + (a - aO) * pt, up = ease(k * 1.35), shut = ease((k - 0.6) / 0.4), t = age + pt;
            if (k <= 0) return;
            double r = Math.max(b.wide() * 0.5 + 0.42, b.tall() * 0.40), h = b.tall() * 0.5 + 0.34;
            V3 o = (b.here() ? b.feet(pt) : last).add(0, b.tall() * 0.5, 0), low = o.add(0, -(1 - up) * (2 * h + 0.3), 0);
            double turn = t * 0.012;
            V3 x = flat(turn + Math.PI / 2), z = flat(turn);
            // tiembla un poco: alguien está empujando desde adentro
            double j = shut * 0.012;
            low = low.add(Math.sin(t * 2.3) * j, 0, Math.cos(t * 2.9) * j);
            c.mesh(Metal.BARS, low, x.mul(r), V3.UP.mul(h), z.mul(r), DARK, light, 1f);
            if (shut <= 0) return;
            for (int i = 0; i < 2; i++) {
                double s = (i == 0 ? 1 : -1) * t * 0.05, tilt = 0.30 * (i == 0 ? 1 : -1);
                V3 axis = flat(s + i * 1.4), y = V3.UP.rot(axis, tilt), rx = axis, rz = rx.cross(y);
                double q = r * (1.10 + 0.9 * (1 - shut));
                c.mesh(Metal.RING, o.add(0, (i == 0 ? 0.28 : -0.28) * h, 0), rx.mul(q), y.mul(1), rz.mul(q), STEEL, light, 1f);
            }
        }
    }

    // ------------------------------------------------------------------ tres láminas gruesas

    /**
     * Tres láminas que salen del piso y se cierran como capullo.
     *
     * @param up   0..1 qué tanto han salido
     * @param shut 0..1 qué tan cerradas están
     */
    public static void plates(FxCanvas c, V3 foot, double r, double h, float up, float shut, double turn, float alpha, float light) {
        if (up <= 0.01f) return;
        double lean = (1 - shut) * 0.62;
        for (int i = 0; i < 3; i++) {
            V3 out = flat(turn + i * Math.PI * 2 / 3), side = V3.UP.cross(out), y = V3.UP.rot(side, lean), z = out.rot(side, lean);
            c.mesh(Metal.PLATE, foot.mad(out, r).mad(y, -(1 - up) * (h + 0.2)), side.mul(r), y.mul(h), z.mul(r), i == 0 ? STEEL : i == 1 ? 0xCBD0D8 : 0xC2C8D1, light, alpha);
        }
    }

    /** Las láminas encierran a alguien, lo prensan a jalones y se lo llevan para abajo. */
    public static final class Press extends Fx {
        private final Body b;
        private final V3 foot;
        private final double r0, h0;
        private final float turn;
        private int sink = -1, open = -1;
        private final FxWorld w;
        private float light;
        private int beat;

        public Press(Body b, V3 foot, FxWorld w) {
            super(400);
            this.b = b;
            this.foot = foot;
            this.w = w;
            r0 = Math.max(b.wide() * 0.5 + 0.62, b.tall() * 0.46);
            h0 = b.tall() + 0.75;
            turn = w.random().nextFloat() * 6.28f;
            light = w.light(foot.x, foot.y + 0.8, foot.z);
            for (int i = 0; i < 9; i++) sprout(w, foot.mad(flat(i * 0.698), r0));
            w.crack(foot.x, foot.y - 0.5, foot.z, r0 + 0.9, 0.9f);
        }

        /** Ya no hay a quién apretar: se hunden. */
        public void sink() {
            if (sink < 0 && open < 0) sink = (int) age;
        }

        /** Aguantó: se abren y se meten vacías. */
        public void open() {
            if (open < 0) open = (int) age;
        }

        private float crush(float t) {
            return pulls((t - MetalPath.PRESS_CLOSE) / (MetalPath.PRESS_LEN - MetalPath.PRESS_CLOSE), 3);
        }

        @Override
        public boolean tick() {
            super.tick();
            if (((int) age & 7) == 1) light = w.light(foot.x, foot.y + 0.8, foot.z);
            int n = (int) Math.floor(crush(age) * 3 + 0.02);
            if (n > beat && open < 0) {
                beat = n;
                double q = r0 * (1 - 0.45 * crush(age));
                for (int i = 0; i < 3; i++) sparks(w, foot.mad(flat(turn + i * 2.094 + 1.047), q).add(0, h0 * 0.5, 0), flat(turn + i * 2.094 + 1.047), 3, 0.2);
            }
            if (sink >= 0) {
                if (age - sink == 3) {
                    int dust = Palette.mix(0, w.groundColor(foot.x, foot.y + 0.2, foot.z), 0.3f + 0.7f * light);
                    for (int i = 0; i < 10; i++) w.add(new Shapes.Puff(22, foot.mad(flat(i * 0.628), r0 * 0.7).add(0, 0.1, 0), flat(i * 0.628).mul(0.07), 0.3f, 0.95f, dust, 0.42f, i, 0.002f, true));
                }
                return age - sink < MetalPath.PRESS_SINK;
            }
            if (open >= 0) return age - open < 14;
            // si el aviso no llega, no se queda ahí para siempre
            return age < MetalPath.PRESS_LEN + 30;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = age + pt, up = ease(t / MetalPath.PRESS_RISE), shut = ease((t - 5) / (MetalPath.PRESS_CLOSE - 5)), q = crush(t);
            double y = 0, r = r0 * (1 - 0.45 * q), h = h0 * (1 - 0.30 * q);
            if (sink >= 0) {
                float s = (t - sink) / MetalPath.PRESS_SINK;
                y = -(h + 0.3) * s * s * (1.6 - 0.6 * s);
            }
            if (open >= 0) {
                float s = (t - open) / 14f;
                shut = 1 - ease(s * 2.2);
                up = 1 - ease((s - 0.35) / 0.65);
                r = r0 * (0.55 + 0.45 * ease(s * 3));
                h = h0 * (0.70 + 0.30 * ease(s * 3));
            }
            double j = q > 0 && q < 1 && sink < 0 && open < 0 ? 0.022 : 0;
            plates(c, foot.add(Math.sin(t * 5.1) * j, y, Math.cos(t * 6.3) * j), r, h, up, shut, turn, 1f, light);
        }
    }

    // ------------------------------------------------------------------ meteoro

    /** La bola que se va formando arriba. */
    public static final class Meteor {
        private V3 p, o;
        private float r, rO, turn;
        private int age;
        private final FxWorld w;
        private float light = 1f;

        /** Ya no cabe más abajo de un techo. */
        private final boolean roof;

        public Meteor(V3 at, boolean roof, FxWorld w) {
            p = o = at;
            this.roof = roof;
            this.w = w;
        }

        V3 at(float pt) {
            return o.lerp(p, pt);
        }

        public V3 where() {
            return p;
        }

        public double radius() {
            return MetalPath.meteorRadius(age, roof);
        }

        /** Crece mientras exista. */
        public void tick(V3 goal, V3 feet) {
            age++;
            o = p;
            rO = r;
            p = p.lerp(goal, 0.16);
            r = (float) radius();
            if ((age & 7) == 1) light = w.light(p.x, p.y, p.z);
            if (age > MetalPath.METEOR_TICKS) {
                if (age % 9 == 0) sparks(w, p.add(ball(w.random(), r * 0.8)), new V3(0, -1, 0), 2, 0.12);
                if (roof) return;
            }
            // el metal viene de todo el terreno alrededor
            Random q = w.random();
            for (int i = 0; i < 2; i++) {
                double a = q.nextDouble() * 6.28, d = 2 + q.nextDouble() * (9 + r), x = feet.x + Math.cos(a) * d, z = feet.z + Math.sin(a) * d;
                V3 g = new V3(x, w.groundY(x, feet.y + 2, z), z);
                if (i == 0) sprout(w, g);
                w.add(new Feeder(15 + q.nextInt(8), g, q.nextInt(3) == 0 ? Metal.SLAB[q.nextInt(3)] : Metal.BLADE[q.nextInt(5)], 0.45f + q.nextFloat() * 0.7f, this, w));
            }
        }

        public void render(FxCanvas c, float pt) {
            float k = rO + (r - rO) * pt, t = age + pt;
            if (k <= 0.05f) return;
            V3 q = at(pt), ax = flat(t * 0.004), y = V3.UP.rot(ax, t * 0.013), z = ax.cross(y);
            c.mesh(Metal.METEOR, q, ax, y, z, k, SCRAP, 0.3f + 0.7f * light);
            // placas que todavía no se acomodan
            for (int i = 0; i < 9; i++) {
                double a = i * 0.698 + t * 0.045 * ((i & 1) == 0 ? 1 : -1), b = Math.sin(i * 2.1 + t * 0.02) * 0.9, u = k * (1.18 + 0.10 * Math.sin(t * 0.08 + i));
                V3 n = new V3(Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b)), s = n.side();
                c.mesh(Metal.SLAB[i % 3], q.mad(n, u), s, n, s.cross(n), 0.20 * k + 0.06, SCRAP, 0.3f + 0.7f * light);
            }
        }

        /** Se deshace antes de tiempo. */
        public void burst() {
            Random q = w.random();
            for (int i = 0; i < 14; i++) w.add(new Loose(Metal.SLAB[i % 3], SCRAP, 0.3f + q.nextFloat() * 0.5f, p.add(ball(q, r * 0.7)), ball(q, 0.16), ball(q, 1).norm(), w));
        }
    }

    /** Impacto del meteoro: tiembla todo y sale fierro para todos lados. */
    public static void meteorHit(FxWorld w, V3 at, double hole) {
        Random r = w.random();
        float R = (float) hole, big = Math.max(0.6f, Math.min(3.2f, R / 5.6f));
        w.add(new Air.Shock(22, at, 0.6f, R * 2.9f, 1.5f, 0.36f));
        w.add(new Air.Shock(26, at, 0.4f, R * 1.9f, 1.1f, 0.22f).delay(3));
        V3 g = new V3(at.x, at.y + 0.1, at.z);
        w.add(new Air.Wave(26, g, V3.UP, 0.5f, R * 2.7f, 2.8f, 1.0f, 0.20f));
        float l = 0.3f + 0.7f * w.light(at.x, at.y + 3, at.z);
        int dust = Palette.mix(0, w.groundColor(at.x, at.y + 1, at.z), l);
        for (int i = 0; i < 54; i++) {
            V3 d = flat(i * 2.4).add(0, r.nextDouble() * 1.1, 0).norm();
            w.add(new Shapes.Puff(26 + r.nextInt(30), at.mad(d, 1 + r.nextDouble() * R * 0.5), d.mul((0.25 + r.nextDouble() * 0.75) * big), 0.9f * big, (2.4f + r.nextFloat() * 1.8f) * big, i % 3 == 0 ? Palette.mix(0, 0x8A8580, l) : dust, 0.5f, r.nextFloat() * 6.28f, 0.004f, (i & 1) == 0));
        }
        int m = w.groundMaterial(at.x, at.y + 1, at.z);
        double fy = w.groundY(at.x, at.y + 1, at.z);
        for (int i = 0; i < 44 && m >= 0; i++) {
            V3 d = flat(r.nextDouble() * 6.28);
            w.add(new Shapes.Chunk(80, at.mad(d, r.nextDouble() * R * 0.6).add(0, 0.6, 0), d.mul((0.1 + r.nextDouble() * 0.75) * big).add(0, 0.4 + r.nextDouble() * 0.7 * big, 0), (0.07f + r.nextFloat() * 0.17f) * big, m, l, fy, r));
        }
        for (int i = 0; i < 22; i++) {
            V3 d = flat(r.nextDouble() * 6.28);
            w.add(new Loose(i % 3 == 0 ? Metal.BLADE[i % 5] : Metal.SLAB[i % 3], SCRAP, 0.35f + r.nextFloat() * 0.65f, at.add(0, 0.8, 0), d.mul(0.15 + r.nextDouble() * 0.7).add(0, 0.45 + r.nextDouble() * 0.7, 0), ball(r, 1).norm(), w));
        }
        sparks(w, at.add(0, 0.6, 0), V3.UP, 34, 0.9);
        w.crack(at.x, at.y - 0.5, at.z, Math.min(9, R + 2), 1f);
    }

    // ------------------------------------------------------------------ escudo y láminas para volar

    /** Burbuja de aire duro con limaduras que le dan vueltas. */
    public static void shield(FxCanvas c, V3 o, double r, float k, boolean inside, float light) {
        if (k <= 0.02f) return;
        double q = r * (0.35 + 0.65 * k), t = c.time;
        if (!inside) Air.bubble(c, o, q, q, 28, 18, 0.26, 0.80f * k, 0.26f * k);
        for (int i = 0; i < 16; i++) {
            double a = i * 2.39996 + t * 0.045 * ((i & 1) == 0 ? 1 : -1), b = Math.asin(Math.max(-0.62, Math.min(0.95, 1 - 2 * (i + 0.5) / 16)));
            V3 n = new V3(Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b)), go = new V3(-Math.sin(a), 0.2 * Math.sin(t * 0.1 + i), Math.cos(a)).mul((i & 1) == 0 ? 1 : -1);
            piece(c, i % 3 == 0 ? Metal.BLADE[i % 5] : Metal.CHIP, o.mad(n, q * 0.985), go, n, (i % 3 == 0 ? 0.42 : 0.34) * k, STEEL, light);
        }
    }

    /**
     * Lo que lo sostiene en el aire: una lámina bajo los pies y otras más chicas que la siguen.
     *
     * @param up hacia dónde queda arriba según lo inclinado que va
     */
    public static void board(FxCanvas c, V3 sole, V3 up, V3 fwd, float k, float light) {
        if (k <= 0.02f) return;
        double t = c.time;
        V3 y = up.norm(), z = fwd.sub(y.mul(fwd.dot(y)));
        z = z.len() < 0.05 ? y.side() : z.norm();
        V3 x = y.cross(z);
        c.mesh(Metal.SLAB[0], sole.mad(y, -0.10 - 0.02 * Math.sin(t * 0.21)), x.mul(0.56 * k), y.mul(0.60 * k), z.mul(0.74 * k), DARK, light, 1f);
        for (int i = 0; i < 5; i++) {
            double a = i * 1.2566 + t * 0.055, q = 0.46 + 0.10 * Math.sin(t * 0.13 + i * 2), s = (0.17 + 0.06 * (i % 3)) * k;
            V3 n = y.rot(x, 0.20 * Math.sin(t * 0.17 + i)).rot(z, 0.20 * Math.cos(t * 0.15 + i * 1.7));
            V3 p = sole.mad(x, Math.cos(a) * q).mad(z, Math.sin(a) * q).mad(y, -0.30 - 0.12 * Math.sin(t * 0.11 + i * 1.3));
            c.mesh(Metal.SLAB[i % 3], p, x.mul(s), n.mul(s), z.mul(s), i % 2 == 0 ? STEEL : SCRAP, light, 1f);
        }
    }
}
