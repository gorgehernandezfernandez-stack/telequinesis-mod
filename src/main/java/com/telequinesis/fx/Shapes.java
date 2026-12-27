package com.telequinesis.fx;

/** Piezas sueltas con las que se arma cada efecto. */
public final class Shapes {
    private Shapes() {}

    /** Partícula luminosa. */
    public static final class Mote extends Fx {
        private V3 p, o, v;
        private final int cell, c0, c1;
        private final float s0, s1, alpha;
        private float drag = 0.94f, gravity, stretch, spin, rot;
        private V3 pull;
        private float pullForce, swirl;

        public Mote(float life, V3 p, V3 v, int cell, float s0, float s1, int c0, int c1, float alpha) {
            super(life);
            this.p = this.o = p;
            this.v = v;
            this.cell = cell;
            this.s0 = s0;
            this.s1 = s1;
            this.c0 = c0;
            this.c1 = c1;
            this.alpha = alpha;
        }

        public Mote drag(float d) { drag = d; return this; }
        public Mote gravity(float g) { gravity = g; return this; }
        /** Se estira en la dirección en que se mueve, como chispa. */
        public Mote stretch(float s) { stretch = s; return this; }
        public Mote spin(float r0, float s) { rot = r0; spin = s; return this; }
        /** Lo atrae un punto mientras gira alrededor. */
        public Mote pull(V3 to, float force, float swirl) { pull = to; pullForce = force; this.swirl = swirl; return this; }

