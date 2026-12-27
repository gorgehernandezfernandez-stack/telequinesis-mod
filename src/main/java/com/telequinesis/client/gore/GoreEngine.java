package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.client.CameraFx;
import com.telequinesis.client.ClientFx;
import com.telequinesis.client.LevelFx;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.mag.Magnets;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Blood;
import com.telequinesis.core.Gore;
import com.telequinesis.fx.MetalFx;
import com.telequinesis.fx.Palette;
import com.telequinesis.fx.Shapes;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CGore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Convierte cada muerte en pedazos, chorros y manchas. */
public final class GoreEngine {
    static final List<Piece> PIECES = new ArrayList<>();
    static final List<Heart> HEARTS = new ArrayList<>();
    private static final int MAX_PIECES = 170;
    private static final List<Later> LATER = new ArrayList<>();
    /** Qué tan llenos de sangre quedaron los jugadores: 0..1. */
    private static final Map<Integer, Float> DIRTY = new HashMap<>();
    /** Suelas mojadas de cada jugador: pasos que le quedan, distancia desde el último y qué pie sigue. */
    private static final Map<Integer, Sole> SOLES = new HashMap<>();
    private static final Random RND = new Random();

    private static final class Sole {
        int left;
        double walked;
        boolean right;
        Blood kind = Blood.ROJA;
    }

    private record Later(int[] left, Runnable run) {}

    private GoreEngine() {}

    public static void clear() {
        PIECES.clear();
        HEARTS.clear();
        LATER.clear();
        DIRTY.clear();
        SOLES.clear();
        Drops.clear();
        Stains.clear();
        Victims.clear();
        ScreenBlood.clear();
        Magnets.clear();
    }

    /** Para las pruebas: pedazos, gotas y manchas que hay ahora. */
    public static int[] counts() {
        return new int[]{PIECES.size(), Drops.count(), Stains.count()};
    }

    public static float dirty(Entity player) {
        return DIRTY.getOrDefault(player.getId(), 0f);
    }

    public static void tick(ClientLevel level, LocalPlayer me) {
        Victims.tick(level);
        for (Later l : new ArrayList<>(LATER)) {
            if (--l.left[0] <= 0) {
                LATER.remove(l);
                l.run.run();
            }
        }
        Drops.tick(level, me);
        PIECES.removeIf(p -> !p.tick(level, me));
        while (PIECES.size() > MAX_PIECES) PIECES.remove(0);
        HEARTS.removeIf(h -> !h.tick(level));
        Stains.tick(level);
        ScreenBlood.tick();
        for (Iterator<Map.Entry<Integer, Float>> it = DIRTY.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Float> e = it.next();
            Entity p = level.getEntity(e.getKey());
            // se limpia solo en un par de segundos, igual que el piso
            float f = e.getValue() - 0.025f;
            if (p == null || f <= 0f) it.remove();
            else e.setValue(f);
        }
        if (Config.BLOOD.get()) for (Player p : level.players()) walk(level, p);
    }

