package com.telequinesis.client;

import com.telequinesis.core.ServerPsi;
import com.telequinesis.net.S2CState;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Registro de los jugadores con poder que este cliente conoce, y de las criaturas que tienen agarradas. */
public final class Visuals {
    private static final Map<Integer, PsiVisual> PLAYERS = new HashMap<>();
    private static final Map<Integer, Held> HELD = new HashMap<>();

    /** Una criatura bajo control mental: cuánto brilla y de qué color. */
    public static final class Held {
        final Smooth amount = new Smooth(), crush = new Smooth();
        int palette;
        boolean seen, crushing;

        public float amount(float pt) { return amount.get(pt); }
        public float crush(float pt) { return crush.get(pt); }
        public int palette() { return palette; }
    }

    private Visuals() {}

    @Nullable
    public static PsiVisual get(Entity player) {
        return PLAYERS.get(player.getId());
    }

    @Nullable
    public static PsiVisual local() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? null : PLAYERS.get(p.getId());
    }

    public static PsiVisual orCreate(int id) {
        return PLAYERS.computeIfAbsent(id, k -> new PsiVisual());
    }

    public static Map<Integer, PsiVisual> all() {
        return PLAYERS;
    }

    @Nullable
    public static Held held(Entity e) {
        return HELD.get(e.getId());
    }

    public static Map<Integer, Held> allHeld() {
        return HELD;
    }

    public static void clear() {
        PLAYERS.clear();
        HELD.clear();
    }

    static void tick(ClientLevel level) {
        for (Held h : HELD.values()) h.seen = h.crushing = false;
        for (Iterator<Map.Entry<Integer, PsiVisual>> it = PLAYERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, PsiVisual> e = it.next();
            PsiVisual v = e.getValue();
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) {
                // puede tardar un momento en aparecer; si ya existía, se fue
                if (!v.isFresh()) it.remove();
                continue;
            }
            v.tick(p);
            int palette = v.palette().ordinal();
            if (v.held() >= 0) mark(v.held(), palette, v.state().has(S2CState.CRUSHING));
            if (v.zoneOn()) {
                S2CState s = v.state();
                double r = ServerPsi.ZONE_RADIUS;
                for (Entity x : level.entitiesForRendering()) {
                    double dx = x.getX() - s.zoneX(), dz = x.getZ() - s.zoneZ();
                    if (x != p && x instanceof LivingEntity && dx * dx + dz * dz < r * r && x.getY() > s.zoneY() + 0.6 && x.getY() < s.zoneY() + 9 && !x.onGround()) {
                        mark(x.getId(), palette, false);
                    }
                }
            }
        }
        HELD.values().removeIf(h -> {
            h.amount.to(h.seen ? 1f : 0f, 0.22f, 0.12f);
            h.crush.to(h.crushing ? 1f : 0f, 0.3f);
            return !h.seen && h.amount.now() <= 0f;
        });
    }

    private static void mark(int id, int palette, boolean crushing) {
        Held h = HELD.computeIfAbsent(id, k -> new Held());
        h.seen = true;
        h.crushing |= crushing;
        h.palette = palette;
    }
}
