package com.telequinesis.fx;

/** Un efecto con tiempo de vida. */
public abstract class Fx {
    protected float age;
    protected final float life;

    protected Fx(float life) {
        this.life = life;
    }

    /** @return false cuando ya terminó. */
    public boolean tick() {
        age++;
        return age < life;
    }

    public abstract void render(FxCanvas c, float pt);

    protected float t(float pt) {
        return Math.min(1f, Math.max(0f, (age + pt) / life));
    }

    protected static float out(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    protected static float smooth(float t) {
        t = t < 0f ? 0f : (t > 1f ? 1f : t);
        return t * t * (3f - 2f * t);
    }
}