    /** Quien pisa sangre fresca va dejando huellas, cada vez más tenues. */
    private static void walk(ClientLevel level, Player p) {
        if (!p.onGround() || p.isSpectator() || p.isInWater()) return;
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.01 || d > 2) return;
        Blood wet = Stains.wet(p.position());
        Sole s = SOLES.get(p.getId());
        if (wet != null) {
            if (s == null) SOLES.put(p.getId(), s = new Sole());
            s.left = 18;
            s.kind = wet;
        }
        if (s == null || s.left <= 0) return;
        s.walked += d;
        if (s.walked < 0.62) return;
        s.walked = 0;
        s.right = !s.right;
        double k = s.right ? 0.13 : -0.13, yaw = Math.atan2(-dx, dz);
        Vec3 at = p.position().add(-Math.cos(yaw) * k, 0, -Math.sin(yaw) * k);
        Stains.foot(level, at, (float) yaw, s.right, s.left / 18f, s.kind);
        if (wet != null) level.playLocalSound(at.x, at.y, at.z, SoundEvents.HONEY_BLOCK_STEP, SoundSource.PLAYERS, 0.35f, 0.9f + RND.nextFloat() * 0.3f, false);
        s.left--;
    }

    private static void later(int ticks, Runnable r) {
        if (ticks <= 0) r.run();
        else LATER.add(new Later(new int[]{ticks}, r));
    }

    // ------------------------------------------------------------------ llega del servidor

    public static void accept(S2CGore m) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || !(level.getEntity(m.entity()) instanceof LivingEntity v)) return;
        Vec3 dir = new Vec3(m.dx(), m.dy(), m.dz());
        Blood kind = Blood.of(v);
        V3 seen = Victims.center(v, 1f);
        Vec3 c = new Vec3(seen.x, seen.y, seen.z), real = new Vec3(m.x(), m.y() + v.getBbHeight() * 0.5, m.z());
        // lo que va muy rápido aquí se ve atrasado: se pone donde de verdad estaba
        Victims.Act before = Victims.on(v);
        boolean late = c.distanceTo(real) > 0.8 && (before == null || before.ability == Ability.HURL);
        if (late && m.how() != Gore.BLEED) Victims.land(v);
        if (late && m.how() != Gore.BLEED) {
            c = real;
            v.setPos(m.x(), m.y(), m.z());
            v.setOldPosAndRot();
        }
        if (m.how() == Gore.BLEED) {
            if (Config.BLOOD.get()) hurt(level, v, c, dir, m.dry() ? m.power() * 0.3f : m.power(), kind);
            return;
        }
        if (!Config.BLOOD.get()) {
            // versión tranquila: solo desaparece en una nube
            puff(c, 16, v.getBbWidth() * 0.8, 0.12, 0xDADADA, 0.55f);
            Victims.end(v);
            Victims.hide(v, 40);
            Magnets.sink(v.getId());
            return;
        }
        Victims.Act act = Victims.on(v);
        List<Integer> sides = new ArrayList<>();
        List<Part> parts = Victims.shape(v, act, 1f, sides);
        Victims.end(v);
        Victims.hide(v, 40);
        Vec3 feet = v.position();
        if (parts.isEmpty()) {
            Vec3 h = new Vec3(0, v.getBbHeight() / 2, 0);
            parts = new ArrayList<>(List.of(Slicer.cube(0, (float) h.y, 0, v.getBbWidth() * 0.4f, (float) h.y * 0.8f, v.getBbWidth() * 0.4f, Part.INNER, kind.ordinal())));
        }
        Case k = new Case(level, mc.player, v, parts, sides, feet, c, dir, m.power(), kind, m.owner());
        Drops.flow = m.dry() ? DRY : 1f;
        try {
            finish(m.how(), k);
        } finally {
            Drops.flow = 1f;
        }
    }

    /** Lo que sangra alguien a quien mató el metal, comparado con lo normal. */
    private static final float DRY = 0.26f;

    private static void finish(Gore how, Case k) {
        switch (how) {
            case TEAR -> tear(k);
            case HEAD -> head(k);
            case CRUSH -> crush(k);
            case HEART -> heart(k);
            case SPLAT -> splat(k);
            case SLICE -> slice(k);
            case IMPALE -> impale(k);
            case SHRED -> shred(k);
            case MIST -> mist(k);
            case STAB -> stab(k);
            case BURY -> bury(k);
            case SPLINTER, BALL -> scrap(k, how == Gore.SPLINTER ? 16 : 7);
            case DISMANTLE -> dismantle(k);
            default -> burst(k);
        }
    }

    /** Todo lo que se necesita saber de un caso. */
    private record Case(ClientLevel level, LocalPlayer me, LivingEntity v, List<Part> parts, List<Integer> sides, Vec3 feet, Vec3 c, Vec3 dir, float power, Blood kind, int owner) {
        double size() {
            return Math.cbrt(v.getBbWidth() * v.getBbWidth() * v.getBbHeight());
        }
    }

    // ------------------------------------------------------------------ cada final

    /** Solo lo hirió. */
    private static void hurt(ClientLevel level, LivingEntity v, Vec3 c, Vec3 dir, float power, Blood kind) {
        Vec3 d = dir.lengthSqr() < 1.0e-4 ? new Vec3(0, 0.5, 0) : dir.normalize();
        Drops.spray(c, d, 0.8, 0.22 + 0.10 * power, 9 * power, 0.05f, kind);
        if (power > 0.6f) Drops.jet(c, d.scale(0.25 * power).add(0, 0.12, 0), 0.08, 6, 0.06f, kind);
        chips(c, (int) (3 * power), 0.16, kind);
        if (power > 0.8f) splatBelow(level, c, 0.35f * power, kind);
    }

    private static void tear(Case k) {
        Vec3 r = k.dir;
        List<Part> a = new ArrayList<>(), b = new ArrayList<>();
        for (int i = 0; i < k.parts.size(); i++) (i < k.sides.size() && k.sides.get(i) > 0 ? a : b).add(k.parts.get(i));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 out = r.scale(s);
            for (List<Part> g : groups(s > 0 ? a : b)) {
                int cuts = g.get(0).kind == Part.TORSO ? 2 : g.get(0).kind == Part.HEAD ? 0 : 1;
                for (List<Part> q : chop(g, cuts, k.kind)) {
                    Vec3 v = out.scale(0.13 + 0.30 * RND.nextDouble()).add(away(q, k, 0.12)).add(0, 0.10 + 0.24 * RND.nextDouble(), 0).add(Drops.ball(0.07));
                    piece(k, q, v.scale(k.power), 0.75);
                }
            }
            Drops.spray(k.c, out.add(0, 0.35, 0), 0.75, 0.42, 42, 0.062f, k.kind);
            for (int i = 0; i < Drops.scaled(6); i++) {
                Drops.jet(k.c.add(0, (RND.nextDouble() - 0.3) * k.v.getBbHeight() * 0.7, 0), out.scale(0.26 + 0.30 * RND.nextDouble()).add(0, 0.12 + 0.28 * RND.nextDouble(), 0).add(Drops.ball(0.12)), 0.07, 9, 0.085f, k.kind);
            }
        }
        guts(k, 7, 0.24);
        Drops.spray(k.c, new Vec3(0, 0.7, 0), 0.8, 0.42, 36, 0.06f, k.kind);
        cloud(k, 15, 0.16, 0.62f);
        paint(k, 15, 4.5, 0.95f);
        pool(k, 1.5f, 90);
        wrapUp(k, 1.9f, 1f);
        sound(k, ModRegistry.S_BURST.get(), 1.7f, 0.85f);
        sound(k, SoundEvents.SLIME_BLOCK_BREAK, 1.3f, 0.55f);
        sound(k, SoundEvents.TURTLE_EGG_BREAK, 1.1f, 0.6f);
    }

    private static void head(Case k) {
        List<Part> head = new ArrayList<>(), body = new ArrayList<>();
        for (Part p : k.parts) (p.kind == Part.HEAD ? head : body).add(p);
        Vec3 at = center(head.isEmpty() ? k.parts : head).add(k.feet);
        for (List<Part> q : chop(head, 3, k.kind)) {
            Vec3 v = Drops.ball(0.20).add(center(q).add(k.feet).subtract(at).normalize().scale(0.16)).add(0, 0.16, 0).add(k.dir.scale(0.08));
            piece(k, q, v, 1.2);
        }
        Drops.spray(at, new Vec3(0, 0.55, 0), 1.0, 0.40, 62, 0.058f, k.kind);
        for (int i = 0; i < Drops.scaled(9); i++) Drops.jet(at, Drops.ball(0.26).add(0, 0.24, 0), 0.06, 8, 0.075f, k.kind);
        guts(k.level, at, 5, 0.22, 0.045f, k.kind);
        puffs(at, 9, 0.25, 0.10, k.kind, 0.55f);
        if (!body.isEmpty()) {
            Piece b = new Piece(body, k.feet, Vec3.ZERO, k.kind);
            boolean solid = k.kind.liquid;
            if (solid) b.bleed(at.add(0, -0.20, 0), new Vec3(k.dir.x * 0.12, 1, k.dir.z * 0.12), 70, 0.36f);
            PIECES.add(b.stand(17, k.feet, k.dir));
        }
        paint(k, 7, 3.5, 0.6f);
        wrapUp(k, 0.9f, 0.65f);
        sound(k, ModRegistry.S_BURST.get(), 1.4f, 1.25f);
        sound(k, SoundEvents.TURTLE_EGG_CRACK, 1.4f, 0.6f);
        sound(k, SoundEvents.SLIME_SQUISH, 1.2f, 0.7f);
    }

    private static void crush(Case k) {
        PIECES.add(new Piece(k.parts, k.feet, new Vec3(0, 0.05, 0), k.kind).spin(0.25));
        for (int i = 0; i < Drops.scaled(16); i++) {
            Vec3 d = Drops.ball(1);
            Drops.jet(k.c, d.scale(0.30 + 0.25 * RND.nextDouble()).add(0, 0.08, 0), 0.06, 8, 0.08f, k.kind);
        }
        Drops.spray(k.c, Vec3.ZERO.add(0, 0.2, 0), 1.6, 0.42, 70, 0.06f, k.kind);
        guts(k, 6, 0.28);
        cloud(k, 10, 0.14, 0.5f);
        paint(k, 13, 4.5, 0.8f);
        pool(k, 1.3f, 100);
        wrapUp(k, 1.4f, 0.8f);
        sound(k, ModRegistry.S_BURST.get(), 1.5f, 0.75f);
        sound(k, SoundEvents.HONEY_BLOCK_BREAK, 1.4f, 0.5f);
        sound(k, SoundEvents.BONE_BLOCK_BREAK, 1.4f, 0.6f);
    }

    private static void heart(Case k) {
        // se va el bulto y queda el hoyo
        List<Part> parts = new ArrayList<>(k.parts);
        parts.removeIf(p -> p.faces.stream().allMatch(f -> f.type == null));
        if (parts.isEmpty()) parts.addAll(k.parts);
        Vec3 at = Deform.wound(parts, k.dir), w = at.add(k.feet).add(k.dir.x * 0.05, 0, k.dir.z * 0.05);
        Vec3 out = new Vec3(k.dir.x, 0.12, k.dir.z);
        float hx = (float) k.dir.x, hz = (float) k.dir.z;
        parts.add(Slicer.plate((float) at.x + hx * 0.012f, (float) at.y, (float) at.z + hz * 0.012f, hx, hz, 0.12f, 0.14f, 0.012f, Part.INNER, k.kind.ordinal(), 0x8A7070));
        parts.add(Slicer.plate((float) at.x + hx * 0.016f, (float) at.y, (float) at.z + hz * 0.016f, hx, hz, 0.075f, 0.09f, 0.012f, Part.INNER, k.kind.ordinal(), 0x2A1616));
        Piece b = new Piece(parts, k.feet, Vec3.ZERO, k.kind);
        if (k.kind.liquid) b.bleed(w, out, 60, 0.34f);
        PIECES.add(b.stand(20, k.feet, k.dir.scale(-1)));
        Drops.spray(w, out, 0.45, 0.40, 40, 0.055f, k.kind);
        for (int i = 0; i < Drops.scaled(6); i++) Drops.jet(w, out.scale(0.30 + 0.2 * RND.nextDouble()).add(Drops.ball(0.07)), 0.05, 8, 0.075f, k.kind);
        chips(w, 6, 0.22, k.kind);
        HEARTS.add(new Heart(w, k.owner, k.kind));
        paint(k, 5, 3.5, 0.5f);
        wrapUp(k, 0.8f, 0.4f);
        sound(k, ModRegistry.S_BURST.get(), 1.2f, 1.35f);
        sound(k, SoundEvents.SLIME_SQUISH, 1.3f, 0.55f);
        sound(k, SoundEvents.BONE_BLOCK_BREAK, 1.2f, 0.8f);
    }

    /** {@code dir}: normal de la superficie. */
    private static void splat(Case k) {
        Vec3 n = k.dir.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : k.dir.normalize();
        BlockHitResult hit = clip(k, k.c.add(n.scale(0.4)), k.c.subtract(n.scale(3.2)));
        float s = (float) Mth.clamp(k.size() * 1.25, 0.7, 1.9) * Math.min(1.5f, k.power);
        if (hit.getType() == HitResult.Type.BLOCK) {
            Stains.splat(k.level, hit.getLocation(), hit.getDirection(), s, k.kind);
            Vec3 side = Math.abs(n.y) > 0.7 ? new Vec3(1, 0, 0) : new Vec3(-n.z, 0, n.x), up = n.cross(side);
            for (int i = 0; i < 6; i++) {
                double a = RND.nextDouble() * 6.28, q = s * (0.7 + RND.nextDouble() * 1.1);
                Vec3 to = hit.getLocation().add(n.scale(0.3)).add(side.scale(Math.cos(a) * q)).add(up.scale(Math.sin(a) * q));
                BlockHitResult h = clip(k, to, to.subtract(n.scale(0.8)));
                if (h.getType() == HitResult.Type.BLOCK) Stains.splat(k.level, h.getLocation(), h.getDirection(), s * (0.25f + RND.nextFloat() * 0.35f), k.kind);
            }
        }
        for (List<Part> g : groups(k.parts)) {
            int cuts = g.get(0).kind == Part.TORSO ? 3 : g.get(0).kind == Part.HEAD ? 1 : 1;
            for (List<Part> q : chop(g, cuts, k.kind)) {
                Vec3 v = n.scale(0.05 + 0.22 * RND.nextDouble()).add(Drops.ball(0.26)).add(0, 0.08, 0);
                double into = v.dot(n);
                if (into < 0) v = v.subtract(n.scale(into * 1.6));
                piece(k, q, v.scale(k.power), 0.9);
            }
        }
        Drops.spray(k.c, n, 1.25, 0.34 * k.power, 80, 0.06f, k.kind);
        for (int i = 0; i < Drops.scaled(10); i++) Drops.jet(k.c, n.scale(0.18).add(Drops.ball(0.36 * k.power)), 0.07, 8, 0.08f, k.kind);
        guts(k, 6, 0.24);
        cloud(k, 12, 0.15, 0.6f);
        paint(k, 8, 4, 0.7f);
        wrapUp(k, 1.5f, 0.9f);
        sound(k, ModRegistry.S_BURST.get(), 1.7f, 0.8f);
        sound(k, SoundEvents.SLIME_BLOCK_FALL, 1.5f, 0.55f);
        sound(k, SoundEvents.BONE_BLOCK_BREAK, 1.3f, 0.65f);
    }

    /** {@code dir}: hacia dónde fue el golpe. */
    private static void burst(Case k) {
        Vec3 d = k.dir.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : k.dir.normalize();
        for (List<Part> g : groups(k.parts)) {
            int kind = g.get(0).kind;
            // con el metal salen menos pedazos y más grandes
            for (List<Part> q : chop(g, Drops.flow < 0.5f ? kind == Part.TORSO ? 1 : 0 : kind == Part.TORSO ? 3 : kind == Part.HEAD ? 0 : 1, k.kind)) {
                double f = kind == Part.TORSO ? 0.25 + 0.55 * RND.nextDouble() : 0.10 + 0.32 * RND.nextDouble();
                piece(k, q, d.scale(f).add(away(q, k, 0.10)).add(Drops.ball(0.10)).add(0, 0.10, 0).scale(k.power), 0.9);
            }
        }
        Drops.spray(k.c, d, 0.42, 0.85 * k.power, 78, 0.06f, k.kind);
        for (int i = 0; i < Drops.scaled(9); i++) Drops.jet(k.c, d.scale(0.42 + 0.4 * RND.nextDouble()).add(Drops.ball(0.16)), 0.07, 9, 0.085f, k.kind);
        guts(k, 6, 0.2);
        cloud(k, 11, 0.15, 0.55f);
        fling(k, d, 10, 9, 0.9f);
        pool(k, 1.0f, 80);
        wrapUp(k, 1.2f, 0.75f);
        sound(k, ModRegistry.S_BURST.get(), 1.6f, 1.0f);
        sound(k, SoundEvents.SLIME_BLOCK_BREAK, 1.2f, 0.65f);
    }

    /** Atravesado a toda velocidad: casi todo se vuelve niebla. */
    private static void mist(Case k) {
        Vec3 d = k.dir.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : k.dir.normalize();
        for (List<Part> g : groups(k.parts)) {
            int kind = g.get(0).kind;
            for (List<Part> q : chop(g, Drops.flow < 0.5f ? 1 : kind == Part.TORSO ? 3 : 2, k.kind)) {
                if (RND.nextFloat() < (kind == Part.HEAD ? 0.2f : 0.5f)) continue;
                piece(k, q, d.scale(0.30 + 0.85 * RND.nextDouble()).add(Drops.ball(0.30)).add(0, 0.14, 0).scale(k.power * 0.8), 1.4);
            }
        }
        Drops.spray(k.c, d, 0.55, 1.05 * k.power, 120, 0.052f, k.kind);
        for (int i = 0; i < Drops.scaled(10); i++) Drops.jet(k.c, d.scale(0.5 + 0.6 * RND.nextDouble()).add(Drops.ball(0.3)), 0.09, 8, 0.07f, k.kind);
        for (int i = 0; i < 26 * Math.max(0.35f, Drops.flow); i++) {
            Vec3 v = d.scale(0.35 * RND.nextDouble()).add(Drops.ball(0.16));
            fog(k.c.add(Drops.ball(k.size() * 0.45)), v, 0.35f + RND.nextFloat() * 0.35f, 1.1f + RND.nextFloat() * 1.1f, 18 + RND.nextInt(26), k.kind, 0.62f);
        }
        guts(k, 4, 0.3);
        fling(k, d, 16, 14, 1.0f);
        paint(k, 6, 4, 0.7f);
        wrapUp(k, 1.3f, 1f);
        sound(k, ModRegistry.S_BURST.get(), 1.8f, 1.1f);
        sound(k, SoundEvents.SLIME_BLOCK_BREAK, 1.3f, 0.8f);
    }

    /** {@code dir}: normal del plano de corte. */
    private static void slice(Case k) {
        Vec3 n = k.dir.y < 0 ? k.dir.scale(-1) : k.dir;
        float[] b = Deform.bounds(k.parts);
        double y = b[1] + (b[4] - b[1]) * (0.50 + 0.18 * RND.nextDouble());
        Vec3 at = new Vec3((b[0] + b[3]) / 2, y, (b[2] + b[5]) / 2);
        List<Part> up = new ArrayList<>(), low = new ArrayList<>();
        Slicer.cut(k.parts, (float) n.x, (float) n.y, (float) n.z, (float) n.dot(at), k.kind.ordinal(), up, low);
        if (up.isEmpty() || low.isEmpty()) {
            burst(k);
            return;
        }
        Vec3 w = at.add(k.feet);
        // la mitad de arriba resbala por el corte
        Vec3 slip = new Vec3(n.x, 0, n.z);
        slip = slip.lengthSqr() < 1.0e-3 ? Drops.ball(1).multiply(1, 0, 1).normalize() : slip.normalize();
        Piece top = new Piece(up, k.feet, slip.scale(0.085).add(0, 0.055, 0), k.kind);
        top.spin(0.10);
        Piece legs = new Piece(low, k.feet, Vec3.ZERO, k.kind);
        if (k.kind.liquid) {
            top.bleed(w, n.scale(-1), 34, 0.20f);
            legs.bleed(w, n, 62, 0.32f);
        }
        PIECES.add(top);
        PIECES.add(legs.stand(19, k.feet, slip.scale(-1)));
        // la sangre sale por el plano, como abanico
        for (int i = 0; i < Drops.scaled(46); i++) {
            Vec3 f = Drops.ball(1);
            f = f.subtract(n.scale(f.dot(n))).normalize();
            Drops.add(w.add(f.scale(0.15)), f.scale(0.12 + 0.34 * RND.nextDouble()).add(n.scale(0.10 * RND.nextDouble())), 0.03f + RND.nextFloat() * 0.055f, 90, k.kind, false);
        }
        for (int i = 0; i < Drops.scaled(7); i++) {
            Vec3 f = Drops.ball(1);
            f = f.subtract(n.scale(f.dot(n))).normalize();
            Drops.jet(w, f.scale(0.30).add(n.scale(0.12)), 0.04, 9, 0.075f, k.kind);
        }
        chips(w, 5, 0.2, k.kind);
        paint(k, 6, 3.5, 0.6f);
        wrapUp(k, 0.7f, 0.5f);
        sound(k, ModRegistry.S_FLESH.get(), 1.4f, 1.3f);
        sound(k, ModRegistry.S_BURST.get(), 0.9f, 1.4f);
        sound(k, SoundEvents.SLIME_SQUISH, 1.2f, 0.8f);
    }

    /** {@code power} mayor a cero: la estaca lo mató al salir; si no, se desangró ahí. */
    private static void impale(Case k) {
        Vec3 lift = k.power > 0 ? new Vec3(0, k.power * 0.62 - k.v.getBbHeight() * 0.42, 0) : Vec3.ZERO;
        Piece b = new Piece(k.parts, k.feet.add(lift), Vec3.ZERO, k.kind).pin(k.power > 0 ? 70 : 40);
        Vec3 w = k.c.add(lift);
        if (k.kind.liquid) b.bleed(w, new Vec3(RND.nextDouble() - 0.5, -0.4, RND.nextDouble() - 0.5), 55, 0.16f);
        PIECES.add(b);
        Drops.spray(w, new Vec3(0, 0.9, 0), 0.5, 0.42, 50, 0.055f, k.kind);
        for (int i = 0; i < Drops.scaled(7); i++) Drops.jet(w, new Vec3(0, 0.36, 0).add(Drops.ball(0.18)), 0.05, 8, 0.075f, k.kind);
        chips(w, 5, 0.24, k.kind);
        paint(k, 7, 3.5, 0.6f);
        pool(k, 1.3f, 140);
        wrapUp(k, 0.9f, 0.5f);
        sound(k, ModRegistry.S_FLESH.get(), 1.4f, 0.7f);
        sound(k, ModRegistry.S_BURST.get(), 1.0f, 1.2f);
        sound(k, SoundEvents.BONE_BLOCK_BREAK, 1.2f, 0.7f);
    }

    private static void shred(Case k) {
        Vec3 d = k.dir.normalize();
        for (List<Part> g : groups(k.parts)) {
            for (List<Part> q : chop(g, g.get(0).kind == Part.TORSO ? 4 : 2, k.kind)) {
                piece(k, q, d.scale(0.25 + 0.4 * RND.nextDouble()).add(Drops.ball(0.22)).add(0, 0.12, 0), 1.6);
            }
        }
        Drops.spray(k.c, d, 1.2, 0.5, 110, 0.055f, k.kind);
        for (int i = 0; i < Drops.scaled(9); i++) Drops.jet(k.c, d.scale(0.3).add(Drops.ball(0.35)), 0.07, 8, 0.075f, k.kind);
        guts(k, 6, 0.3);
        cloud(k, 14, 0.2, 0.6f);
        fling(k, d, 6, 7, 0.8f);
        wrapUp(k, 1.0f, 0.8f);
        sound(k, SoundEvents.SLIME_BLOCK_BREAK, 1.2f, 0.7f);
    }

    // ------------------------------------------------------------------ metal

    /** Atravesado: se queda un instante de pie y cae entero hacia donde iba la pieza. */
    private static void stab(Case k) {
        Vec3 d = k.dir.lengthSqr() < 0.01 ? new Vec3(0, -1, 0) : k.dir.normalize();
        Vec3 way = new Vec3(d.x, 0, d.z);
        if (way.lengthSqr() < 0.05) way = Drops.ball(1).multiply(1, 0, 1);
        Piece b = new Piece(k.parts, k.feet, Vec3.ZERO, k.kind);
        if (k.kind.liquid) b.bleed(k.c, new Vec3(-d.x, 0.15, -d.z), 34, 0.20f);
        PIECES.add(b.stand(5, k.feet, way));
        Drops.spray(k.c, d, 0.5, 0.42, 34, 0.05f, k.kind);
        Drops.jet(k.c, d.scale(0.34).add(0, 0.08, 0), 0.05, 6, 0.06f, k.kind);
        chips(k.c, k.kind.liquid ? 2 : 6, 0.2, k.kind);
        fling(k, d, 6, 7, 0.6f);
        wrapUp(k, 0.45f * k.power, 0.16f);
        sound(k, ModRegistry.S_FLESH.get(), 1.0f, 1.1f);
    }

    /** Se lo tragó la tierra: solo escurre un poco por las orillas. */
    private static void bury(Case k) {
        Magnets.sink(k.v.getId());
        for (int i = 0; i < 3; i++) {
            Vec3 o = Drops.ball(1).multiply(1, 0, 1).normalize();
            Drops.jet(k.feet.add(o.scale(0.5)).add(0, 0.5, 0), o.scale(0.16).add(0, 0.12, 0), 0.05, 5, 0.06f, k.kind);
        }
        chips(k.feet.add(0, 0.6, 0), k.kind.liquid ? 2 : 6, 0.2, k.kind);
        pool(k, 0.8f, 30);
        wrapUp(k, 1.1f, 0.1f);
        sound(k, ModRegistry.S_BURST.get(), 0.9f, 0.7f);
    }

    /** El gólem deja de ser gólem: lo que queda de él ya lo trae el metal en la mano. */
    private static void scrap(Case k, int n) {
        chips(k.c, n, 0.24, k.kind);
        MetalFx.sparks(ClientFx.INSTANCE, PsiVisual.v3(k.c), V3.UP, n, 0.34);
        CameraFx.shake(PsiVisual.v3(k.c), 1.2f, 11, 26);
        sound(k, SoundEvents.IRON_GOLEM_DAMAGE, 1.4f, 0.7f);
    }

    /** Cabeza, brazos, piernas y torso, cada quien por su lado. */
    private static void dismantle(Case k) {
        for (List<Part> g : groups(k.parts)) {
            Vec3 v = away(g, k, 0.36 + 0.14 * RND.nextDouble()).add(0, 0.12 + 0.12 * RND.nextDouble(), 0).add(Drops.ball(0.05));
            piece(k, g, v.scale(k.power), 0.5);
        }
        chips(k.c, 12, 0.24, k.kind);
        MetalFx.sparks(ClientFx.INSTANCE, PsiVisual.v3(k.c), V3.UP, 18, 0.36);
        Drops.spray(k.c, new Vec3(0, 0.4, 0), 1.0, 0.4, 40, 0.05f, k.kind);
        CameraFx.shake(PsiVisual.v3(k.c), 1.5f, 12, 28);
        sound(k, SoundEvents.IRON_GOLEM_DEATH, 1.4f, 0.8f);
    }

    /** Una pieza de armadura se le desprende y sale volando. */
    public static void strip(LivingEntity v, int slot, Vec3 dir) {
        EquipmentSlot s = EquipmentSlot.values()[Math.floorMod(slot, EquipmentSlot.values().length)];
        Vec3 feet = v.position(), mid = feet.add(0, v.getBbHeight() * 0.55, 0);
        Drops.flow = 0f;
        try {
            for (Part p : Victims.armor(v, s)) {
                Vec3 at = new Vec3(p.cx, p.cy, p.cz).add(feet), out = at.subtract(mid);
                out = out.lengthSqr() < 0.01 ? Drops.ball(1) : out.normalize();
                PIECES.add(new Piece(List.of(p), feet, out.scale(0.16).add(dir.scale(-0.10)).add(Drops.ball(0.08)).add(0, 0.20, 0), Blood.HIERRO).spin(0.8));
            }
        } finally {
            Drops.flow = 1f;
        }
    }

    // ------------------------------------------------------------------ pedazos

    private static List<List<Part>> groups(List<Part> parts) {
        Map<Integer, List<Part>> m = new java.util.LinkedHashMap<>();
        for (Part p : parts) m.computeIfAbsent(p.group, k -> new ArrayList<>()).add(p);
        return new ArrayList<>(m.values());
    }

    /** Parte un grupo en hasta 2^n trozos, siempre por lo más largo. */
    private static List<List<Part>> chop(List<Part> g, int n, Blood kind) {
        List<List<Part>> now = new ArrayList<>();
        if (g.isEmpty()) return now;
        now.add(g);
        for (int i = 0; i < n; i++) {
            List<List<Part>> next = new ArrayList<>();
            for (List<Part> q : now) {
                float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
                boolean flesh = q.stream().anyMatch(p -> !p.shell);
                for (Part p : q) {
                    if (flesh && p.shell) continue;
                    for (int k = 0; k < 3; k++) {
                        b[k] = Math.min(b[k], p.min[k]);
                        b[k + 3] = Math.max(b[k + 3], p.max[k]);
                    }
                }
                float x = b[3] - b[0], y = b[4] - b[1], z = b[5] - b[2], big = Math.max(x, Math.max(y, z));
                if (big < 0.16f) {
                    next.add(q);
                    continue;
                }
                Vec3 a = new Vec3(x == big ? 1 : 0, y == big && x != big ? 1 : 0, z == big && x != big && y != big ? 1 : 0).add(Drops.ball(0.42)).normalize();
                double t = 0.5 + (RND.nextDouble() - 0.5) * 0.3;
                Vec3 c = new Vec3(b[0] + x * t, b[1] + y * t, b[2] + z * t);
                List<Part> f = new ArrayList<>(), k = new ArrayList<>();
                Slicer.cut(q, (float) a.x, (float) a.y, (float) a.z, (float) a.dot(c), kind.ordinal(), f, k);
                if (!f.isEmpty()) next.add(f);
                if (!k.isEmpty()) next.add(k);
            }
            now = next;
        }
        now.removeIf(q -> q.stream().allMatch(p -> p.shell) && q.size() < 2);
        return now;
    }

    private static void piece(Case k, List<Part> parts, Vec3 vel, double spin) {
        if (parts.isEmpty()) return;
        PIECES.add(new Piece(parts, k.feet, vel, k.kind).spin(spin));
    }

    private static Vec3 center(List<Part> parts) {
        double x = 0, y = 0, z = 0, a = 0;
        for (Part p : parts) {
            x += p.cx * p.area;
            y += p.cy * p.area;
            z += p.cz * p.area;
            a += p.area;
        }
        return a <= 0 ? Vec3.ZERO : new Vec3(x / a, y / a, z / a);
    }

    /** Empujón desde el centro del cuerpo hacia afuera. */
    private static Vec3 away(List<Part> q, Case k, double f) {
        Vec3 d = center(q).add(k.feet).subtract(k.c);
        return d.lengthSqr() < 1.0e-4 ? Vec3.ZERO : d.normalize().scale(f);
    }

    private static void guts(Case k, int n, double speed) {
        guts(k.level, k.c, n, speed, (float) Mth.clamp(k.size() * 0.075, 0.03, 0.12), k.kind);
    }

    private static void guts(ClientLevel level, Vec3 c, int n, double speed, float s, Blood kind) {
        if (kind == Blood.HUESO || kind == Blood.HIERRO || kind == Blood.NIEVE || kind == Blood.NADA) {
            chips(c, n * 3, speed * 1.2, kind);
            return;
        }
        for (int i = 0; i < Drops.scaled(n); i++) {
            float a = s * (0.7f + RND.nextFloat() * 0.8f), b = s * (0.6f + RND.nextFloat() * 1.3f);
            Part p = Slicer.cube(0, 0, 0, a, a * 0.8f, b, Part.INNER, kind.ordinal());
            PIECES.add(new Piece(List.of(p), c.add(Drops.ball(0.15)), Drops.ball(speed).add(0, speed * 0.8, 0), kind).spin(1.2));
        }
    }

    /** Astillas de hueso, metal o nieve, con la textura del bloque correspondiente. */
    static void chips(Vec3 c, int n, double speed, Blood kind) {
        Block b = switch (kind) {
            case ROJA, OSCURA, HUESO -> Blocks.BONE_BLOCK;
            case HIERRO -> Blocks.IRON_BLOCK;
            case NIEVE -> Blocks.SNOW_BLOCK;
            case NADA -> Blocks.WHITE_WOOL;
            default -> null;
        };
        if (b == null) return;
        ClientFx w = ClientFx.INSTANCE;
        int id = Block.getId(b.defaultBlockState()), m = kind.liquid ? (n + 1) / 2 : n * 2;
        for (int i = 0; i < m; i++) {
            Vec3 v = Drops.ball(speed * (0.5 + RND.nextDouble())).add(0, speed, 0);
            w.add(new Shapes.Chunk(50 + RND.nextInt(60), new V3(c.x, c.y, c.z), new V3(v.x, v.y, v.z), 0.012f + RND.nextFloat() * 0.022f, id, w.light(c.x, c.y, c.z), w.groundY(c.x, c.y, c.z), RND));
        }
        if (!kind.liquid) puff(c, 4, 0.2, 0.06, kind.fresh, 0.5f);
    }

    // ------------------------------------------------------------------ niebla

    private static void fog(Vec3 p, Vec3 v, float s0, float s1, int life, Blood kind, float alpha) {
        ClientFx w = ClientFx.INSTANCE;
        float l = kind == Blood.LAVA ? 1f : w.light(p.x, p.y, p.z);
        int rgb = Palette.mix(0, Palette.mix(kind.fresh, 0x000000, 0.22f), 0.25f + 0.75f * l);
        w.add(new Shapes.Puff(life, new V3(p.x, p.y, p.z), new V3(v.x, v.y, v.z), s0, s1, rgb, alpha, RND.nextFloat() * 6.28f, -0.0012f, RND.nextBoolean()));
    }

    static void cloudInWater(Vec3 p, Blood kind) {
        fog(p, Drops.ball(0.012), 0.12f, 0.55f + RND.nextFloat() * 0.4f, 26 + RND.nextInt(14), kind, 0.34f);
    }

    private static void puffs(Vec3 c, int n, double r, double speed, Blood kind, float alpha) {
        for (int i = 0; i < n; i++) fog(c.add(Drops.ball(r)), Drops.ball(speed).add(0, speed * 0.4, 0), 0.22f + RND.nextFloat() * 0.2f, 0.6f + RND.nextFloat() * 0.7f, 14 + RND.nextInt(18), kind, alpha);
    }

    private static void cloud(Case k, int n, double speed, float alpha) {
        puffs(k.c, n, k.size() * 0.4, speed, k.kind, alpha);
    }

    private static void puff(Vec3 c, int n, double r, double speed, int rgb, float alpha) {
        ClientFx w = ClientFx.INSTANCE;
        int col = Palette.mix(0, rgb, 0.3f + 0.7f * w.light(c.x, c.y, c.z));
        for (int i = 0; i < n; i++) {
            Vec3 p = c.add(Drops.ball(r)), v = Drops.ball(speed);
            w.add(new Shapes.Puff(16 + RND.nextInt(16), new V3(p.x, p.y, p.z), new V3(v.x, v.y, v.z), 0.25f, 0.9f, col, alpha, RND.nextFloat() * 6.28f, 0.002f, true));
        }
    }

    // ------------------------------------------------------------------ manchas

    private static BlockHitResult clip(Case k, Vec3 a, Vec3 b) {
        return k.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, k.me));
    }

    /** Salpicaduras en todo lo que haya alrededor; llegan un poco después, según la distancia. */
    private static void paint(Case k, int n, double reach, float size) {
        for (int i = 0; i < Drops.scaled(n); i++) {
            Vec3 d = Drops.ball(1);
            if (d.y > 0.3) d = new Vec3(d.x, -d.y * 0.6, d.z);
            shoot(k, d.normalize(), reach, size * (0.35f + RND.nextFloat() * 0.75f));
        }
    }

    /** Igual, pero en un cono: lo que sale volando en la dirección del golpe. */
    private static void fling(Case k, Vec3 dir, int n, double reach, float size) {
        for (int i = 0; i < Drops.scaled(n); i++) {
            Vec3 d = dir.add(Drops.ball(0.45)).add(0, -0.25 * RND.nextDouble(), 0).normalize();
            shoot(k, d, reach, size * (0.30f + RND.nextFloat() * 0.7f));
        }
    }

    private static void shoot(Case k, Vec3 d, double reach, float size) {
        BlockHitResult h = clip(k, k.c, k.c.add(d.scale(reach)));
        if (h.getType() != HitResult.Type.BLOCK || h.isInside()) return;
        int wait = (int) (h.getLocation().distanceTo(k.c) / 0.75);
        later(wait, () -> Stains.splat(k.level, h.getLocation(), h.getDirection(), size * (float) Math.max(0.6, Math.min(1.3, k.size())), k.kind));
    }

    static void splatBelow(ClientLevel level, Vec3 at, float size, Blood kind) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return;
        BlockHitResult h = level.clip(new ClipContext(at, at.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
        if (h.getType() == HitResult.Type.BLOCK && h.getDirection() == Direction.UP) {
            later((int) (Math.sqrt(at.distanceTo(h.getLocation())) * 4), () -> Stains.splat(level, h.getLocation(), Direction.UP, size, kind));
        }
    }

    private static void pool(Case k, float size, int ticks) {
        BlockHitResult h = clip(k, k.c, k.c.add(0, -6, 0));
        if (h.getType() == HitResult.Type.BLOCK && h.getDirection() == Direction.UP) {
            float s = Drops.flow < 0.5f ? size * 0.6f : size;
            later(8, () -> Stains.pool(k.level, h.getLocation(), s * (float) Math.max(0.5, Math.min(1.5, k.size())), ticks, k.kind));
        }
    }

    // ------------------------------------------------------------------ remate

    /** Lo que siempre pasa: tiembla la cámara, se ensucia quien esté cerca y se mancha la pantalla. */
    private static void wrapUp(Case k, float shake, float mess) {
        CameraFx.shake(PsiVisual.v3(k.c), shake, 11, 26);
        if (!k.kind.liquid) return;
        for (Player p : k.level.players()) {
            double d = p.position().add(0, 1, 0).distanceTo(k.c);
            if (d < 7) DIRTY.merge(p.getId(), (float) (mess * 0.55 * (1 - d / 8)), (a, b) -> Math.min(1f, a + b));
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d = eye.distanceTo(k.c);
        if (d < 8 && Config.SCREEN_BLOOD.get()) {
            Vec3 look = k.me.getViewVector(1f);
            // de frente mancha más; a la espalda casi nada
            double front = k.c.subtract(eye).normalize().dot(look);
            if (front > 0.1) ScreenBlood.hit((float) (mess * (1 - d / 9) * (0.4 + 0.6 * front)), k.kind);
        }
    }

    private static void sound(Case k, SoundEvent s, float vol, float pitch) {
        k.level.playLocalSound(k.c.x, k.c.y, k.c.z, s, SoundSource.PLAYERS, vol, pitch * (0.94f + RND.nextFloat() * 0.12f), false);
    }

    // ------------------------------------------------------------------ corazón

    /** El corazón vuela hasta la mano, late y se aprieta. */
    static final class Heart {
        private final Vec3 from;
        private final int owner;
        private final Blood kind;
        private final List<Part> parts = new ArrayList<>();
        private int age;
        private Vec3 pos, old;

        Heart(Vec3 from, int owner, Blood kind) {
            this.from = from;
            this.owner = owner;
            this.kind = kind;
            pos = old = from;
            int r = kind.ordinal();
            parts.add(Slicer.cube(0, 0, 0, 0.075f, 0.085f, 0.065f, Part.INNER, r));
            parts.add(Slicer.cube(-0.035f, 0.085f, 0, 0.04f, 0.035f, 0.045f, Part.INNER, r));
            parts.add(Slicer.cube(0.045f, 0.09f, 0.01f, 0.025f, 0.05f, 0.025f, Part.INNER, r));
            parts.add(Slicer.cube(0.01f, -0.095f, 0, 0.045f, 0.025f, 0.04f, Part.INNER, r));
        }

        boolean tick(ClientLevel level) {
            old = pos;
            age++;
            pos = where(level, 1f);
            if (age % 2 == 0) Drops.add(pos, new Vec3(0, -0.02, 0).add(Drops.ball(0.02)), 0.04f, 60, kind, false);
            return age < 24;
        }

        private Vec3 where(ClientLevel level, float pt) {
            Vec3 to = level.getEntity(owner) instanceof AbstractClientPlayer p ? LevelFx.hand(p, pt).add(0, 0.13, 0) : from;
            float t = Math.min(1f, (age + pt - 1) / 8f), e = t * t * (3 - 2 * t);
            return from.lerp(to, e).add(0, 0.35 * Math.sin(Math.PI * t) + 0.06 * e, 0);
        }

        void render(PoseStack ps, MultiBufferSource buffers, Vec3 cam, float pt) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) return;
            Vec3 p = age >= 9 ? where(level, pt) : old.lerp(pos, pt);
            float t = age + pt, beat = 1f + 0.16f * (float) Math.pow(Math.abs(Math.sin(t * 0.42)), 6);
            // al final lo aprieta hasta reventarlo
            float grip = Mth.clamp((t - 17f) / 4f, 0f, 1f), s = beat * (1f - 0.45f * grip);
            int light = kind == Blood.LAVA ? 0xF000F0 : LevelRenderer.getLightColor(level, BlockPos.containing(p));
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            ps.mulPose(com.mojang.math.Axis.YP.rotation(t * 0.12f));
            ps.scale(s, s * (1f - 0.3f * grip), s);
            for (Part q : parts) for (Poly f : q.faces) Piece.emit(f, ps.last().pose(), ps.last().normal(), buffers, light, 0xFFFFFF);
            ps.popPose();
            if (age < 9) GoreRender.strand(from, p, 0.25f, 0.05f, kind);
        }
    }

    public static void squeezeHeart(Vec3 at, Blood kind) {
        HEARTS.removeIf(h -> h.age >= 9);
        if (!Config.BLOOD.get()) return;
        Vec3 p = at;
        Drops.spray(p, new Vec3(0, 0.3, 0), 1.2, 0.24, 44, 0.05f, kind);
        for (int i = 0; i < 6; i++) Drops.jet(p, Drops.ball(0.2).add(0, 0.08, 0), 0.05, 6, 0.055f, kind);
        for (int i = 0; i < 5; i++) fog(p, Drops.ball(0.05), 0.12f, 0.45f, 14, kind, 0.5f);
        CameraFx.shake(PsiVisual.v3(p), 0.5f, 6, 8);
        ScreenBlood.hit(0.25f, kind);
    }
}
