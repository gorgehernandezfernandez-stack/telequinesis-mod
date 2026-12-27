package com.telequinesis.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/** Registro de los jugadores con poder que este cliente conoce, y de las criaturas que tienen agarradas. */
public final class Visuals {
    private static final Map<Integer, PsiVisual> PLAYERS = new HashMap<>();
    private static final Map<Integer, Held> HELD = new HashMap<>();

    /** Una criatura agarrada. */
    public static final class Held {
        final Smooth amount = new Smooth();
        boolean seen;

        public float amount(float pt) { return amount.get(pt); }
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
        for (Held h : HELD.values()) h.seen = false;
        for (Iterator<Map.Entry<Integer, PsiVisual>> it = PLAYERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, PsiVisual> e = it.next();
            PsiVisual v = e.getValue();
            if (!(level.getEntity(e.getKey()) instanceof AbstractClientPlayer p)) {
                // puede tardar un momento en aparecer; si ya existía, se fue
                if (!v.isFresh()) it.remove();
                continue;
            }
            v.tick(p);
            if (v.held() >= 0) HELD.computeIfAbsent(v.held(), k -> new Held()).seen = true;
        }
        HELD.values().removeIf(h -> {
            h.amount.to(h.seen ? 1f : 0f, 0.26f, 0.16f);
            return !h.seen && h.amount.now() <= 0f;
        });
    }
}
