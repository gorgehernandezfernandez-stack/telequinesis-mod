package com.telequinesis.client.mag;

import com.telequinesis.client.ClientFx;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.Aim;
import com.telequinesis.entity.ClodEntity;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.V3;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** La rueda que marca en el piso lo que se va a arrancar. Solo la ve quien la está apuntando. */
public final class Uproot {
    private static final int SEG = 40;
    private static final double STEP = 0.5;

    private static boolean aiming;
    private static double radius = 2.5;
    private static float shown, shownO;
    /** Centro y altura del piso en cada parte de la orilla; null = no apunta a nada. */
    @Nullable
    private static V3 at;
    private static final double[] rim = new double[SEG];
    private static double drawn = 2.5;

    private Uproot() {}

    public static boolean aiming() {
        return aiming;
    }

    public static double radius() {
        return radius;
    }

    /** La letra: la primera vez aparece la rueda; después, cada toque la agranda (y del más grande vuelve al más chico). */
    public static void key() {
        if (!aiming) {
            aiming = true;
            return;
        }
        radius = radius + 1 > ClodEntity.MAX + 0.01 ? ClodEntity.MIN : radius + 1;
    }

    public static void scroll(boolean up) {
        radius = Mth.clamp(radius + (up ? STEP : -STEP), ClodEntity.MIN, ClodEntity.MAX);
    }

    public static void cancel() {
        aiming = false;
    }

    /** Ya eligió: deja de apuntar y dice de qué tamaño. */
    public static int take() {
        aiming = false;
        return (int) Math.round(radius * 10);
    }

    static void tick(ClientLevel level) {
        shownO = shown;
        LocalPlayer p = Minecraft.getInstance().player;
        PsiVisual v = Visuals.local();
        if (p == null || v == null || !v.active() || !v.magnetic() || v.held() >= 0 || v.domed()) aiming = false;
        V3 now = null;
        if (aiming) {
            BlockHitResult h = Aim.block(p, 26);
            if (h.getType() == HitResult.Type.BLOCK) now = new V3(h.getBlockPos().getX() + 0.5, h.getBlockPos().getY() + 1, h.getBlockPos().getZ() + 0.5);
        }
        if (now != null) at = now;
        shown += ((now != null ? 1f : 0f) - shown) * 0.4f;
        if (shown < 0.01f) shown = 0f;
        drawn += (radius - drawn) * 0.45;
        if (at == null || shown <= 0f) return;
        ClientFx w = ClientFx.INSTANCE;
        for (int i = 0; i < SEG; i++) {
            double a = i * Math.PI * 2 / SEG, y = w.groundY(at.x + Math.cos(a) * drawn, at.y + 1.6, at.z + Math.sin(a) * drawn);
            rim[i] = Math.abs(y - at.y) > 3 ? at.y : y;
        }
    }

    static void render(FxCanvas c, float pt) {
        float k = shownO + (shown - shownO) * pt;
        if (at == null || k <= 0.02f) return;
        double pulse = 0.5 + 0.5 * Math.sin(c.time * 0.22), wide = 0.13 + 0.03 * pulse;
        for (int i = 0; i < SEG; i++) {
            int j = (i + 1) % SEG;
            V3 a = point(i, drawn), b = point(j, drawn), a1 = point(i, drawn - wide), b1 = point(j, drawn - wide), a2 = point(i, drawn * 0.72), b2 = point(j, drawn * 0.72);
            // orilla de vidrio, y hacia adentro se desvanece
            quad(c, a, b, b1, a1, 0.62f * k, 0.62f * k);
            quad(c, a1, b1, b2, a2, 0.24f * k, 0.02f * k);
            // muesca cada tanto, que da vueltas despacio: se siente como una rueda
            if ((i + (int) (c.time * 0.12)) % 5 == 0) quad(c, a1, b1, point(j, drawn - 0.42), point(i, drawn - 0.42), 0.55f * k, 0.30f * k);
        }
    }

    private static V3 point(int i, double r) {
        double a = i * Math.PI * 2 / SEG, q = Math.max(0, r);
        // hacia el centro la altura se acerca a la del bloque apuntado
        double y = at.y + (rim[i] - at.y) * Math.min(1, q / drawn);
        return new V3(at.x + Math.cos(a) * q, y + 0.05, at.z + Math.sin(a) * q);
    }

    private static void quad(FxCanvas c, V3 a, V3 b, V3 d, V3 e, float out, float in) {
        c.solid(a, 0xFFFFFF, out);
        c.solid(b, 0xFFFFFF, out);
        c.solid(d, 0xE8EEF4, in);
        c.solid(e, 0xE8EEF4, in);
    }
}
