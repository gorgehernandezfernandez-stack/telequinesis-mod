package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.net.Action;
import com.telequinesis.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Vuelo con propulsión. No es el vuelo del modo creativo: hay empuje, inercia, frenado y derrape.
 * En Minecraft cada cliente mueve a su propio jugador, por eso la física corre aquí.
 */
final class FlightController {
    private static final double CRUISE = 0.72, TURBO = 2.1, CLIMB = 0.60;

    private static Vec3 vel = Vec3.ZERO;
    private static boolean flying;
    private static int ticks, boost, resend;
    private static boolean asked;

    private FlightController() {}

    static void reset() {
        flying = false;
        asked = false;
        vel = Vec3.ZERO;
    }

    static void tick(LocalPlayer p, PsiVisual v) {
        boolean on = v != null && v.flying() && !p.isPassenger();
        if (!on) {
            if (flying) {
                // se apaga la propulsión pero se conserva la inercia
                flying = false;
                asked = false;
            }
            return;
        }
        if (!flying) {
            flying = true;
            ticks = 0;
            boost = 0;
            asked = false;
            vel = p.getDeltaMovement();
            // sale disparado hacia arriba
            vel = new Vec3(vel.x, Math.max(vel.y, 0) + (p.onGround() ? 1.05 : 0.85), vel.z);
        }
        ticks++;
        if (p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }

        // lo que de verdad se movió: si chocó con algo, pierde esa velocidad
        Vec3 moved = p.position().subtract(p.xo, p.yo, p.zo);
        double before = vel.length();
        if (ticks > 1) {
            if (p.horizontalCollision) vel = new Vec3(blend(vel.x, moved.x), vel.y, blend(vel.z, moved.z));
            if (p.verticalCollision) vel = new Vec3(vel.x, blend(vel.y, moved.y), vel.z);
        }

        double scale = Config.FLY_SPEED.get();
        // al bajar con agacharse, el juego reduce estos valores; aquí solo importa la dirección
        float f = sign(p.input.forwardImpulse), s = sign(p.input.leftImpulse);
        int lift = (p.input.jumping ? 1 : 0) - (p.input.shiftKeyDown ? 1 : 0);
        Vec3 look = p.getLookAngle();
        double yaw = Math.toRadians(p.getYRot());
        Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));

        boolean want = Minecraft.getInstance().options.keySprint.isDown() && f > 0.1f;
        resend++;
        if (want != asked || want && !v.turboOn() && resend > 30) {
            asked = want;
            resend = 0;
            Net.send(Action.TURBO, want ? 1 : 0);
        }
        boost = v.turboOn() && want ? boost + 1 : 0;
        // el estallido sale justo cuando la animación abre los brazos
        if (boost == 5) vel = vel.add(look.scale(1.25 * scale));
        double k = Mth.clamp((boost - 4) / 12.0, 0, 1);

        Vec3 dir = look.scale(f).add(left.scale(s * 0.85)).add(0, lift * (CLIMB / CRUISE), 0);
        double len = dir.length();
        if (len > 1) dir = dir.scale(1 / len);
        double top = Mth.lerp(k, f < 0 ? CRUISE * 0.7 : CRUISE, TURBO) * scale;
        Vec3 goal = dir.scale(top);

        double resp;
        if (len < 0.01) resp = before > 1.0 ? 0.075 : 0.13;      // freno
        else if (k > 0) resp = 0.085;                            // a alta velocidad cuesta girar
        else resp = 0.115;
        vel = vel.add(goal.subtract(vel).scale(resp));
        if (len < 0.01) vel = vel.add(0, Math.sin(ticks * 0.11) * 0.0035, 0);

        if (p.onGround() && ticks > 12 && lift <= 0 && (p.input.shiftKeyDown || Math.sqrt(vel.x * vel.x + vel.z * vel.z) < 0.22 && f == 0)) {
            Net.send(Action.LANDED, (int) (Math.min(4, before) * 100));
            Net.send(Action.FLIGHT, 0);
            flying = false;
            p.setDeltaMovement(vel.x * 0.4, 0, vel.z * 0.4);
            return;
        }
        p.setDeltaMovement(vel);
        p.fallDistance = 0f;
    }

    private static float sign(float v) {
        return v > 0.01f ? 1f : (v < -0.01f ? -1f : 0f);
    }

    private static double blend(double want, double real) {
        return Math.abs(real) < Math.abs(want) * 0.6 ? real : want;
    }

    static double speed() {
        return flying ? vel.length() : 0;
    }
}
