package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.anim.ClipId;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.menu.PowerMenu;
import com.telequinesis.net.Action;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CState;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Toda la lógica del poder para un jugador. Corre solo en el servidor. */
public final class ServerPsi {
    public static final double WAVE_RADIUS = 11.0;
    public static final double VORTEX_RADIUS = 9.0;
    public static final int VORTEX_TICKS = 100;
    private static final double GRAB_RANGE = 40.0;

    public final ServerPlayer player;
    private final PsiData data;
    private final List<Task> tasks = new ArrayList<>();

    private boolean flying, turbo, exhausted;
    private boolean gaveFlight;
    private Grip grip;
    private Act act;
    /** Sigue apretada la tecla de reventar cabezas: va por el siguiente. */
    private boolean headKey;
    private final List<Stuck> stuck = new ArrayList<>();
    private Vec3 vortex;
    private int vortexTicks;
    private boolean slashLeft;
    private final MagPsi mag;
    private final Vitality vitality;
    private int combo, comboTimer, punchWait;
    private int idle = 100;
    private S2CState last;
    private int sinceSync;
    private ServerLevel place;

    private record Task(int[] left, Runnable run) {}

    /** Algo que toma esfuerzo: tiembla mientras dura y al final truena. */
    private record Act(Ability ability, int len, @Nullable LivingEntity v, IntConsumer each, Runnable end, int[] t) {}

    /** Ensartado en una estaca. */
    private record Stuck(LivingEntity v, Vec3 at, int[] left) {}

    ServerPsi(ServerPlayer player, PsiData data) {
        this.player = player;
        this.data = data;
        this.place = player.serverLevel();
        this.mag = new MagPsi(this);
        this.vitality = new Vitality(player, data);
    }

    // ------------------------------------------------------------------ entrada

    public void handle(Action action, int arg) {
        if (action == Action.OPEN_MENU) {
            openMenu(arg == 2 ? data.sect.metal() : arg == 1);
            return;
        }
        if (player.isSpectator()) return;
        if (action == Action.TOGGLE_POWER) {
            toggle();
            return;
        }
        if (action == Action.SECT && !data.active) {
            if (data.has(true)) wake(true);
            else say("no_magnet");
            return;
        }
        if (!data.active) return;
        arrive();
        switch (action) {
            case CAST -> cast(Ability.byId(arg % 100), arg >= 100);
            case LIFT -> {
                if (Ability.byId(arg) == Ability.HEAD) headKey = false;
                mag.lift(Ability.byId(arg));
            }
            case SECT -> turn();
            case TRIGGER -> mag.trigger(arg);
            case UPROOT -> mag.uproot(arg);
            case FLIGHT -> toggleFlight(arg != 0);
            case TURBO -> setTurbo(arg != 0);
            case LANDED -> landed(arg);
            case SCROLL -> {
                if (grip != null) grip.scroll(arg > 0 ? 1 : -1);
            }
            case PUNCH -> punch(arg - 1);
            default -> { }
        }
    }