        @Override
        public boolean tick() {
            o = p;
            if (pull != null) {
                V3 d = pull.sub(p);
                double n = d.len();
                if (n < 0.12) return false;
                d = d.mul(1 / n);
                v = v.mad(d, pullForce).mad(d.cross(V3.UP), swirl);
            }
            v = new V3(v.x * drag, v.y * drag - gravity, v.z * drag);
            p = p.add(v);
            rot += spin;
            return super.tick();
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt);
            V3 q = o.lerp(p, pt);
            float s = s0 + (s1 - s0) * t;
            float a = alpha * smooth(t * 8f) * smooth((1f - t) * 2.2f);
            int rgb = Palette.mix(c0, c1, t);
            if (stretch > 0f) {
                double sp = v.len();
                c.stretched(cell, q, v, s + sp * stretch, s, rgb, a);
            } else {
                c.billboard(cell, q, s, rot + spin * pt, rgb, a);
            }
        }
    }

    /** Nube de polvo o humo (no brilla). */
    public static final class Puff extends Fx {
        private V3 p, o, v;
        private final float s0, s1, alpha, spin, rot;
        private final int rgb, cell;
        private final float lift;

        public Puff(float life, V3 p, V3 v, float s0, float s1, int rgb, float alpha, float rot, float lift, boolean fine) {
            super(life);
            this.p = this.o = p;
            this.v = v;
            this.s0 = s0;
            this.s1 = s1;
            this.rgb = rgb;
            this.alpha = alpha;
            this.rot = rot;
            this.spin = (rot % 2f - 1f) * 0.02f;
            this.lift = lift;
            this.cell = fine ? FxCanvas.DUST : FxCanvas.SMOKE;
        }

        @Override
        public boolean tick() {
            o = p;
            v = new V3(v.x * 0.90, v.y * 0.90 + lift, v.z * 0.90);
            p = p.add(v);
            return super.tick();
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt);
            float a = alpha * smooth(t * 6f) * (1f - t) * (1f - t * 0.4f);
            c.puff(cell, o.lerp(p, pt), s0 + (s1 - s0) * out(t), rot + (age + pt) * spin, rgb, a);
        }
    }

    /** Pedazo del suelo con la textura real del bloque: vuela, gira, rebota o se queda levitando. */
    public static final class Chunk extends Fx {
        private V3 p, o, v;
        private float ax, ay, az;
        private final float sx, sy, sz;
        private final float half, light;
        private final int material;
        private final double floor;
        private final float hoverUntil;
        private final double hoverY;
        private boolean resting;

        public Chunk(float life, V3 p, V3 v, float half, int material, float light, double floor, java.util.Random r) {
            this(life, p, v, half, material, light, floor, r, 0, 0);
        }

        /** @param hover ticks que se queda suspendido a la altura {@code hoverY} antes de caer. */
        public Chunk(float life, V3 p, V3 v, float half, int material, float light, double floor, java.util.Random r, float hover, double hoverY) {
            super(life);
            this.p = this.o = p;
            this.v = v;
            this.half = half;
            this.material = material;
            this.light = light;
            this.floor = floor;
            this.hoverUntil = hover;
            this.hoverY = hoverY;
            ax = r.nextFloat() * 6.28f;
            ay = r.nextFloat() * 6.28f;
            az = r.nextFloat() * 6.28f;
            float k = hover > 0 ? 0.07f : 0.42f;
            sx = (r.nextFloat() - 0.5f) * k;
            sy = (r.nextFloat() - 0.5f) * k;
            sz = (r.nextFloat() - 0.5f) * k;
        }

        /** Suelta lo que estaba flotando. */
        public void drop() {
            if (age < hoverUntil) age = hoverUntil;
        }

        @Override
        public boolean tick() {
            o = p;
            if (age < hoverUntil) {
                double want = hoverY + Math.sin((age + ay * 20) * 0.09) * 0.05;
                v = new V3(v.x * 0.94, v.y * 0.90 + (want - p.y) * 0.012, v.z * 0.94);
            } else if (!resting) {
                v = new V3(v.x * 0.985, v.y * 0.985 - 0.045, v.z * 0.985);
            }
            p = p.add(v);
            if (age >= hoverUntil && p.y - half < floor && v.y < 0) {
                p = new V3(p.x, floor + half, p.z);
                if (v.y < -0.12) {
                    v = new V3(v.x * 0.5, -v.y * 0.32, v.z * 0.5);
                } else {
                    v = V3.ZERO;
                    resting = true;
                }
            }
            if (!resting) {
                ax += sx;
                ay += sy;
                az += sz;
            }
            return super.tick();
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float k = Math.min(1f, (life - age - pt) / 8f) * Math.min(1f, (age + pt) / 3f);
            float s = resting ? 0f : pt;
            c.cube(o.lerp(p, pt), half * k, ax + sx * s, ay + sy * s, az + sz * s, material, light);
        }
    }

    /** Onda: anillo que se abre sobre un plano. */
    public static final class Ring extends Fx {
        private final V3 o, n;
        private final float r0, r1, width, alpha;
        private final int c0, c1;

        public Ring(float life, V3 o, V3 n, float r0, float r1, float width, int c0, int c1, float alpha) {
            super(life);
            this.o = o;
            this.n = n;
            this.r0 = r0;
            this.r1 = r1;
            this.width = width;
            this.c0 = c0;
            this.c1 = c1;
            this.alpha = alpha;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt < 0f) return;
            float t = t(pt), k = out(t);
            float r = r0 + (r1 - r0) * k, w = width * (0.35f + 0.65f * (1f - t));
            float a = alpha * (1f - t) * (1f - t * 0.5f);
            c.ring(o, n, r, w * 2.6, w * 0.7, 56, c1, Palette.mix(0xFFFFFF, c0, Math.min(1f, t * 2.4f)), a);
        }

        public Ring delay(float d) { age = -d; return this; }
    }

    /** Esfera de choque que se expande; casi invisible de frente y brillante en el borde. */
    public static final class Shell extends Fx {
        private final V3 o;
        private final float r0, r1, alpha, power;
        private final int rgb;

        public Shell(float life, V3 o, float r0, float r1, int rgb, float alpha, float power) {
            super(life);
            this.o = o;
            this.r0 = r0;
            this.r1 = r1;
            this.rgb = rgb;
            this.alpha = alpha;
            this.power = power;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt < 0f) return;
            float t = t(pt);
            double r = r0 + (r1 - r0) * out(t);
            float a = alpha * (1f - t) * (1f - t);
            c.sphere(o, r, r, 36, 18, rgb, (n, f) -> a * (0.03f + (float) Math.pow(1 - f, power)));
        }

        public Shell delay(float d) { age = -d; return this; }
    }

    /** Frente de empuje: un casquete que avanza en una dirección, con rizos. */
    public static final class Front extends Fx {
        private final V3 o, d, s, u;
        private final float reach, angle, alpha;
        private final Palette pal;

        public Front(float life, V3 o, V3 d, float reach, float angle, Palette pal, float alpha) {
            super(life);
            this.o = o;
            this.d = d.norm();
            this.s = this.d.side();
            this.u = this.d.cross(s);
            this.reach = reach;
            this.angle = angle;
            this.pal = pal;
            this.alpha = alpha;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt);
            float k = out(t);
            for (int layer = 0; layer < 3; layer++) {
                float lag = 1f - layer * 0.13f;
                double r = 0.6 + reach * k * lag;
                float a = alpha * (1f - t) * (1f - layer * 0.30f);
                if (a < 0.004f) continue;
                int rows = 9, seg = 40;
                V3[] prev = new V3[seg + 1];
                float pa = 0;
                for (int j = 0; j <= rows; j++) {
                    double q = j / (double) rows, th = angle * q;
                    double st = Math.sin(th), ct = Math.cos(th);
                    float rim = (float) (Math.pow(q, 2.2) * (1 - Math.pow(q, 9)) * 1.6 + 0.10 * (1 - q));
                    float rip = 0.72f + 0.28f * (float) Math.sin(q * 26 - (age + pt) * 1.7 + layer);
                    float al = Math.min(1f, a * rim * rip);
                    V3 lp = null;
                    for (int i = 0; i <= seg; i++) {
                        double ph = i * Math.PI * 2 / seg;
                        double wob = 1 + 0.018 * Math.sin(ph * 5 + layer * 2 + (age + pt) * 0.4);
                        V3 n = d.mul(ct).mad(s, Math.cos(ph) * st).mad(u, Math.sin(ph) * st);
                        V3 p = o.mad(n, r * wob);
                        if (j > 0 && i > 0) {
                            int inner = Palette.mix(pal.core, pal.alt, (float) q), outer = Palette.mix(pal.alt, pal.main, (float) q);
                            c.glow(prev[i - 1], inner, pa);
                            c.glow(prev[i], inner, pa);
                            c.glow(p, outer, al);
                            c.glow(lp, outer, al);
                        }
                        if (i > 0) prev[i - 1] = lp;
                        lp = p;
                    }
                    prev[seg] = lp;
                    pa = al;
                }
            }
        }
    }

    /** Destello. */
    public static final class Flash extends Fx {
        private final V3 p;
        private final float size, alpha;
        private final int cell, rgb;
        private final float rot;

        public Flash(float life, V3 p, int cell, float size, int rgb, float alpha, float rot) {
            super(life);
            this.p = p;
            this.cell = cell;
            this.size = size;
            this.rgb = rgb;
            this.alpha = alpha;
            this.rot = rot;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt < 0f) return;
            float t = t(pt);
            float a = alpha * (1f - t) * (1f - t);
            c.billboard(cell, p, size * (0.55f + 0.45f * out(t)), rot, rgb, a);
        }

        public Flash delay(float d) { age = -d; return this; }
    }

    /** Marca luminosa en el suelo (grietas, sello). */
    public static final class Decal extends Fx {
        private final V3 p;
        private final float size, alpha, rot, spin, in;
        private final int cell, c0, c1;

        public Decal(float life, V3 p, int cell, float size, int c0, int c1, float alpha, float rot, float spin, float in) {
            super(life);
            this.p = p;
            this.cell = cell;
            this.size = size;
            this.c0 = c0;
            this.c1 = c1;
            this.alpha = alpha;
            this.rot = rot;
            this.spin = spin;
            this.in = in;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt), g = out(Math.min(1f, (age + pt) / in));
            float a = alpha * smooth((1f - t) * 1.6f);
            c.flat(cell, p, V3.UP, size * (0.25f + 0.75f * g), rot + (age + pt) * spin, Palette.mix(c0, c1, t * 1.4f), a);
        }
    }

    /** Cortina de luz irregular que sale del suelo en círculo. */
    public static final class Crown extends Fx {
        private final V3 o;
        private final float r0, r1, height, alpha, seed;
        private final Palette pal;

        public Crown(float life, V3 o, float r0, float r1, float height, Palette pal, float alpha, float seed) {
            super(life);
            this.o = o;
            this.r0 = r0;
            this.r1 = r1;
            this.height = height;
            this.pal = pal;
            this.alpha = alpha;
            this.seed = seed;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt);
            double r = r0 + (r1 - r0) * out(t);
            float a = alpha * (1f - t) * (1f - t);
            int seg = 72;
            V3 pb = null, pm = null;
            for (int i = 0; i <= seg; i++) {
                double ang = i * Math.PI * 2 / seg;
                double h = 0.45 + 0.55 * Math.abs(Math.sin(ang * 7 + seed) * Math.sin(ang * 13 + seed * 3) + 0.5 * Math.sin(ang * 29 + seed * 7 + age));
                h *= height * (0.35 + 0.65 * Math.sin(Math.min(1, t * 1.8 + 0.15) * Math.PI * 0.5)) * (1 - t * 0.45);
                double cx = Math.cos(ang), cz = Math.sin(ang);
                V3 b = o.add(cx * r, 0, cz * r);
                V3 m = o.add(cx * (r + h * 0.22), h, cz * (r + h * 0.22));
                if (pb != null) {
                    c.glow(pb, pal.core, a);
                    c.glow(b, pal.core, a);
                    c.glow(m, pal.main, 0);
                    c.glow(pm, pal.main, 0);
                }
                pb = b;
                pm = m;
            }
        }
    }

    /** Columna de luz vertical. */
    public static final class Pillar extends Fx {
        private final V3 o;
        private final float radius, height, alpha;
        private final Palette pal;

        public Pillar(float life, V3 o, float radius, float height, Palette pal, float alpha) {
            super(life);
            this.o = o;
            this.radius = radius;
            this.height = height;
            this.pal = pal;
            this.alpha = alpha;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt);
            float grow = out(Math.min(1f, t * 3.2f));
            float a = alpha * (1f - t) * (1f - t);
            float w = radius * (1f - 0.65f * out(t));
            V3[] p = new V3[7];
            float[] wd = new float[7], al = new float[7];
            for (int i = 0; i < 7; i++) {
                float q = i / 6f;
                p[i] = o.add(0, height * grow * q, 0);
                wd[i] = w * 2f * (1f + q * 0.4f);
                al[i] = a * (1f - q) * (1f - q * 0.3f);
            }
            c.ribbon(p, wd, al, 7, pal.main, pal.alt);
            for (int i = 0; i < 7; i++) wd[i] *= 0.28f;
            c.ribbon(p, wd, al, 7, pal.alt, pal.core);
        }
    }

    /** Un bloque del terreno que brinca al pasar la onda y vuelve a su lugar. */
    public static final class WaveBlock extends Fx {
        private final V3 p;
        private final float height, light, tilt;
        private final int material;
        private final double dirX, dirZ;

        public WaveBlock(V3 center, float delay, float height, int material, float light, double dirX, double dirZ) {
            super(11f);
            this.age = -delay;
            this.p = center;
            this.height = height;
            this.material = material;
            this.light = light;
            this.dirX = dirX;
            this.dirZ = dirZ;
            this.tilt = 0.32f * height;
        }

        @Override
        public void render(FxCanvas c, float pt) {
            if (age + pt <= 0f) return;
            float t = t(pt);
            double h = Math.sin(Math.PI * Math.pow(t, 0.72)) * height;
            float k = (float) Math.sin(Math.PI * t) * tilt;
            c.cube(p.add(0, h, 0), 0.499f, (float) (dirZ * k), 0f, (float) (-dirX * k), material, light);
        }
    }

    /** Líneas de velocidad que salen disparadas en un cono. */
    public static final class Rays extends Fx {
        private final V3 o;
        private final V3[] dir;
        private final float[] len, wide;
        private final float reach, alpha;
        private final Palette pal;

        public Rays(float life, V3 o, V3 d, float spread, int count, float reach, Palette pal, float alpha, java.util.Random r) {
            super(life);
            this.o = o;
            this.reach = reach;
            this.pal = pal;
            this.alpha = alpha;
            dir = new V3[count];
            len = new float[count];
            wide = new float[count];
            V3 n = d.norm(), s = n.side(), u = n.cross(s);
            for (int i = 0; i < count; i++) {
                double th = spread * Math.sqrt(r.nextDouble()), ph = r.nextDouble() * Math.PI * 2;
                dir[i] = n.mul(Math.cos(th)).mad(s, Math.cos(ph) * Math.sin(th)).mad(u, Math.sin(ph) * Math.sin(th));
                len[i] = 0.35f + r.nextFloat() * 0.65f;
                wide[i] = 0.02f + r.nextFloat() * 0.05f;
            }
        }

        @Override
        public void render(FxCanvas c, float pt) {
            float t = t(pt), k = out(t);
            float a = alpha * (1f - t);
            for (int i = 0; i < dir.length; i++) {
                double head = reach * k * (0.55 + 0.45 * len[i]);
                double tail = reach * len[i] * 0.42 * (1 - t);
                c.stretched(FxCanvas.STREAK, o.mad(dir[i], Math.max(0.2, head - tail * 0.5)), dir[i], tail * 0.5 + 0.05, wide[i] * 1.6,
                        Palette.mix(pal.core, (i & 1) == 0 ? pal.main : pal.alt, t * 1.5f), a);
            }
        }
    }
}
