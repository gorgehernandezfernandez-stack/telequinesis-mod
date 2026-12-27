package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.fx.V3;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Temblor de cámara con decaimiento. */
public final class CameraFx {
    private static float power;
    private static float decay = 0.85f;
    private static float time;

    private CameraFx() {}

    /** El temblor llega más débil mientras más lejos ocurra. */
    public static void shake(V3 at, float strength, int ticks, double reach) {
        if (!Config.CAMERA_SHAKE.get()) return;
        Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d = new V3(c.x, c.y, c.z).dist(at);
        float s = strength * (float) Mth.clamp(1 - d / reach, 0, 1);
        if (s <= power) return;
        power = Math.min(3f, s);
        decay = (float) Math.pow(0.04, 1.0 / Math.max(4, ticks));
    }

    static void tick() {
        power *= decay;
        if (power < 0.01f) power = 0f;
        time += 1f;
    }

    /** Grados que se suman a cabeceo, giro y alabeo. */
    static float offset(int axis, float pt) {
        if (power <= 0f) return 0f;
        float t = time + pt;
        float n = Mth.sin(t * 2.7f + axis * 17.3f) * 0.6f + Mth.sin(t * 4.9f + axis * 5.1f) * 0.4f;
        return n * power * (axis == 2 ? 1.5f : 1f);
    }
}