    /** Cada poder tiene su propio apartado en el inventario. */
    private void openMenu(boolean metal) {
        data.fillAltar(metal);
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inv, p) -> new PowerMenu(id, inv, data.items, metal),
                Component.translatable(metal ? "power.telequinesis.iron" : "power.telequinesis.mind")), buf -> buf.writeBoolean(metal));
    }

    /** El apartado que se está viendo: con un gólem en la mano sale el suyo. */
    private Sect sect() {
        return grip != null && grip.target instanceof IronGolem ? Sect.GOLEM : data.sect;
    }

    /** La tecla del magnetismo: si ya lo está usando pasa al otro apartado; si está con la telequinesis, la deja y lo enciende. */
    private void turn() {
        if (grip != null && grip.target instanceof IronGolem) return;
        if (data.sect.metal()) {
            data.sect = data.sect == Sect.MAG1 ? Sect.MAG2 : Sect.MAG1;
            sound(ModRegistry.S_TICK.get(), 0.6f, 1.2f);
            return;
        }
        if (!data.has(true)) {
            say("no_magnet");
            return;
        }
        // son dos poderes aparte: lo que traía con uno se suelta; el vuelo sigue
        dropAll();
        data.sect = Sect.MAG1;
        anim(ClipId.ATTRACT);
        sound(ModRegistry.S_RING.get(), 0.7f, 1f);
    }

    private void cast(Ability a, boolean sneaking) {
        if (a == Ability.GRAB) {
            if (!mag.domed()) grabKey(sneaking);
            return;
        }
        // a la mitad de un esfuerzo no se puede empezar otro; el escudo siempre se puede poner
        if (act != null && a != Ability.SHIELD || mag.domed() && a != Ability.DOME) return;
        if (mag.cast(a)) return;
        switch (a) {
            case HEAD -> {
                headKey = true;
                head(victim());
            }
            case CRUSH -> crush();
            case SLAM -> flail();
            case HEART -> heart();
            case WAVE -> wave();
            case SPIKES -> spikes();
            case SLICE -> slice();
            case BLENDER -> blender();
            case TEAR -> tear();
            case HURL -> hurl();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ energía

    boolean busy() {
        return act != null;
    }

    boolean on() {
        return data.active;
    }

    boolean doing(Ability a) {
        return act != null && act.ability == a;
    }

    boolean spent() {
        return exhausted;
    }

    @Nullable
    Grip grip() {
        return grip;
    }

    /** Espera corta sin gastar energía. @return false si todavía no toca. */
    boolean cool(Ability a, int ticks) {
        if (data.cooldown[a.ordinal()] > 0) return false;
        data.cooldown[a.ordinal()] = ticks;
        return true;
    }

    private boolean creative() {
        return player.getAbilities().instabuild;
    }

    boolean spend(double amount) {
        idle = 0;
        double cost = creative() ? 0 : amount * Config.ENERGY_COST.get();
        if (cost <= 0) return true;
        data.energy -= (float) cost;
        if (data.energy <= 0f) {
            data.energy = 0f;
            if (!exhausted) {
                exhausted = true;
                stopAll();
                fx(FxType.EMPTY, chest(), Vec3.ZERO, 1f);
                sound(ModRegistry.S_SLEEP.get(), 0.9f, 0.7f);
            }
            return false;
        }
        return true;
    }

    boolean ready(Ability a) {
        if (exhausted || data.cooldown[a.ordinal()] > 0) return false;
        double cost = creative() ? 0 : a.cost * Config.ENERGY_COST.get();
        if (data.energy < cost) {
            say("no_energy");
            return false;
        }
        spend(a.cost);
        data.cooldown[a.ordinal()] = a.cooldown;
        return !exhausted;
    }

    void say(String key) {
        player.displayClientMessage(Component.translatable("message.telequinesis." + key), true);
    }

    // ------------------------------------------------------------------ encender / apagar

    private void toggle() {
        if (data.active) {
            deactivate();
            return;
        }
        if (!data.hasPower()) {
            say("no_power");
            return;
        }
        // enciende la telequinesis; si solo trae el núcleo magnético, el magnetismo
        wake(!data.has(false));
    }

    private void wake(boolean metal) {
        data.sect = metal ? Sect.MAG1 : Sect.TELE;
        data.active = true;
        if (metal) sound(ModRegistry.S_RING.get(), 0.7f, 1f);
        anim(ClipId.AWAKEN);
        sound(ModRegistry.S_AWAKEN.get(), 1.1f, 0.85f);
        later(ClipId.AWAKEN.strike, () -> {
            if (!data.active) return;
            fx(FxType.AWAKEN, player.position(), Vec3.ZERO, 1f);
            sound(ModRegistry.S_SLAM.get(), 0.9f, 1.25f);
            for (Entity e : around(4.5)) knock(e, 0.75, 0.3);
        });
    }

    public void deactivate() {
        if (!data.active) return;
        stopAll();
        data.active = false;
        anim(ClipId.SLEEP);
        fx(FxType.SLEEP, player.position(), Vec3.ZERO, 1f);
        sound(ModRegistry.S_SLEEP.get(), 0.9f, 1f);
    }

    private void stopAll() {
        dropAll();
        setFlying(false);
    }

    /** Suelta todo, menos el vuelo. */
    private void dropAll() {
        cancelAct();
        letGo();
        headKey = false;
        mag.stop();
        stuck.clear();
        if (vortex != null) Net.act(player, Ability.BLENDER, 0, -1, vortex);
        vortex = null;
    }

    /** Si cruzó un portal, lo que estaba haciendo se quedó del otro lado. Solo sigue volando. */
    private void arrive() {
        if (player.serverLevel() == place) return;
        tasks.clear();
        cancelAct();
        letGo();
        headKey = false;
        stuck.clear();
        vortex = null;
        mag.stop();
        place = player.serverLevel();
        mag.arrive(place);
    }

    /** Este cuerpo ya no se va a usar: lo que traía flotando hecho cuchilla pasa al nuevo. */
    void leave(Player now) {
        for (ItemStack s : mag.salvage()) now.getInventory().placeItemBackInInventory(s);
        shutdown();
    }

    /** El jugador se fue o cambió de cuerpo. */
    public void shutdown() {
        stopAll();
        tasks.clear();
        data.active = false;
    }

    // ------------------------------------------------------------------ cada tick

    public void tick() {
        arrive();
        for (int i = 0; i < data.cooldown.length; i++) if (data.cooldown[i] > 0) data.cooldown[i]--;
        if (punchWait > 0) punchWait--;
        if (comboTimer > 0 && --comboTimer == 0) combo = 0;
        if (data.active && (!data.has(data.sect.metal()) || player.isSpectator() || !player.isAlive())) deactivate();

        for (Task t : new ArrayList<>(tasks)) {
            if (--t.left[0] <= 0) {
                tasks.remove(t);
                t.run.run();
            }
        }

        if (data.active) {
            tickGrip();
            tickAct();
            tickFlight();
            tickStuck();
            tickVortex();
            mag.tick();
        }
        idle++;
        if (idle > 12) data.energy = Math.min(PsiData.MAX_ENERGY, data.energy + 1.1f);
        if (exhausted && data.energy >= 18f) exhausted = false;
        vitality.tick();
        sync();
    }

    void later(int ticks, Runnable r) {
        if (ticks <= 0) r.run();
        else tasks.add(new Task(new int[]{ticks}, r));
    }

    // ------------------------------------------------------------------ esfuerzo

    void start(Ability a, int len, @Nullable LivingEntity v, Vec3 at, IntConsumer each, Runnable end) {
        act = new Act(a, len, v, each, end, new int[1]);
        Net.act(player, a, len, v == null ? -1 : v.getId(), at);
    }

    private void tickAct() {
        if (act == null) return;
        Act a = act;
        if (a.v != null && (grip == null || grip.target != a.v || !a.v.isAlive() || a.v.isRemoved())) {
            cancelAct();
            return;
        }
        a.t[0]++;
        if (a.each != null) a.each.accept(a.t[0]);
        if (act != a || a.t[0] < a.len) return;
        act = null;
        a.end.run();
    }

    void cancelAct() {
        if (act == null) return;
        act = null;
        Net.act(player, null, 0, -1, Vec3.ZERO);
    }

    /** Al terminar algo: si murió no queda nada que sostener; si aguantó, se le suelta. */
    void over(boolean dead, ClipId clip) {
        if (clip != null) anim(clip);
        if (dead && grip != null) {
            grip.drop();
            grip = null;
        } else {
            letGo();
        }
    }

    // ------------------------------------------------------------------ a quién

    @Nullable
    LivingEntity victim() {
        if (grip != null && grip.target instanceof LivingEntity l) return l;
        return Aim.victim(player, GRAB_RANGE, 0.955);
    }

    /** Se asegura de tenerlo bien sujeto, quieto en un punto. */
    void take(LivingEntity v, double lift) {
        if (grip == null || grip.target != v) {
            letGo();
            mag.release(v);
            grip = new Grip(player, v, Mth.clamp(v.distanceTo(player), 3.0, 24.0));
        }
        grip.anchor = v.position().add(0, lift, 0);
    }

    // ------------------------------------------------------------------ R: agarrar

    private void grabKey(boolean block) {
        if (grip != null) {
            cancelAct();
            letGo();
            return;
        }
        if (exhausted || act != null || data.cooldown[Ability.GRAB.ordinal()] > 0) return;
        mag.lift(Ability.DOME);
        Entity e = block ? null : Aim.victim(player, GRAB_RANGE, 0.955);
        if (e == null && !block) e = Aim.entity(player, GRAB_RANGE);
        if (e != null && Grip.isHeld(e)) return;
        if (e == null && block) e = ripAimed();
        anim(ClipId.GRAB);
        if (e == null) {
            data.cooldown[Ability.GRAB.ordinal()] = 6;
            say(block ? "no_block" : "nobody");
            return;
        }
        if (!ready(Ability.GRAB)) return;
        seize(e);
    }

    private void seize(Entity e) {
        mag.release(e);
        grip = new Grip(player, e, Mth.clamp(e.distanceTo(player), 4.0, 12.0));
        fx(FxType.GRAB, Aim.center(e), Vec3.ZERO, (float) Math.max(e.getBbWidth(), e.getBbHeight() * 0.6));
        soundAt(e.position(), ModRegistry.S_GRAB.get(), 1f, 1.05f - grip.strain * 0.4f);
    }

    /** Lo agarra con el imán. */
    boolean hold(Entity e) {
        if (grip != null || Grip.isHeld(e)) return false;
        anim(ClipId.GRAB);
        if (!ready(Ability.GRAB)) return false;
        seize(e);
        return true;
    }

    /** Ya lo trae en la mano, sin animación ni espera. */
    void carry(Entity e, double dist) {
        if (grip != null) letGo();
        grip = new Grip(player, e, dist);
    }

    /** Suelta lo que tenga en la mano. */
    void release() {
        cancelAct();
        letGo();
    }

    /** Lo suelta quieto, sin aventarlo ni mover la mano. */
    void free() {
        if (grip == null) return;
        cancelAct();
        grip.drop();
        grip = null;
    }

    @Nullable
    private Entity ripAimed() {
        BlockHitResult hit = Aim.block(player, 24);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        ServerLevel level = player.serverLevel();
        if (!Terrain.rippable(level, pos, level.getBlockState(pos), 30f) || !Terrain.allowed(player, pos)) return null;
        soundAt(Vec3.atCenterOf(pos), ModRegistry.S_RIP.get(), 1f, 1.1f);
        return Terrain.rip(player, pos, true);
    }

    private void tickGrip() {
        if (grip == null) return;
        Grip g = grip;
        boolean ok = g.tick();
        if (grip != g) return;
        if (!ok) {
            // se murió de un azotón contra la pared, o se fue
            grip = null;
            g.drop();
            cancelAct();
            anim(ClipId.RELEASE);
            return;
        }
        spend(0.02 + g.strain * g.strain * 0.16);
    }

    void letGo() {
        if (grip == null) return;
        Grip g = grip;
        grip = null;
        g.release();
        anim(ClipId.RELEASE);
    }

    // ------------------------------------------------------------------ clic izquierdo: abrirlo

    private void tear() {
        if (grip == null) return;
        if (grip.target instanceof DebrisEntity d && d.isBall()) {
            hurl();
            return;
        }
        if (grip.strip && grip.target instanceof LivingEntity l && Alloy.armored(l) > 0) {
            mag.peel(l);
            return;
        }
        if (grip.target instanceof DebrisEntity d) {
            // a un bloque lo hace polvo
            anim(ClipId.CRUSH_END);
            fx(FxType.IMPACT, Aim.center(d), Vec3.ZERO, 1.2f);
            sound(ModRegistry.S_HIT.get(), 1f, 0.8f);
            for (int i = 0; i < 12 && !d.isRemoved(); i++) if (d.crumble()) break;
            letGo();
            return;
        }
        if (!(grip.target instanceof LivingEntity v) || !ready(Ability.TEAR)) return;
        int len = Math.round(22 + grip.strain * 22);
        grip.close = true;
        sound(ModRegistry.S_HOLD_STRAIN.get(), 0.9f, 32f / len);
        start(Ability.TEAR, len, v, v.position(), t -> {
            double k = t / (double) len;
            if (k > 0.25 && t % 4 == 0) {
                soundAt(v.position(), ModRegistry.S_FLESH.get(), (float) (0.6 + 0.6 * k), (float) (0.75 + 0.35 * k));
                soundAt(v.position(), ModRegistry.S_BONE.get(), (float) (0.5 + 0.6 * k), 0.8f + player.getRandom().nextFloat() * 0.35f);
            }
            // grita
            if (t == len * 2 / 5 || t == len * 3 / 4) scream(v);
        }, () -> {
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
            boolean dead = Carnage.hit(player, v, Gore.TEAR, 200, right, 1.25f);
            if (!dead) fx(FxType.IMPACT, Aim.center(v), look, 1.5f);
            over(dead, ClipId.TEAR_END);
        });
    }

    /** Un daño mínimo, solo para que se queje. */
    void scream(LivingEntity v) {
        if (v.getHealth() > 2f) {
            v.invulnerableTime = 0;
            v.hurt(ModRegistry.damage(v.level(), null, player), 1f);
        }
    }

    // ------------------------------------------------------------------ clic derecho: estrellarlo

    private void hurl() {
        if (grip == null || !ready(Ability.HURL)) return;
        Grip mine = grip;
        int len = Math.round(9 + grip.strain * 9);
        grip.windup = len;
        LivingEntity v = grip.target instanceof LivingEntity l ? l : null;
        sound(ModRegistry.S_HOLD_STRAIN.get(), 0.7f, 38f / len);
        start(Ability.HURL, len, v, mine.target.position(), null, () -> {
            if (grip != mine) return;
            grip = null;
            Vec3 at = Aim.center(mine.target);
            fx(FxType.LAUNCH, at, player.getLookAngle(), (float) Math.max(0.8, mine.target.getBbWidth() * 1.2));
            sound(ModRegistry.S_THROW.get(), 1.3f, 1.0f - mine.strain * 0.3f);
            anim(ClipId.THROW_END);
            mine.launch();
        });
    }

    // ------------------------------------------------------------------ Z: reventar cabeza

    private void head(@Nullable LivingEntity v) {
        if (v == null) {
            anim(ClipId.GRAB);
            say("nobody");
            return;
        }
        if (!ready(Ability.HEAD)) return;
        take(v, 0.12);
        soundAt(v.position(), ModRegistry.S_PRESSURE.get(), 1f, 1f);
        start(Ability.HEAD, 14, v, v.position(), t -> {
            if (t == 5) scream(v);
            if (t == 9) soundAt(v.position(), ModRegistry.S_BONE.get(), 0.9f, 1.2f);
        }, () -> {
            boolean dead = Carnage.hit(player, v, Gore.HEAD, 110, player.getLookAngle(), 1f);
            over(dead, ClipId.HEAD_END);
            if (headKey) later(3, () -> {
                if (headKey && data.active && act == null && grip == null) {
                    LivingEntity next = Aim.victim(player, GRAB_RANGE, 0.80);
                    if (next != null) {
                        data.cooldown[Ability.HEAD.ordinal()] = 0;
                        head(next);
                    }
                }
            });
        });
    }

    // ------------------------------------------------------------------ X: triturar

    private void crush() {
        LivingEntity v = victim();
        if (v == null) {
            anim(ClipId.GRAB);
            say("nobody");
            return;
        }
        if (!ready(Ability.CRUSH)) return;
        take(v, 1.1);
        start(Ability.CRUSH, 28, v, v.position(), t -> {
            if (t % 6 == 4) {
                soundAt(v.position(), ModRegistry.S_BONE.get(), 1.2f, 0.7f + t * 0.012f);
                soundAt(v.position(), ModRegistry.S_FLESH.get(), 0.9f, 0.7f + t * 0.01f);
                if (t < 20) scream(v);
            }
        }, () -> over(Carnage.hit(player, v, Gore.CRUSH, 150, new Vec3(0, -1, 0), 1f), ClipId.CRUSH_END));
    }

    // ------------------------------------------------------------------ C: azotar

    private void flail() {
        LivingEntity v = victim();
        if (v == null) {
            anim(ClipId.GRAB);
            say("nobody");
            return;
        }
        if (!ready(Ability.SLAM)) return;
        take(v, 0);
        grip.scripted = true;
        Vec3 from = v.position();
        sound(ModRegistry.S_GRAB.get(), 1f, 0.8f);
        start(Ability.SLAM, Flail.LEN, v, from, t -> {
            Vec3 at = Flail.at(player.position(), player.getYRot(), t, from);
            double floor = Aim.ground(player, new Vec3(at.x, player.getY() + 1.2, at.z), 4);
            if (v instanceof ServerPlayer other) other.teleportTo(at.x, Math.max(at.y, floor + 0.02), at.z);
            else v.setPos(at.x, Math.max(at.y, floor + 0.02), at.z);
            v.setDeltaMovement(Vec3.ZERO);
            v.hasImpulse = true;
            int hit = Flail.hitAt(t);
            if (hit < 0) {
                if ((t - Flail.LIFT) % Flail.BEAT == 0) sound(ModRegistry.S_THROW.get(), 0.6f, 0.8f);
                return;
            }
            boolean end = hit == Flail.HITS - 1;
            Vec3 floorAt = new Vec3(at.x, floor, at.z);
            Net.fx(player, FxType.FLAIL, floorAt, Flail.dir(t, player.getYRot()), end ? 2.2f : 1.3f);
            soundAt(floorAt, ModRegistry.S_SLAM.get(), end ? 1.6f : 1f, end ? 0.85f : 1.15f);
            soundAt(floorAt, ModRegistry.S_BONE.get(), 1f, 0.8f + 0.1f * hit);
            Terrain.shatter(player, floorAt, end ? 2.5 : 1.6, 0.35f, 12);
            for (Entity e : v.level().getEntities(v, v.getBoundingBox().inflate(1.2), x -> x instanceof LivingEntity && Aim.movable(x, player) && !Grip.isHeld(x))) {
                if (!Carnage.hit(player, (LivingEntity) e, Gore.BURST, 12, new Vec3(0, 1, 0), 1f)) knock(e, 0.9, 0.5);
            }
            if (Carnage.hit(player, v, Gore.SPLAT, end ? 70 : 7, new Vec3(0, 1, 0), end ? 1.6f : 1.1f)) {
                cancelAct();
                over(true, null);
            }
        }, () -> over(false, null));
    }

    // ------------------------------------------------------------------ G: arrancar el corazón

    private void heart() {
        LivingEntity v = victim();
        if (v == null) {
            anim(ClipId.GRAB);
            say("nobody");
            return;
        }
        if (!ready(Ability.HEART)) return;
        take(v, 0.3);
        anim(ClipId.HEART);
        soundAt(v.position(), ModRegistry.S_HEARTBEAT.get(), 1.3f, 1f);
        start(Ability.HEART, ClipId.HEART.strike, v, v.position(), t -> {
            if (t == 6) scream(v);
            if (t == ClipId.HEART.strike - 4) soundAt(v.position(), ModRegistry.S_FLESH.get(), 1.1f, 0.9f);
        }, () -> {
            Vec3 toMe = chest().subtract(Aim.center(v)).normalize();
            boolean dead = Carnage.hit(player, v, Gore.HEART, 110, toMe, 1f);
            over(dead, null);
            // lo aprieta en la mano
            if (dead) later(15, () -> {
                if (!data.active) return;
                fx(FxType.HEART_SQUEEZE, chest(), player.getLookAngle(), Blood.of(v).ordinal());
                sound(ModRegistry.S_SPLAT.get(), 1f, 1.2f);
            });
        });
    }

    // ------------------------------------------------------------------ B: onda brutal

    private void wave() {
        if (!ready(Ability.WAVE)) return;
        letGo();
        anim(ClipId.WAVE);
        sound(ModRegistry.S_HOLD_STRAIN.get(), 0.8f, 2.6f);
        later(ClipId.WAVE.strike, () -> {
            if (!data.active) return;
            Vec3 c = chest();
            fx(FxType.WAVE, player.position(), player.getLookAngle(), (float) WAVE_RADIUS);
            sound(ModRegistry.S_PUSH.get(), 1.8f, 0.8f);
            sound(ModRegistry.S_BOOM.get(), 1.4f, 0.9f);
            for (Entity e : around(WAVE_RADIUS)) {
                double d = Aim.center(e).distanceTo(c), k = 1 - d / (WAVE_RADIUS + 2);
                Vec3 out = Aim.center(e).subtract(c).add(0, 0.35, 0).normalize();
                if (e instanceof LivingEntity l && Carnage.hit(player, l, d < 5.5 ? Gore.MIST : Gore.BURST, 6 + 52 * k * k, out, (float) (0.9 + k))) continue;
                if (e instanceof Projectile p) claim(p);
                shove(e, out.scale(3.0 * k + 0.5).scale(1.2 - Mass.strain(Mass.of(e)) * 0.8), true);
            }
            Terrain.shatter(player, c, 6.0, 0.35f, 110);
            if (!player.onGround() && !flying) nudge(new Vec3(0, 0.5, 0));
        });
    }

    // ------------------------------------------------------------------ H: empalar

    private void spikes() {
        if (!ready(Ability.SPIKES)) return;
        letGo();
        anim(ClipId.RIP);
        later(ClipId.RIP.strike, () -> {
            if (!data.active) return;
            sound(ModRegistry.S_RIP.get(), 1.5f, 0.8f);
            fx(FxType.RIP, player.position(), Vec3.ZERO, 1f);
            List<LivingEntity> list = new ArrayList<>();
            for (Entity e : Aim.cone(player, 20, 0.62, x -> x instanceof LivingEntity && Aim.movable(x, player) && !Grip.isHeld(x))) {
                if (list.size() < 7) list.add((LivingEntity) e);
            }
            if (list.isEmpty()) {
                // sin nadie enfrente: una hilera de estacas hacia donde mira
                Vec3 f = flat(player.getLookAngle());
                for (int i = 0; i < 7; i++) {
                    int n = i;
                    later(1 + i * 2, () -> spike(player.position().add(f.scale(3 + n * 1.7)), 1.6f + (n % 3) * 0.5f, null));
                }
                return;
            }
            for (LivingEntity v : list) {
                later((int) (v.distanceTo(player) * 0.7), () -> {
                    if (!v.isAlive() || v.isRemoved()) return;
                    spike(v.position(), Math.max(2.2f, v.getBbHeight() * 0.75f + 1.5f), v);
                });
            }
        });
    }

    private void spike(Vec3 near, float height, @Nullable LivingEntity v) {
        double floor = Aim.ground(player, near.add(0, 1.0, 0), 7);
        Vec3 base = new Vec3(near.x, floor, near.z);
        Net.fx(player.serverLevel(), FxType.SPIKE, v == null ? -1 : v.getId(), base, Vec3.ZERO, height);
        soundAt(base, ModRegistry.S_SLAM.get(), 0.8f, 1.5f);
        for (Entity e : player.level().getEntities(player, AABB.ofSize(base.add(0, height * 0.5, 0), 1.3, height, 1.3), x -> x != v && x instanceof LivingEntity && Aim.movable(x, player))) {
            if (!Carnage.hit(player, (LivingEntity) e, Gore.BURST, 14, new Vec3(0, 1, 0), 1f)) shove(e, new Vec3(0, 0.9, 0), true);
        }
        if (v == null) return;
        soundAt(base, ModRegistry.S_FLESH.get(), 1.1f, 0.8f);
        Vec3 hang = base.add(0, height * 0.62 - v.getBbHeight() * 0.42, 0);
        if (!Carnage.hit(player, v, Gore.IMPALE, 15, new Vec3(0, 1, 0), height)) stuck.add(new Stuck(v, hang, new int[]{64}));
    }

    private void tickStuck() {
        for (Iterator<Stuck> it = new ArrayList<>(stuck).iterator(); it.hasNext(); ) {
            Stuck s = it.next();
            if (!s.v.isAlive() || s.v.isRemoved() || s.v.level() != player.level() || --s.left[0] <= 0 || Grip.isHeld(s.v)) {
                stuck.remove(s);
                continue;
            }
            Grip.calm(s.v);
            s.v.setDeltaMovement(s.at.subtract(s.v.position()).scale(0.6));
            s.v.hurtMarked = true;
            s.v.hasImpulse = true;
            if (s.left[0] % 10 == 0) {
                if (Carnage.hit(player, s.v, Gore.IMPALE, 4, new Vec3(0, 1, 0), 0f)) stuck.remove(s);
                else soundAt(s.v.position(), ModRegistry.S_FLESH.get(), 0.6f, 1.1f);
            }
        }
    }

    // ------------------------------------------------------------------ N: rebanar

    private void slice() {
        if (!ready(Ability.SLICE)) return;
        slashLeft = !slashLeft;
        ClipId clip = slashLeft ? ClipId.SLASH_LEFT : ClipId.SLASH_RIGHT;
        anim(clip);
        float roll = (slashLeft ? 1 : -1) * (14f + player.getRandom().nextFloat() * 16f);
        later(clip.strike, () -> {
            if (!data.active) return;
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = right.cross(look).normalize();
            double a = Math.toRadians(roll);
            // normal del plano de corte, ladeada
            Vec3 n = up.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
            fx(FxType.SLASH, player.getEyePosition().add(0, -0.25, 0).add(look.scale(0.8)), look, roll);
            sound(ModRegistry.S_BLADE.get(), 1.2f, 0.95f + player.getRandom().nextFloat() * 0.15f);
            Vec3 eye = player.getEyePosition();
            for (Entity e : Aim.cone(player, 18, 0.60, x -> x instanceof LivingEntity && Aim.movable(x, player))) {
                // solo a quien cruza el plano, con holgura para los bajitos
                double off = Math.abs(Aim.center(e).subtract(eye).dot(n));
                if (off > e.getBbHeight() * 0.62 + 2.0) continue;
                later((int) (e.distanceTo(player) / 6.0), () -> {
                    if (e.isRemoved()) return;
                    if (!Carnage.hit(player, (LivingEntity) e, Gore.SLICE, 60, n, 1f)) shove(e, look.scale(0.5).add(0, 0.2, 0), false);
                });
            }
            for (int i = 1; i <= 8; i++) Terrain.shatter(player, eye.add(look.scale(i * 1.6)), 1.2, 0.25f, 14);
        });
    }

    // ------------------------------------------------------------------ J: licuadora

    private void blender() {
        if (vortex != null || !ready(Ability.BLENDER)) return;
        letGo();
        anim(ClipId.VORTEX);
        later(ClipId.VORTEX.strike, () -> {
            if (!data.active) return;
            LivingEntity v = Aim.victim(player, 26, 0.93);
            Vec3 at = v != null ? v.position() : Aim.point(player, 20);
            vortex = new Vec3(at.x, Aim.ground(player, at, 8), at.z);
            vortexTicks = 0;
            Net.act(player, Ability.BLENDER, VORTEX_TICKS, -1, vortex);
            soundAt(vortex, ModRegistry.S_BLENDER.get(), 2.2f, 1f);
        });
    }

    private void tickVortex() {
        if (vortex == null) return;
        vortexTicks++;
        idle = 0;
        Vec3 c = vortex;
        boolean end = vortexTicks >= VORTEX_TICKS;
        AABB box = new AABB(c.x - VORTEX_RADIUS, c.y - 1.5, c.z - VORTEX_RADIUS, c.x + VORTEX_RADIUS, c.y + 8, c.z + VORTEX_RADIUS);
        for (Entity e : player.level().getEntities(player, box, x -> Aim.movable(x, player) && !Grip.isHeld(x))) {
            Vec3 in = new Vec3(c.x - e.getX(), 0, c.z - e.getZ());
            double d = in.length();
            if (d > VORTEX_RADIUS) continue;
            if (end) {
                shove(e, in.scale(-1.1 / Math.max(d, 0.3)).add(0, 0.8, 0), true);
                continue;
            }
            // gira, lo jala al centro y lo levanta
            double k = 1 - d / (VORTEX_RADIUS + 1), heavy = 1.1 - Mass.strain(Mass.of(e)) * 0.6;
            Vec3 n = d < 0.05 ? new Vec3(1, 0, 0) : in.scale(1 / d);
            Vec3 swirl = new Vec3(-n.z, 0, n.x).scale((0.35 + 0.75 * k) * heavy);
            double want = c.y + 1.3 + (e.getId() % 4) * 0.55 - e.getY();
            e.setDeltaMovement(swirl.add(n.scale((d - 1.5) * 0.12 * heavy)).add(0, Mth.clamp(want * 0.12, -0.25, 0.45), 0));
            e.hurtMarked = true;
            e.hasImpulse = true;
            Grip.calm(e);
            if (e instanceof LivingEntity l && d < 3.4 && (vortexTicks + e.getId()) % 5 == 0) {
                if (Carnage.hit(player, l, Gore.SHRED, 5, new Vec3(-n.z, 0.6, n.x).normalize(), 1.2f)) soundAt(l.position(), ModRegistry.S_BURST.get(), 1.1f, 1.1f);
                else soundAt(l.position(), ModRegistry.S_FLESH.get(), 0.7f, 1.2f);
            }
        }
        if (vortexTicks % 6 == 0) Terrain.shatter(player, c.add(0, 1, 0), 2.6, 0.3f, 6);
        if (!end) return;
        vortex = null;
        Net.fx(player.serverLevel(), FxType.VORTEX_END, player.getId(), c.add(0, 1.6, 0), Vec3.ZERO, 6f);
        soundAt(c, ModRegistry.S_BOOM.get(), 1.4f, 0.8f);
    }

    // ------------------------------------------------------------------ golpes

    private static final ClipId[] COMBO = {ClipId.PUNCH_RIGHT, ClipId.PUNCH_LEFT, ClipId.UPPERCUT, ClipId.PUNCH_LEFT, ClipId.KICK};

    /** @param foe con quién está peleando, o -1 */
    private void punch(int foe) {
        if (punchWait > 0 || grip != null || act != null || !player.getMainHandItem().isEmpty()) return;
        ClipId clip = COMBO[combo];
        boolean heavy = clip == ClipId.UPPERCUT || clip == ClipId.KICK;
        combo = (combo + 1) % COMBO.length;
        comboTimer = 24;
        punchWait = heavy ? 9 : 6;
        anim(clip);
        later(clip.strike, () -> {
            if (!data.active) return;
            spend(heavy ? 1.6 : 0.8);
            double speed = player.getDeltaMovement().length();
            double base = (heavy ? 38 : 26) + Math.min(16, flying && turbo ? 16 : speed * 8);
            Vec3 look = player.getLookAngle();
            Vec3 at = player.getEyePosition().add(look.scale(1.7)).add(0, -0.25, 0);
            Vec3 way = clip == ClipId.UPPERCUT ? new Vec3(look.x * 0.4, 1, look.z * 0.4).normalize() : look;
            int n = 0;
            List<Entity> near = new ArrayList<>(Aim.cone(player, 5.0, 0.76, x -> Aim.movable(x, player) && !(x instanceof DebrisEntity)));
            // primero el que trae en la mira
            Entity mark = foe < 0 ? null : player.level().getEntity(foe);
            if (mark instanceof LivingEntity && Aim.movable(mark, player) && Aim.center(mark).distanceTo(player.getEyePosition()) < 5.5 + mark.getBbWidth() && player.hasLineOfSight(mark)) {
                near.remove(mark);
                near.add(0, mark);
            }
            for (Entity e : near) {
                if (n++ >= (heavy ? 4 : 2)) break;
                if (n == 1) at = Aim.center(e).subtract(look.scale(e.getBbWidth() * 0.6));
                if (e instanceof LivingEntity l && Carnage.hit(player, l, Gore.BURST, base, way, heavy ? 1.4f : 1.1f)) continue;
                double f = (heavy ? 1.9 : 0.9) * (1.15 - Mass.strain(Mass.of(e)) * 0.75);
                shove(e, clip == ClipId.UPPERCUT ? way.scale(f * 0.8) : look.scale(f).add(0, 0.22 * f, 0), heavy);
            }
            fx(FxType.PUNCH, at, way, heavy ? 1.5f : 1f);
            sound(ModRegistry.S_PUNCH.get(), heavy ? 1.2f : 0.9f, heavy ? 0.8f : 1f + player.getRandom().nextFloat() * 0.15f);
            if (n > 0) soundAt(at, ModRegistry.S_BONE.get(), heavy ? 1f : 0.6f, 0.9f + player.getRandom().nextFloat() * 0.3f);
        });
    }

    // ------------------------------------------------------------------ vuelo

    private void toggleFlight(boolean on) {
        if (on == flying) return;
        if (on) {
            if (player.isPassenger() || player.isFallFlying() || !ready(Ability.FLIGHT)) return;
            setFlying(true);
            anim(ClipId.TAKEOFF);
            fx(FxType.TAKEOFF, player.position(), new Vec3(0, 1, 0), 1f);
            sound(ModRegistry.S_TAKEOFF.get(), 1.5f, 1f);
        } else {
            setFlying(false);
        }
    }

    private void setFlying(boolean on) {
        flying = on;
        if (!on) turbo = false;
        // en servidores que prohíben volar, esto evita la expulsión
        if (on && !player.getAbilities().mayfly && player.getServer() != null && !player.getServer().isFlightAllowed()) {
            gaveFlight = true;
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
        } else if (!on && gaveFlight) {
            gaveFlight = false;
            player.getAbilities().mayfly = player.isCreative() || player.isSpectator();
            if (!player.getAbilities().mayfly) player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    private void setTurbo(boolean on) {
        if (on == turbo || on && (!flying || exhausted)) return;
        turbo = on;
        if (!on) return;
        anim(ClipId.BOOST);
        later(ClipId.BOOST.strike, () -> {
            if (!turbo) return;
            fx(FxType.BOOST, chest(), player.getLookAngle(), 1f);
            sound(ModRegistry.S_BOOM.get(), 1.7f, 1f);
        });
    }

    private void tickFlight() {
        if (!flying) return;
        player.resetFallDistance();
        if (player.isPassenger() || player.isFallFlying() || player.isSleeping()) {
            setFlying(false);
            return;
        }
        spend(turbo ? 0.10 : 0.008);
        if (!turbo) return;
        // a toda velocidad atraviesa a quien se le ponga enfrente
        Vec3 look = player.getLookAngle();
        for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(0.9).expandTowards(look.scale(2.4)),
                x -> x instanceof LivingEntity && Aim.movable(x, player) && !Grip.isHeld(x))) {
            LivingEntity l = (LivingEntity) e;
            if (l.invulnerableTime > 12) continue;
            boolean dead = Carnage.hit(player, l, Gore.MIST, 55, look, 1.8f);
            fx(FxType.IMPACT, Aim.center(e), look, 1f);
            sound(dead ? ModRegistry.S_BURST.get() : ModRegistry.S_HIT.get(), 1.2f, 1f);
            if (!dead) {
                l.invulnerableTime = 20;
                shove(e, look.scale(2.0).add(0, 0.4, 0), true);
            }
        }
    }

    /** El cliente avisa que terminó el vuelo tocando suelo; {@code force}: velocidad de caída por 100. */
    private void landed(int force) {
        float f = Mth.clamp(force / 100f, 0f, 4f);
        if (f < 0.45f) return;
        anim(f > 1.0f ? ClipId.SLAM_LAND : ClipId.LAND);
        fx(FxType.LAND, player.position(), Vec3.ZERO, Math.min(2.6f, f * 1.3f));
        sound(ModRegistry.S_SLAM.get(), Math.min(1.5f, 0.4f + f * 0.6f), 1f);
        if (f > 1.0f) for (Entity e : around(3.5)) {
            if (e instanceof LivingEntity l && Carnage.hit(player, l, Gore.SPLAT, 10 * f, new Vec3(0, 1, 0), 1f)) continue;
            knock(e, 0.9, 0.5);
        }
    }

    /** Con el poder encendido una caída no mata. */
    public boolean softenFall() {
        return data.active;
    }

    // ------------------------------------------------------------------ resistencia

    /** Con el poder encendido el cuerpo aguanta mucho más. */
    public float soften(float amount) {
        return data.active && Config.TOUGH.get() ? amount * 0.35f : amount;
    }

    /** El escudo o las láminas pararon el golpe. */
    public boolean blocks(DamageSource source, float amount) {
        return data.active && mag.blocks(source, amount);
    }

    /** Lo mismo con una explosión, que además lo empujaría. */
    public boolean stops(Vec3 blast) {
        return data.active && mag.stops(blast);
    }

    /** Quien empieza a verlo se entera del metal que trae. */
    public void tell(ServerPlayer viewer) {
        mag.tell(viewer);
    }

    /** @return true si la flecha (o lo que sea) rebotó en el aire antes de tocarlo. */
    public boolean deflect(Projectile p) {
        if (!data.active || exhausted || !Config.TOUGH.get() || p.getOwner() == player) return false;
        Vec3 v = p.getDeltaMovement();
        Vec3 n = p.position().subtract(chest()).normalize();
        fx(FxType.RIPPLE, chest().add(n.scale(0.9)), n, 1f);
        sound(ModRegistry.S_SHIELD_HIT.get(), 0.8f, 0.9f + player.getRandom().nextFloat() * 0.3f);
        claim(p);
        p.setDeltaMovement(n.scale(v.length() * 0.45).add(0, 0.15, 0));
        p.hurtMarked = true;
        spend(1.5);
        return true;
    }

    /** Lo que rebota ya es suyo. Las perlas y los anzuelos no: jalarían al que se cubrió. */
    void claim(Projectile p) {
        if (!(p instanceof ThrownEnderpearl) && !(p instanceof FishingHook)) p.setOwner(player);
    }

    // ------------------------------------------------------------------ ayudas

    Vec3 chest() {
        return player.position().add(0, player.getBbHeight() * 0.62, 0);
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    private List<Entity> around(double radius) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(radius), x -> Aim.movable(x, player) && x.distanceTo(player) <= radius && !Grip.isHeld(x));
    }

    private void knock(Entity e, double force, double up) {
        Vec3 d = e.position().subtract(player.position());
        d = new Vec3(d.x, 0, d.z);
        d = d.lengthSqr() < 0.01 ? player.getLookAngle() : d.normalize();
        shove(e, d.scale(force).add(0, up, 0).scale(1.15 - Mass.strain(Mass.of(e)) * 0.7), false);
    }

    /** Empujón. {@code clean}: vuela en parábola, para los golpes fuertes. */
    void shove(Entity e, Vec3 v, boolean clean) {
        if (e.isRemoved()) return;
        if (e instanceof DebrisEntity d) {
            d.release(player, v, true);
            return;
        }
        Vec3 out = clean ? v : e.getDeltaMovement().scale(0.3).add(v);
        e.setDeltaMovement(out);
        e.hurtMarked = true;
        e.hasImpulse = true;
        if (e instanceof LivingEntity) Thrown.add(e, player, out, 34, clean, false);
    }

    private void nudge(Vec3 v) {
        player.push(v.x, v.y, v.z);
        player.hurtMarked = true;
    }

    void anim(ClipId id) {
        Net.anim(player, id);
    }

    void fx(FxType t, Vec3 at, Vec3 dir, float size) {
        Net.fx(player, t, at, dir, size);
    }

    void sound(SoundEvent s, float vol, float pitch) {
        soundAt(player.position(), s, vol, pitch);
    }

    void soundAt(Vec3 p, SoundEvent s, float vol, float pitch) {
        player.level().playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, Mth.clamp(pitch, 0.5f, 2f));
    }

    // ------------------------------------------------------------------ sincronización

    public S2CState snapshot() {
        int f = 0;
        if (data.hasPower()) f |= S2CState.POWER;
        if (data.has(false)) f |= S2CState.MIND;
        if (data.has(true)) f |= S2CState.IRON;
        if (data.active) f |= S2CState.ACTIVE;
        if (flying) f |= S2CState.FLYING;
        if (turbo) f |= S2CState.TURBO;
        if (exhausted) f |= S2CState.EXHAUSTED;
        if (data.sect.metal()) f |= S2CState.MAGNET;
        f |= mag.flags(grip);
        return new S2CState(player.getId(), f, data.energy, grip == null ? -1 : grip.target.getId(), grip == null ? 0f : (float) grip.mass, data.cooldown.clone(), sect().ordinal(), mag.ammo());
    }

    private void sync() {
        S2CState now = snapshot();
        sinceSync++;
        boolean changed = last == null || now.flags() != last.flags() || now.held() != last.held() || now.entity() != last.entity() || now.sect() != last.sect() || now.ammo() != last.ammo();
        if (changed) {
            Net.toTracking(player, now);
        } else if (sinceSync >= 3 && (Math.abs(now.energy() - last.energy()) > 0.01f || sinceSync >= 40 || busyCooldown())) {
            Net.toPlayer(player, now);
        } else {
            return;
        }
        last = now;
        sinceSync = 0;
    }

    private boolean busyCooldown() {
        for (int c : data.cooldown) if (c > 0) return true;
        return false;
    }

    /** Vuelve a mandar todo en el siguiente tick (al entrar, revivir o cambiar de mundo). */
    public void resync() {
        last = null;
    }
}
