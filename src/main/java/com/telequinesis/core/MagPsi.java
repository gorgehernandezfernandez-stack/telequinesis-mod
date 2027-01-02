package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.anim.ClipId;
import com.telequinesis.block.PlateBlock;
import com.telequinesis.entity.ClodEntity;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.fx.MetalPath;
import com.telequinesis.net.FxType;
import com.telequinesis.net.Net;
import com.telequinesis.net.S2CMetal;
import com.telequinesis.net.S2CState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Magnetismo: todo lo que un jugador tiene flotando, encerrado o protegiéndolo. Corre solo en el servidor. */
final class MagPsi {
    private static final int FULL = 30, MAX = 36, CAGES = 4;
    static final double SHIELD = 3.4, RAIN_REACH = 15, RAIN_HIGH = 20;
    private static final double RANGE = 40;
    private static final int DOME_UP = 8;

    private static final Set<Entity> CAGED = Collections.newSetFromMap(new WeakHashMap<>());
    private static int next = 1;

    private final ServerPsi psi;
    private final ServerPlayer player;
    private ServerLevel level;

    /** Una pieza flotando. {@code item}: de qué objeto salió, para regresarlo; vacío si salió del suelo. */
    private record Blade(int id, Alloy metal, int shape, float size, ItemStack item) {}

    private record Lance(Alloy metal, float size, List<ItemStack> items) {}

    private static final class Cage {
        final LivingEntity v;
        final Vec3 at;

        Cage(LivingEntity v, Vec3 at) {
            this.v = v;
            this.at = at;
        }
    }

    private static final class Meteor {
        double lift, ahead;
        /** {@code let}: ya soltó la tecla. */
        boolean ready, going, let;
        int age;

        boolean roof() {
            return lift < 14.5;
        }

        double radius() {
            return MetalPath.meteorRadius(age, roof());
        }
    }

    private final List<Blade> swarm = new ArrayList<>();
    private Lance lance;
    /** Ya está tomando vuelo para aventarlo: sigue siendo suyo hasta que sale. */
    private boolean going;
    private boolean left;
    private int leftFor;
    private boolean flick;
    private int flicked = -10;
    private boolean shield;
    private int pinged;
    private final List<Cage> cages = new ArrayList<>();
    private Meteor meteor;
    private ClodEntity clod;
    private boolean domeKey;
    private int dome;
    private final List<List<BlockPos>> walls = new ArrayList<>();

    MagPsi(ServerPsi psi) {
        this.psi = psi;
        this.player = psi.player;
        this.level = player.serverLevel();
    }

    /** Ya está en otro mundo. */
    void arrive(ServerLevel now) {
        level = now;
    }

    static boolean isCaged(Entity e) {
        return CAGED.contains(e);
    }

    // ------------------------------------------------------------------ entrada

    /** @return false si esa habilidad no es de aquí. */
    boolean cast(Ability a) {
        switch (a) {
            case BLADES -> blades();
            case SHIELD -> shield();
            case RAIN -> rain();
            case CAGE -> cage();
            case FORGE -> forge();
            case UPROOT -> dropClod();
            case STRIP -> stripKey();
            case METEOR -> meteor();
            case WALL -> wall();
            case DOME -> domeKey = !psi.spent();
            case BURY -> bury();
            case SPLINTER -> splinter();
            case BALL -> ball();
            case DISMANTLE -> dismantle();
            default -> {
                return false;
            }
        }
        return true;
    }

    void lift(Ability a) {
        if (a == Ability.DOME) domeKey = false;
        if (a == Ability.METEOR && meteor != null) meteor.let = true;
    }

    void trigger(int what) {
        if (what == 1) {
            left = false;
            return;
        }
        if (what == 0) {
            left = true;
            leftFor = 0;
        }
        if (psi.busy() || psi.grip() != null || dome > 0) return;
        if (clod != null) throwClod();
        else if (meteor != null && meteor.ready && !meteor.going) throwMeteor();
        else if (lance != null && !going) throwLance();
        else if (lance == null && !swarm.isEmpty()) {
            if (what == 2) gather();
            else fire();
        }
    }

    // ------------------------------------------------------------------ cada tick

    void tick() {
        if (left && !psi.busy() && psi.grip() == null && lance == null && !swarm.isEmpty()) {
            // con el botón apretado salen todas, cada vez más seguidas
            leftFor++;
            if (leftFor >= 7 && (leftFor > 18 || (leftFor & 1) == 1)) fire();
        }
        if (pinged > 0) pinged--;
        tickShield();
        tickDome();
        tickCages();
        tickMeteor();
        if (clod != null && !clod.isAlive()) clod = null;
        else if (clod != null) carry();
    }

    /** Se acabó: todo se cae. */
    void stop() {
        left = false;
        domeKey = false;
        dome = 0;
        shield = false;
        dropSwarm();
        while (!cages.isEmpty()) open(cages.get(0));
        if (meteor != null) {
            meteor = null;
            send(S2CMetal.Kind.DROP, 2, 0, player.position());
        }
        dropClod();
    }

    int flags(Grip g) {
        int f = 0;
        if (shield) f |= S2CState.SHIELD;
        if (domeKey && dome > 0) f |= S2CState.DOME;
        if (lance != null && !going) f |= S2CState.LANCE;
        if (meteor != null && meteor.ready && !meteor.going) f |= S2CState.METEOR;
        if (clod != null) f |= S2CState.CLOD;
        if (g != null && g.strip && Alloy.armored(g.target) > 0) f |= S2CState.STRIP;
        return f;
    }

    int ammo() {
        return swarm.size();
    }

    /** Lo que otro jugador necesita saber al empezar a ver a este. */
    void tell(ServerPlayer viewer) {
        for (Blade b : swarm) Net.toPlayer(viewer, S2CMetal.of(S2CMetal.Kind.RISE, player.getId(), b.id, b.metal.ordinal(), b.shape, player.position(), Vec3.ZERO, b.size, 2f));
        if (lance != null) Net.toPlayer(viewer, S2CMetal.of(S2CMetal.Kind.LANCE, player.getId(), 0, lance.metal.ordinal(), 0, player.position(), Vec3.ZERO, lance.size, 0f));
        for (Cage c : cages) Net.toPlayer(viewer, S2CMetal.of(S2CMetal.Kind.CAGE, player.getId(), c.v.getId(), 1, 0, c.at, Vec3.ZERO, 0f, 0f));
    }

    private void send(S2CMetal.Kind kind, int a, int b, Vec3 at) {
        Net.toTracking(player, S2CMetal.of(kind, player.getId(), 0, a, b, at, Vec3.ZERO, 0f, 0f));
    }

    /** Para después, si el poder sigue encendido. */
    private void after(int ticks, Runnable r) {
        psi.later(ticks, () -> {
            if (psi.on()) r.run();
        });
    }

    private RandomSource rnd() {
        return player.getRandom();
    }

    // ------------------------------------------------------------------ cuchillas del suelo

    private void blades() {
        if (lance != null) {
            psi.say("lance");
            return;
        }
        if (swarm.size() >= FULL * 2 / 3) {
            // otra vez la misma letra: las suelta
            if (psi.cool(Ability.BLADES, 10)) dropSwarm();
            return;
        }
        if (!psi.ready(Ability.BLADES)) return;
        psi.letGo();
        dropClod();
        int want = FULL - swarm.size(), len = 26;
        int[] out = {0};
        psi.fx(FxType.BREACH, player.position(), Vec3.ZERO, 1f);
        psi.sound(ModRegistry.S_SCRAPE.get(), 1.2f, 1f);
        psi.start(Ability.BLADES, len, null, player.position(), t -> {
            // a jalones, como todo lo que cuesta
            int due = (int) Math.ceil(want * Mth.clamp((t - 3) / 19.0, 0, 1));
            for (; out[0] < due; out[0]++) sprout();
            if (t % 7 == 4) psi.soundAt(player.position(), ModRegistry.S_STICK.get(), 0.5f, 0.6f + rnd().nextFloat() * 0.2f);
        }, () -> psi.sound(ModRegistry.S_RING.get(), 0.8f, 1f));
    }

    private void sprout() {
        double a = rnd().nextDouble() * Math.PI * 2, r = 1.5 + rnd().nextDouble() * 3.4;
        Vec3 p = player.position().add(Math.cos(a) * r, 0.9, Math.sin(a) * r);
        add(new Blade(next++, Alloy.HIERRO, MetalPath.BLADE, 0.88f + rnd().nextFloat() * 0.26f, ItemStack.EMPTY), new Vec3(p.x, Aim.ground(player, p, 26), p.z), 0f);
    }

    private void add(Blade b, Vec3 from, float how) {
        swarm.add(b);
        Net.toTracking(player, S2CMetal.of(S2CMetal.Kind.RISE, player.getId(), b.id, b.metal.ordinal(), b.shape, from, Vec3.ZERO, b.size, how));
    }

    private void dropSwarm() {
        if (swarm.isEmpty() && lance == null) return;
        for (ItemStack s : salvage()) giveBack(s);
        send(S2CMetal.Kind.DROP, 0, 0, player.position());
        psi.sound(ModRegistry.S_CLANG.get(), 0.7f, 1.2f);
    }

    /** Todo deja de flotar. @return los objetos de los que salieron esas piezas */
    List<ItemStack> salvage() {
        List<ItemStack> out = new ArrayList<>();
        for (Blade b : swarm) if (!b.item.isEmpty()) out.add(b.item);
        if (lance != null) out.addAll(lance.items);
        swarm.clear();
        lance = null;
        going = false;
        return out;
    }

    /** Vuelve a su inventario; si no cabe (o ya se murió), cae a sus pies. */
    private void giveBack(ItemStack s) {
        if (player.isAlive()) player.getInventory().add(s);
        if (!s.isEmpty()) player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY() + 0.6, player.getZ(), s));
    }

    // ------------------------------------------------------------------ aventarlas

    /** Dónde anda más o menos una pieza antes de salir. */
    private Vec3 hover() {
        Vec3 look = player.getLookAngle(), right = right(), up = right.cross(look), eye = player.getEyePosition();
        Vec3 p = eye.add(right.scale((flick ? 1 : -1) * (0.5 + rnd().nextDouble() * 0.7))).add(up.scale(rnd().nextDouble() * 0.6)).add(look.scale(0.9));
        BlockHitResult h = player.level().clip(new ClipContext(eye, p, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return h.getType() == HitResult.Type.MISS ? p : eye.add(look.scale(0.2));
    }

    private Vec3 right() {
        double y = Math.toRadians(player.getYRot());
        return new Vec3(-Math.cos(y), 0, -Math.sin(y));
    }

    /** Al que toca la mira o, si no, al que tenga más cerca de ella; a los que ya traen suficiente metal en camino se les deja. */
    @Nullable
    private LivingEntity mark(double range, double cos) {
        if (Aim.entity(player, range) instanceof LivingEntity l && fair(l) && MetalShot.pending(l) < l.getHealth()) return l;
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        LivingEntity best = null;
        double top = Double.MAX_VALUE;
        for (Entity e : Aim.cone(player, range, cos, x -> x instanceof LivingEntity l && Aim.movable(x, player) && fair(l) && !Grip.isHeld(x))) {
            LivingEntity l = (LivingEntity) e;
            if (MetalShot.pending(l) >= l.getHealth()) continue;
            Vec3 to = Aim.center(e).subtract(eye);
            double s = (1 - to.normalize().dot(look)) * 60 + to.length() * 0.05;
            if (s < top) {
                top = s;
                best = l;
            }
        }
        return best;
    }

    /** A sus propias mascotas no se les apunta solo. */
    private boolean fair(LivingEntity l) {
        return !(l instanceof TamableAnimal t && t.isOwnedBy(player));
    }

    private Vec3 toward(@Nullable LivingEntity v, Vec3 from, double speed, double range) {
        if (v == null) {
            Vec3 p = Aim.point(player, range);
            // muy pegado a algo, la pieza saldría de lado
            return p.distanceTo(player.getEyePosition()) < 2.5 ? from.add(player.getLookAngle().scale(4)) : p;
        }
        Vec3 c = Aim.center(v), go = v.position().subtract(v.xOld, v.yOld, v.zOld);
        double t = Math.min(14, c.distanceTo(from) / speed);
        return c.add(go.x * t, 0, go.z * t);
    }

    private void fire() {
        if (!psi.spend(0.22)) return;
        Blade b = swarm.remove(0);
        LivingEntity v = mark(56, 0.962);
        // en ráfaga, cuando ya no queda nadie enfrente, se reparten entre los de alrededor
        if (v == null && leftFor > 0) v = mark(40, 0.80);
        flick = !flick;
        Vec3 from = hover();
        MetalShot.launch(player, b.id, b.shape, b.metal, b.size, from, toward(v, from, 2.7, 64), b.item, v);
        // en ráfaga el brazo no alcanza a hacer un movimiento por cada una
        if (player.tickCount - flicked >= 3) {
            flicked = player.tickCount;
            psi.anim(flick ? ClipId.FLICK_RIGHT : ClipId.FLICK_LEFT);
        }
        psi.sound(ModRegistry.S_WHOOSH.get(), 0.7f, 0.95f + rnd().nextFloat() * 0.3f);
    }

    /** Todas se juntan en un solo pico. */
    private void gather() {
        if (swarm.size() < 3) {
            fire();
            return;
        }
        if (!psi.ready(Ability.GATHER)) return;
        int n = swarm.size(), len = 26;
        psi.sound(ModRegistry.S_GATHER.get(), 1.3f, 1f);
        psi.start(Ability.GATHER, len, null, player.position(), null, () -> {
            List<ItemStack> items = new ArrayList<>();
            int[] count = new int[Alloy.values().length];
            for (Blade b : swarm) {
                if (!b.item.isEmpty()) items.add(b.item);
                count[b.metal.ordinal()]++;
            }
            int top = 0;
            for (int i = 0; i < count.length; i++) if (count[i] > count[top]) top = i;
            swarm.clear();
            lance = new Lance(Alloy.byId(top), 0.55f + 0.45f * Math.min(1f, n / 30f), items);
            Net.toTracking(player, S2CMetal.of(S2CMetal.Kind.LANCE, player.getId(), 0, top, 0, player.position(), Vec3.ZERO, lance.size, 0f));
            psi.sound(ModRegistry.S_CLANG.get(), 1.3f, 0.75f);
            psi.sound(ModRegistry.S_RING.get(), 1.0f, 0.7f);
        });
    }

    private void throwLance() {
        Lance l = lance;
        going = true;
        psi.anim(ClipId.SPEAR);
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.7f, 1.9f);
        after(ClipId.SPEAR.strike, () -> {
            if (lance != l) return;
            lance = null;
            going = false;
            LivingEntity v = mark(64, 0.975);
            Vec3 from = player.getEyePosition().add(right().scale(0.55)).add(0, 0.55, 0).add(player.getLookAngle().scale(0.4));
            ItemStack first = l.items.isEmpty() ? ItemStack.EMPTY : l.items.get(0);
            for (int i = 1; i < l.items.size(); i++) giveBack(l.items.get(i));
            MetalShot.launch(player, next++, MetalPath.LANCE, l.metal, l.size, from, toward(v, from, 2.4, 72), first, v);
            psi.fx(FxType.LAUNCH, from.add(player.getLookAngle()), player.getLookAngle(), 0.9f);
            psi.sound(ModRegistry.S_WHOOSH.get(), 1.6f, 0.6f);
            psi.sound(ModRegistry.S_BOOM.get(), 0.8f, 1.3f);
        });
    }

    // ------------------------------------------------------------------ escudo

    private void shield() {
        if (shield) {
            if (!psi.cool(Ability.SHIELD, 8)) return;
            shield = false;
            psi.anim(ClipId.SHIELD_OFF);
            psi.sound(ModRegistry.S_RING.get(), 0.6f, 0.7f);
            return;
        }
        if (!psi.ready(Ability.SHIELD)) return;
        psi.anim(ClipId.SHIELD_ON);
        after(ClipId.SHIELD_ON.strike, () -> {
            shield = true;
            psi.sound(ModRegistry.S_GATHER.get(), 0.9f, 1.5f);
            psi.sound(ModRegistry.S_PUSH.get(), 0.7f, 1.5f);
        });
    }

    private void tickShield() {
        if (!shield) return;
        if (!psi.spend(0.045)) return;
        ward(psi.chest(), SHIELD, false);
    }

    /** Nada entra a esa esfera: lo que vuela rebota y lo que camina se topa con ella. */
    private void ward(Vec3 c, double radius, boolean iron) {
        for (Entity e : level.getEntities(player, AABB.ofSize(c, radius * 2 + 8, radius * 2 + 8, radius * 2 + 8), x -> !x.isRemoved() && !x.isSpectator() && !Grip.isHeld(x) && !CAGED.contains(x))) {
            Vec3 to = Aim.center(e).subtract(c);
            double d = to.length() - e.getBbWidth() * 0.45;
            Vec3 n = to.lengthSqr() < 0.01 ? player.getLookAngle() : to.normalize(), v = e.getDeltaMovement();
            if (e instanceof Projectile p) {
                // lo suyo pasa: si no, un tridente con lealtad nunca volvería
                if (d > radius + v.length() || v.dot(n) >= -0.02 || p.getOwner() == player) continue;
                bounce(p, c.add(n.scale(radius)), n, iron);
                continue;
            }
            if (d > radius || e instanceof ItemEntity || !Aim.movable(e, player) || e.isPassengerOfSameVehicle(player)) continue;
            if (e instanceof LivingEntity l && !fair(l) || e instanceof DebrisEntity) continue;
            double in = 1 - d / radius;
            Vec3 out = new Vec3(n.x, 0, n.z);
            out = out.lengthSqr() < 0.01 ? player.getLookAngle() : out.normalize();
            e.setDeltaMovement(out.scale(0.26 + 0.75 * in).add(0, e.onGround() ? 0.06 : Math.min(v.y, 0.1), 0));
            e.hurtMarked = true;
            e.hasImpulse = true;
            if (pinged == 0 && in < 0.2) ping(c.add(n.scale(radius)), n, iron, 0.35f);
        }
    }

    private void bounce(Projectile p, Vec3 at, Vec3 n, boolean iron) {
        ping(at, n, iron, 1f);
        psi.spend(0.4);
        if (p instanceof ShulkerBullet) {
            p.discard();
            return;
        }
        double speed = Math.max(0.35, p.getDeltaMovement().length() * 0.55);
        psi.claim(p);
        p.setDeltaMovement(n.scale(speed).add((rnd().nextDouble() - 0.5) * 0.2, 0.12, (rnd().nextDouble() - 0.5) * 0.2));
        if (p instanceof AbstractHurtingProjectile h) {
            h.xPower = n.x * 0.1;
            h.yPower = n.y * 0.1;
            h.zPower = n.z * 0.1;
        }
        p.hurtMarked = true;
    }

    private void ping(Vec3 at, Vec3 n, boolean iron, float vol) {
        if (pinged > 0 && vol < 0.9f) return;
        pinged = 5;
        psi.fx(iron ? FxType.CLANG : FxType.RIPPLE, at, n, 1f);
        psi.soundAt(at, iron ? ModRegistry.S_CLANG.get() : ModRegistry.S_SHIELD_HIT.get(), vol, 0.85f + rnd().nextFloat() * 0.3f);
    }

    /** Una explosión: ni daño ni empujón. */
    boolean stops(Vec3 blast) {
        if (!shield && dome == 0) return false;
        Vec3 c = psi.chest(), n = blast.subtract(c);
        n = n.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : n.normalize();
        ping(c.add(n.scale(dome > 0 ? 1.25 : SHIELD)), n, dome > 0, 1f);
        psi.spend(3);
        return true;
    }

    /** ¿El golpe se queda afuera? Hambre, agua o el vacío no los para un imán. */
    boolean blocks(DamageSource s, float amount) {
        if (!shield && dome == 0) return false;
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Entity by = s.getDirectEntity() != null ? s.getDirectEntity() : s.getEntity();
        Vec3 at = by != null ? Aim.center(by) : s.getSourcePosition();
        if (at == null && !s.is(DamageTypeTags.IS_EXPLOSION) && !s.is(DamageTypeTags.IS_LIGHTNING)) return false;
        Vec3 c = psi.chest(), n = at == null ? new Vec3(0, 1, 0) : at.subtract(c);
        n = n.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : n.normalize();
        boolean iron = dome > 0;
        ping(c.add(n.scale(iron ? 1.25 : SHIELD)), n, iron, 1f);
        psi.spend(Math.min(3, 0.3 + amount * 0.04));
        return true;
    }

    // ------------------------------------------------------------------ lluvia

    private void rain() {
        if (!psi.ready(Ability.RAIN)) return;
        psi.letGo();
        psi.anim(ClipId.RAIN_UP);
        psi.fx(FxType.BREACH, player.position(), Vec3.ZERO, 1.6f);
        psi.sound(ModRegistry.S_SCRAPE.get(), 1.6f, 0.8f);
        after(ClipId.RAIN_UP.strike, () -> {
            Vec3 c = player.position();
            double high = room(c.add(0, 1.8, 0), RAIN_HIGH) - 0.6;
            Net.metal(level, c, S2CMetal.of(S2CMetal.Kind.RAIN, player.getId(), rnd().nextInt(1 << 20), 0, 0, c, Vec3.ZERO, (float) RAIN_REACH, (float) high));
            after(MetalPath.RAIN_UP + MetalPath.RAIN_HANG - ClipId.RAIN_DOWN.strike, () -> psi.anim(ClipId.RAIN_DOWN));
            // lo que ya está arriba cae, aunque apague el poder
            psi.later(MetalPath.RAIN_UP + MetalPath.RAIN_HANG, () -> pour(c, high));
        });
    }

    /** Espacio libre hacia arriba, hasta un tope. */
    private double room(Vec3 p, double max) {
        BlockHitResult h = player.level().clip(new ClipContext(p, p.add(0, max, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return h.getType() == HitResult.Type.MISS ? max : h.getLocation().y - p.y;
    }

    private void pour(Vec3 c, double high) {
        List<LivingEntity> list = new ArrayList<>();
        AABB box = new AABB(c.x - RAIN_REACH, c.y - 10, c.z - RAIN_REACH, c.x + RAIN_REACH, c.y + Math.max(4, high), c.z + RAIN_REACH);
        for (Entity e : level.getEntities(player, box, x -> x instanceof LivingEntity l && Aim.movable(x, player) && fair(l) && !Grip.isHeld(x))) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (dx * dx + dz * dz > RAIN_REACH * RAIN_REACH || list.size() >= 40) continue;
            // bajo techo no le cae
            Vec3 top = new Vec3(e.getX(), Math.max(e.getY() + e.getBbHeight(), c.y + high), e.getZ()), at = e.position().add(0, e.getBbHeight(), 0);
            if (top.y - at.y > 1 && level.clip(new ClipContext(top, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            list.add((LivingEntity) e);
        }
        int[] ids = new int[list.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = list.get(i).getId();
        Net.metal(level, c, new S2CMetal(S2CMetal.Kind.FALL, player.getId(), 0, 0, 0, c, Vec3.ZERO, (float) RAIN_REACH, (float) high, ids));
        psi.soundAt(c.add(0, 6, 0), ModRegistry.S_WHOOSH.get(), 2.4f, 0.6f);
        int each = MetalPath.rainEach(ids.length);
        for (int i = 0; i < Math.min(MetalPath.RAIN_COUNT, ids.length * each); i++) {
            LivingEntity v = list.get(i % ids.length);
            psi.later(MetalPath.rainDelay(i) + MetalPath.RAIN_FALL, () -> {
                if (!v.isAlive() || v.level() != level) return;
                Carnage.hit(player, v, Gore.STAB, 42, new Vec3(0, -1, 0), 1f);
                psi.soundAt(v.position(), ModRegistry.S_STICK.get(), 0.9f, 0.85f + rnd().nextFloat() * 0.2f);
            });
        }
        for (int i = 0; i < 5; i++) {
            psi.later(MetalPath.RAIN_FALL + i * 2, () -> {
                double a = rnd().nextDouble() * 6.28, r = rnd().nextDouble() * 9;
                psi.soundAt(c.add(Math.cos(a) * r, 0, Math.sin(a) * r), ModRegistry.S_STICK.get(), 1.3f, 0.7f + rnd().nextFloat() * 0.3f);
            });
        }
    }

    // ------------------------------------------------------------------ prisión

    private void cage() {
        LivingEntity v = psi.victim();
        if (v == null) {
            if (!cages.isEmpty()) {
                if (!psi.cool(Ability.CAGE, 6)) return;
                while (!cages.isEmpty()) open(cages.get(0));
                psi.anim(ClipId.SHIELD_OFF);
                return;
            }
            psi.anim(ClipId.GRAB);
            psi.say("nobody");
            return;
        }
        for (Cage c : cages) if (c.v == v) {
            if (!psi.cool(Ability.CAGE, 6)) return;
            open(c);
            psi.anim(ClipId.SHIELD_OFF);
            return;
        }
        if (!psi.ready(Ability.CAGE)) return;
        if (psi.grip() != null && psi.grip().target == v) psi.free();
        else psi.letGo();
        if (cages.size() >= CAGES) open(cages.get(0));
        psi.anim(ClipId.CAGE);
        after(ClipId.CAGE.strike, () -> {
            if (!v.isAlive() || v.level() != level || Grip.isHeld(v) || CAGED.contains(v)) return;
            v.stopRiding();
            Vec3 at = v.position().add(0, 0.22, 0);
            CAGED.add(v);
            cages.add(new Cage(v, at));
            Net.metal(level, at, S2CMetal.of(S2CMetal.Kind.CAGE, player.getId(), v.getId(), 1, 0, at, Vec3.ZERO, 0f, 0f));
            psi.soundAt(at, ModRegistry.S_PLATE.get(), 1.2f, 1.25f);
            after(6, () -> psi.soundAt(at, ModRegistry.S_CLANG.get(), 1.1f, 1.15f));
        });
    }

    private void tickCages() {
        for (Cage c : new ArrayList<>(cages)) {
            if (!c.v.isAlive() || c.v.isRemoved() || c.v.level() != level || c.v.distanceTo(player) > 70) {
                open(c);
                continue;
            }
            if (!psi.spend(0.012)) return;
            Grip.calm(c.v);
            Vec3 d = c.at.subtract(c.v.position());
            if (d.length() > 2.5) c.v.teleportTo(c.at.x, c.at.y, c.at.z);
            c.v.setDeltaMovement(d.scale(0.5));
            c.v.hurtMarked = true;
            c.v.hasImpulse = true;
        }
    }

    private void open(Cage c) {
        cages.remove(c);
        CAGED.remove(c.v);
        Net.metal(level, c.at, S2CMetal.of(S2CMetal.Kind.CAGE, player.getId(), c.v.getId(), 0, 0, c.at, Vec3.ZERO, 0f, 0f));
        level.playSound(null, c.at.x, c.at.y, c.at.z, ModRegistry.S_PLATE.get(), SoundSource.PLAYERS, 0.7f, 1.5f);
    }

    /** Si estaba en una prisión, sale de ella (lo van a agarrar). */
    void release(Entity e) {
        for (Cage c : new ArrayList<>(cages)) if (c.v == e) open(c);
    }

    // ------------------------------------------------------------------ hierro a cuchilla

    private void forge() {
        Entity e = Aim.entity(player, RANGE);
        if (e instanceof IronGolem) {
            psi.hold(e);
            return;
        }
        if (lance != null) {
            psi.say("lance");
            return;
        }
        if (swarm.size() >= MAX) {
            psi.say("full");
            return;
        }
        if (e == null || Alloy.of(e) == null) e = nearMetal();
        BlockPos pos = e == null ? metalBlock() : null;
        psi.anim(ClipId.YANK);
        if (e == null && pos == null) {
            psi.cool(Ability.FORGE, 6);
            psi.say("no_metal");
            return;
        }
        if (!psi.ready(Ability.FORGE)) return;
        Entity it = e;
        after(ClipId.YANK.strike, () -> {
            boolean ok = it != null ? !it.isRemoved() && take(it) : take(pos);
            if (!ok) return;
            psi.sound(ModRegistry.S_SCRAPE.get(), 0.7f, 1.5f);
            psi.sound(ModRegistry.S_RING.get(), 0.7f, 1.25f);
        });
    }

    /** Algo de metal cerca de la mira: tirado, en la mano de un mob o un carrito. */
    @Nullable
    private Entity nearMetal() {
        for (Entity e : Aim.cone(player, 24, 0.965, x -> Aim.movable(x, player) && !Grip.isHeld(x) && Alloy.of(x) != null)) return e;
        return null;
    }

    @Nullable
    private BlockPos metalBlock() {
        BlockHitResult h = Aim.block(player, RANGE);
        if (h.getType() != HitResult.Type.BLOCK) return null;
        if (metal(h.getBlockPos())) return h.getBlockPos();
        BlockPos best = null;
        double near = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(h.getBlockPos().offset(-1, -1, -1), h.getBlockPos().offset(1, 1, 1))) {
            double d = Vec3.atCenterOf(q).distanceTo(h.getLocation());
            if (d < near && metal(q)) {
                near = d;
                best = q.immutable();
            }
        }
        return best;
    }

    private boolean metal(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return Alloy.of(s) != null && !(s.getBlock() instanceof PlateBlock) && s.getDestroySpeed(level, p) >= 0f;
    }

    private boolean take(BlockPos p) {
        BlockState s = level.getBlockState(p);
        // de una puerta se toma la mitad de abajo: la de arriba se va con ella y no suelta otra
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            p = p.below();
            s = level.getBlockState(p);
        }
        Alloy m = Alloy.of(s);
        if (m == null) return false;
        boolean real = Terrain.allowed(player, p), full = s.isCollisionShapeFullBlock(level, p);
        ItemStack item = real ? new ItemStack(s.getBlock()) : ItemStack.EMPTY;
        if (real) {
            level.levelEvent(2001, p, Block.getId(s));
            level.removeBlock(p, false);
        }
        forged(m, full ? 1.55f : 1.0f, item, Vec3.atCenterOf(p));
        return true;
    }

    private boolean take(Entity e) {
        Alloy m = Alloy.of(e);
        if (m == null) return false;
        Vec3 at = Aim.center(e);
        if (e instanceof ItemEntity i) {
            ItemStack s = i.getItem().copy();
            // de un montón salen varias
            for (int k = 0; k < 6 && !s.isEmpty() && swarm.size() < MAX; k++) forged(m, 0.92f, s.split(1), at);
            if (s.isEmpty()) i.discard();
            else i.setItem(s);
            return true;
        }
        if (e instanceof AbstractMinecart c) {
            c.ejectPassengers();
            if (c instanceof Container box) Containers.dropContents(level, c, box);
            ItemStack s = c.getPickResult();
            c.discard();
            forged(m, 1.5f, s == null ? ItemStack.EMPTY : s, at);
            return true;
        }
        if (e instanceof LivingEntity l) {
            InteractionHand hand = Alloy.of(l.getMainHandItem()) != null ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack s = l.getItemInHand(hand).copy();
            l.setItemInHand(hand, ItemStack.EMPTY);
            forged(m, 1.1f, s.split(1), at);
            if (!s.isEmpty()) l.spawnAtLocation(s);
            return true;
        }
        return false;
    }

    private void forged(Alloy m, float size, ItemStack item, Vec3 at) {
        add(new Blade(next++, m, MetalPath.BLADE, size, item), at, 1f);
        psi.fx(FxType.CLANG, at, new Vec3(0, 1, 0), 0.8f);
    }

    // ------------------------------------------------------------------ pedazo de piso

    void uproot(int tenths) {
        if (psi.busy() || dome > 0) return;
        if (clod != null) {
            dropClod();
            return;
        }
        double r = Mth.clamp(tenths / 10.0, ClodEntity.MIN, ClodEntity.MAX);
        BlockPos c = ClodEntity.aim(player, r);
        if (c == null) {
            psi.say("no_floor");
            return;
        }
        List<ClodEntity.Cell> cells = ClodEntity.scoop(level, c, r);
        if (cells.isEmpty()) {
            psi.say("no_block");
            return;
        }
        if (!psi.ready(Ability.UPROOT)) return;
        psi.letGo();
        Vec3 at = new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.9f, 1.4f);
        psi.soundAt(at, ModRegistry.S_RIP.get(), 1.5f, 0.7f);
        psi.start(Ability.UPROOT, 13, null, at, t -> {
            if (t % 4 == 2) psi.soundAt(at, ModRegistry.S_BONE.get(), 1.2f, 0.5f + t * 0.02f);
        }, () -> {
            ClodEntity e = ModRegistry.CLOD.get().create(level);
            if (e == null) return;
            List<ClodEntity.Cell> got = new ArrayList<>();
            for (ClodEntity.Cell q : cells) {
                BlockPos p = c.offset(q.x(), q.y(), q.z());
                if (level.getBlockState(p) != q.state()) continue;
                if (Config.BREAK_BLOCKS.get()) {
                    if (!Terrain.allowed(player, p)) continue;
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                got.add(q);
            }
            if (got.isEmpty()) return;
            if (Config.BREAK_BLOCKS.get()) for (ClodEntity.Cell q : got) Terrain.settle(player, c.offset(q.x(), q.y(), q.z()));
            e.setup(player, got, (float) r);
            e.setPos(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
            level.addFreshEntity(e);
            clod = e;
            psi.fx(FxType.RIP, at, Vec3.ZERO, 1f);
            psi.soundAt(at, ModRegistry.S_SLAM.get(), 1.4f, 0.75f);
        });
    }

    /** Lo sostiene arriba y enfrente. */
    private void carry() {
        if (!psi.spend(0.03)) return;
        double r = clod.radius();
        Vec3 goal = player.getEyePosition().add(player.getLookAngle().scale(r + 3.4)).add(0, r * 0.5 + 0.5, 0);
        clod.pull(goal);
    }

    private void dropClod() {
        if (clod == null) return;
        clod.launch(Vec3.ZERO);
        clod = null;
        psi.anim(ClipId.RELEASE);
    }

    private void throwClod() {
        ClodEntity e = clod;
        clod = null;
        e.wind(player);
        psi.anim(ClipId.HEAVE);
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.7f, 1.8f);
        after(ClipId.HEAVE.strike, () -> {
            if (e.isRemoved()) return;
            double v = 1.95 - 0.17 * e.radius();
            Vec3 from = e.position();
            LivingEntity m = mark(48, 0.97);
            Vec3 to = toward(m, from, v, 60), d = to.subtract(from);
            // un poco hacia arriba, para que la caída lo lleve justo a donde apunta
            double t = Math.min(40, d.length() / v);
            e.launch(d.normalize().scale(v).add(0, 0.5 * ClodEntity.GRAVITY * t, 0));
            psi.fx(FxType.LAUNCH, from, d.normalize(), 1.1f);
            psi.sound(ModRegistry.S_THROW.get(), 1.6f, 0.6f);
        });
    }

    // ------------------------------------------------------------------ armadura

    private void stripKey() {
        if (psi.grip() != null) {
            psi.release();
            return;
        }
        LivingEntity v = Aim.victim(player, RANGE, 0.955);
        // de los que tenga cerca de la mira, mejor uno que sí traiga armadura
        if (v == null || Alloy.armored(v) == 0 && !(v instanceof IronGolem)) {
            for (Entity e : Aim.cone(player, RANGE, 0.955, x -> Aim.movable(x, player) && !Grip.isHeld(x) && Alloy.armored(x) > 0)) {
                v = (LivingEntity) e;
                break;
            }
        }
        if (v == null || Alloy.armored(v) == 0 && !(v instanceof IronGolem)) {
            psi.anim(ClipId.GRAB);
            psi.cool(Ability.STRIP, 6);
            psi.say(v == null ? "nobody" : "no_armor");
            return;
        }
        if (psi.hold(v)) psi.grip().strip = Alloy.armored(v) > 0;
    }

    /** Clic izquierdo: se la arranca pieza por pieza. */
    void peel(LivingEntity v) {
        List<EquipmentSlot> on = new ArrayList<>();
        for (int i = Alloy.ARMOR.length - 1; i >= 0; i--) if (Alloy.armor(v.getItemBySlot(Alloy.ARMOR[i])) != null) on.add(Alloy.ARMOR[i]);
        if (on.isEmpty() || !psi.ready(Ability.STRIP)) return;
        int first = 14, gap = 11, len = first + gap * (on.size() - 1) + 5;
        psi.grip().close = true;
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.8f, 32f / len);
        psi.start(Ability.STRIP, len, v, v.position(), t -> {
            if (t % 5 == 3) psi.soundAt(v.position(), ModRegistry.S_BEND.get(), 0.6f, 1.2f + rnd().nextFloat() * 0.3f);
            int i = (t - first) / gap;
            if (t >= first && (t - first) % gap == 0 && i < on.size()) pluck(v, on.get(i));
        }, () -> {
            Grip g = psi.grip();
            if (g != null) {
                g.strip = false;
                g.close = false;
            }
            psi.anim(ClipId.TEAR_END);
        });
    }

    private void pluck(LivingEntity v, EquipmentSlot slot) {
        ItemStack s = v.getItemBySlot(slot).copy();
        Alloy m = Alloy.armor(s);
        if (m == null) return;
        // el aviso sale antes que el cambio de equipo: el cliente alcanza a copiar la pieza puesta
        Net.metal(level, v.position(), S2CMetal.of(S2CMetal.Kind.ARMOR, player.getId(), v.getId(), slot.ordinal(), m.ordinal(), Aim.center(v), player.getLookAngle(), 0f, 0f));
        v.setItemSlot(slot, ItemStack.EMPTY);
        double a = rnd().nextDouble() * 6.28;
        ItemEntity it = new ItemEntity(level, v.getX(), v.getY() + v.getBbHeight() * 0.6, v.getZ(), s, Math.cos(a) * 0.22, 0.25, Math.sin(a) * 0.22);
        it.setDefaultPickUpDelay();
        level.addFreshEntity(it);
        psi.soundAt(v.position(), ModRegistry.S_CLANG.get(), 1.1f, 1.0f + rnd().nextFloat() * 0.3f);
        psi.soundAt(v.position(), ModRegistry.S_BEND.get(), 1.0f, 0.9f);
        psi.scream(v);
    }

    // ------------------------------------------------------------------ meteoro

    private Vec3 meteorAt() {
        double y = Math.toRadians(player.getYRot());
        double r = meteor.radius(), ahead = meteor.ahead + (meteor.ahead > 0 ? MetalPath.meteorAhead(r) : 0);
        return player.position().add(-Math.sin(y) * ahead, meteor.lift + MetalPath.meteorUp(r), Math.cos(y) * ahead);
    }

    private void meteor() {
        if (meteor != null) return;
        double free = room(player.position().add(0, 1.8, 0), 22) + 1.8;
        if (free < 9) {
            psi.say("no_sky");
            return;
        }
        if (!psi.ready(Ability.METEOR)) return;
        psi.letGo();
        dropClod();
        Meteor m = meteor = new Meteor();
        m.lift = Math.min(15, free - MetalPath.METEOR_RADIUS - 0.4);
        // un poco adelante de él, para que lo vea formarse; si ahí no hay lugar, justo encima
        m.ahead = 8;
        if (level.clip(new ClipContext(player.getEyePosition(), meteorAt(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS || room(meteorAt(), 4) < 3) m.ahead = 0;
        psi.fx(FxType.BREACH, player.position(), Vec3.ZERO, 2f);
        psi.sound(ModRegistry.S_SCRAPE.get(), 2f, 0.6f);
        psi.start(Ability.METEOR, MetalPath.METEOR_TICKS, null, meteorAt(), t -> {
            if (t % 16 == 1) psi.soundAt(meteorAt(), ModRegistry.S_GATHER.get(), 2.2f, 0.55f + t * 0.004f);
            if (t % 9 == 5) psi.soundAt(meteorAt(), ModRegistry.S_CLANG.get(), 1.6f, 0.5f + rnd().nextFloat() * 0.2f);
        }, () -> {
            m.ready = true;
            psi.soundAt(meteorAt(), ModRegistry.S_CLANG.get(), 3f, 0.5f);
            psi.soundAt(meteorAt(), ModRegistry.S_SLAM.get(), 2f, 0.6f);
        });
    }

    private void tickMeteor() {
        if (meteor == null) return;
        // si lo interrumpieron a la mitad, se deshace
        if (!meteor.ready && !psi.doing(Ability.METEOR)) {
            meteor = null;
            send(S2CMetal.Kind.DROP, 2, 0, player.position());
            return;
        }
        meteor.age++;
        // sostenerlo no gasta energía, para que pueda crecer lo que él quiera
        psi.spend(0);
        if (meteor.going) return;
        if (meteor.let && meteor.age >= 20) {
            meteor.ready = true;
            psi.cancelAct();
            throwMeteor();
        } else if (meteor.ready && meteor.age % 18 == 0) {
            float deep = (float) Math.max(0.5, 0.9 - meteor.radius() * 0.03);
            psi.soundAt(meteorAt(), ModRegistry.S_GATHER.get(), 3f, deep);
            psi.soundAt(meteorAt(), ModRegistry.S_CLANG.get(), 2f, deep);
        }
    }

    private void throwMeteor() {
        Meteor m = meteor;
        m.going = true;
        psi.anim(ClipId.METEOR_THROW);
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.9f, 1.3f);
        after(ClipId.METEOR_THROW.strike, () -> {
            if (meteor != m) return;
            Vec3 from = meteorAt();
            float size = (float) (m.radius() / MetalPath.METEOR_RADIUS);
            meteor = null;
            LivingEntity v = mark(80, 0.985);
            BlockHitResult h = Aim.block(player, 100);
            Vec3 to = v != null ? v.position() : h.getLocation();
            // si mira a lo lejos y no hay nada, cae al piso de allá en vez de perderse
            if (v == null && h.getType() == HitResult.Type.MISS && player.getLookAngle().y < 0.2) to = new Vec3(to.x, Aim.ground(player, to, 90), to.z);
            MetalShot.launch(player, next++, MetalPath.METEOR, Alloy.HIERRO, size, from, to, ItemStack.EMPTY, v);
            psi.soundAt(from, ModRegistry.S_FALL.get(), 4f, 1f);
        });
    }

    // ------------------------------------------------------------------ muro

    private void wall() {
        BlockHitResult h = Aim.block(player, 7);
        if (h.getType() == HitResult.Type.BLOCK && level.getBlockState(h.getBlockPos()).getBlock() instanceof PlateBlock) {
            for (List<BlockPos> w : new ArrayList<>(walls)) if (w.contains(h.getBlockPos())) {
                psi.anim(ClipId.WALL_DOWN);
                sink(w);
                return;
            }
        }
        if (!psi.ready(Ability.WALL)) return;
        psi.anim(ClipId.WALL);
        after(ClipId.WALL.strike, this::raise);
    }

    private void raise() {
        Direction f = player.getDirection(), s = f.getClockWise();
        // dos bloques libres entre él y el muro
        BlockPos base = player.blockPosition().relative(f, 3);
        List<BlockPos> all = new ArrayList<>();
        int top = base.getY() + 3;
        for (int k = -2; k <= 2; k++) {
            BlockPos.MutableBlockPos q = base.relative(s, k).mutable();
            // si el piso baja, el muro llega hasta él
            while (q.getY() > base.getY() - 3 && level.getBlockState(q.below()).canBeReplaced()) q.move(Direction.DOWN);
            for (; q.getY() <= top; q.move(Direction.UP)) if (level.getBlockState(q).canBeReplaced() && Terrain.free(player, q)) all.add(q.immutable());
        }
        if (all.isEmpty()) {
            psi.say("no_room");
            return;
        }
        walls.add(all);
        while (walls.size() > 3) sink(walls.get(0));
        Vec3 mid = Vec3.atBottomCenterOf(base);
        psi.fx(FxType.BREACH, mid, Vec3.ZERO, 1.6f);
        psi.soundAt(mid, ModRegistry.S_SCRAPE.get(), 2f, 0.6f);
        psi.soundAt(mid, ModRegistry.S_RIP.get(), 1.6f, 0.7f);
        for (Entity e : level.getEntities(player, new AABB(base).inflate(2.2, 3, 2.2), x -> Aim.movable(x, player) && !Grip.isHeld(x))) {
            double ahead = (e.getX() - mid.x) * f.getStepX() + (e.getZ() - mid.z) * f.getStepZ();
            if (Math.abs(ahead) < 0.9) psi.shove(e, Vec3.atLowerCornerOf(f.getNormal()).scale(0.75).add(0, 0.25, 0), true);
        }
        // sale entero del piso; los bloques de verdad aparecen cuando ya está arriba, justo donde se ve
        show(all, true);
        ServerLevel in = level;
        psi.later(MetalPath.WALL_UP, () -> {
            for (BlockPos p : all) {
                if (!in.getBlockState(p).canBeReplaced()) continue;
                in.setBlock(p, ModRegistry.PLATE.get().defaultBlockState(), 3);
                in.scheduleTick(p, ModRegistry.PLATE.get(), PlateBlock.LIFE);
            }
            in.playSound(null, mid.x, mid.y, mid.z, ModRegistry.S_CLANG.get(), SoundSource.PLAYERS, 1.8f, 0.55f);
            in.playSound(null, mid.x, mid.y, mid.z, ModRegistry.S_SLAM.get(), SoundSource.PLAYERS, 1.5f, 0.7f);
        });
        psi.later(PlateBlock.LIFE - 20, () -> {
            for (List<BlockPos> w : walls) if (w == all) {
                sink(w);
                return;
            }
        });
    }

    /** Avisa que un muro sale o se mete, con todos sus bloques. */
    private void show(List<BlockPos> w, boolean up) {
        BlockPos o = w.get(0);
        int[] cells = w.stream().mapToInt(p -> p.getX() - o.getX() + 16 << 10 | p.getY() - o.getY() + 16 << 5 | p.getZ() - o.getZ() + 16).toArray();
        Net.metal(level, Vec3.atCenterOf(o), new S2CMetal(S2CMetal.Kind.WALL, player.getId(), 0, up ? 1 : 0, 0, Vec3.atLowerCornerOf(o), Vec3.ZERO, 0f, 0f, cells));
    }

    /** Se mete otra vez al piso, de arriba hacia abajo. */
    private void sink(List<BlockPos> w) {
        walls.remove(w);
        if (w.isEmpty()) return;
        psi.soundAt(Vec3.atCenterOf(w.get(0)), ModRegistry.S_PLATE.get(), 1.3f, 0.65f);
        show(w, false);
        ServerLevel in = level;
        // se quita de un jalón: el cliente lo sigue dibujando mientras se hunde
        psi.later(1, () -> {
            for (BlockPos p : w) if (in.isLoaded(p) && in.getBlockState(p).is(ModRegistry.PLATE.get())) in.removeBlock(p, false);
        });
    }

    // ------------------------------------------------------------------ blindaje

    private void tickDome() {
        if (domeKey) {
            if (dome == 0) {
                if (!psi.ready(Ability.DOME)) {
                    domeKey = false;
                    return;
                }
                psi.letGo();
                psi.fx(FxType.BREACH, player.position(), Vec3.ZERO, 0.7f);
                psi.sound(ModRegistry.S_PLATE.get(), 1.4f, 0.9f);
            }
            if (dome < DOME_UP && ++dome == DOME_UP) psi.sound(ModRegistry.S_CLANG.get(), 1.4f, 0.7f);
        } else if (dome > 0) {
            if (dome == DOME_UP) psi.sound(ModRegistry.S_PLATE.get(), 1.2f, 0.7f);
            dome--;
        }
        if (dome == 0) return;
        if (!psi.spend(0.08)) return;
        player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
        ward(player.position().add(0, 1.1, 0), 1.75, true);
    }

    boolean domed() {
        return dome > 0;
    }

    // ------------------------------------------------------------------ sepultar

    private void bury() {
        LivingEntity v = psi.victim();
        if (v == null) {
            psi.anim(ClipId.GRAB);
            psi.say("nobody");
            return;
        }
        if (!psi.ready(Ability.BURY)) return;
        Vec3 floor = new Vec3(v.getX(), Aim.ground(v, v.position(), 14), v.getZ());
        psi.take(v, 0);
        psi.grip().anchor = floor;
        psi.fx(FxType.BREACH, floor, Vec3.ZERO, 0.8f);
        psi.soundAt(floor, ModRegistry.S_PLATE.get(), 1.6f, 0.75f);
        psi.start(Ability.BURY, MetalPath.PRESS_LEN, v, floor, t -> {
            if (t == MetalPath.PRESS_CLOSE) psi.soundAt(floor, ModRegistry.S_CLANG.get(), 1.7f, 0.6f);
            if (t > MetalPath.PRESS_CLOSE + 2 && (t - MetalPath.PRESS_CLOSE) % 7 == 3) {
                psi.soundAt(floor, ModRegistry.S_BEND.get(), 1.5f, 0.6f + t * 0.006f);
                psi.soundAt(floor, ModRegistry.S_BONE.get(), 1.2f, 0.7f);
                psi.scream(v);
            }
        }, () -> {
            boolean dead = Carnage.hit(player, v, Gore.BURY, 320, new Vec3(0, -1, 0), 1f);
            psi.soundAt(floor, ModRegistry.S_BEND.get(), 1.7f, 0.5f);
            if (dead) {
                psi.soundAt(floor, ModRegistry.S_SCRAPE.get(), 1.3f, 0.6f);
            } else {
                Net.metal(level, floor, S2CMetal.of(S2CMetal.Kind.OPEN, player.getId(), v.getId(), 0, 0, floor, Vec3.ZERO, 0f, 0f));
                psi.soundAt(floor, ModRegistry.S_CLANG.get(), 1.4f, 0.9f);
            }
            psi.over(dead, ClipId.BURY_END);
        });
    }

    // ------------------------------------------------------------------ con un gólem

    @Nullable
    private IronGolem golem() {
        return psi.grip() != null && psi.grip().target instanceof IronGolem g ? g : null;
    }

    private static double lethal(LivingEntity v) {
        return 60 + v.getMaxHealth() * 4;
    }

    private void groan(LivingEntity v, int t, int every) {
        if (t % every != 3) return;
        psi.soundAt(v.position(), ModRegistry.S_BEND.get(), 1.2f, 0.6f + t * 0.012f);
        if (t % (every * 2) == 3) psi.scream(v);
    }

    /** Se vuelve treinta picos que quedan flotando, listos para aventarse. */
    private void splinter() {
        IronGolem v = golem();
        if (v == null || !psi.ready(Ability.SPLINTER)) return;
        psi.grip().close = true;
        psi.start(Ability.SPLINTER, 26, v, v.position(), t -> groan(v, t, 6), () -> {
            AABB b = v.getBoundingBox().inflate(0.2, 0, 0.2);
            boolean dead = Carnage.hit(player, v, Gore.SPLINTER, lethal(v), player.getLookAngle(), 1f);
            psi.over(dead, ClipId.TEAR_END);
            if (!dead) return;
            dropSwarm();
            for (int i = 0; i < FULL; i++) {
                Vec3 p = new Vec3(Mth.lerp(rnd().nextDouble(), b.minX, b.maxX), Mth.lerp((i + rnd().nextDouble()) / FULL, b.minY, b.maxY), Mth.lerp(rnd().nextDouble(), b.minZ, b.maxZ));
                add(new Blade(next++, Alloy.GOLEM, MetalPath.SPIKE, 1.0f + rnd().nextFloat() * 0.35f, ItemStack.EMPTY), p, 1f);
            }
            psi.soundAt(b.getCenter(), ModRegistry.S_CLANG.get(), 1.6f, 0.8f);
            psi.soundAt(b.getCenter(), ModRegistry.S_RING.get(), 1.3f, 1f);
        });
    }

    /** Hecho bola, y la bola se queda en la mano. */
    private void ball() {
        IronGolem v = golem();
        if (v == null || !psi.ready(Ability.BALL)) return;
        double dist = psi.grip().dist;
        psi.take(v, 0.6);
        psi.start(Ability.BALL, 32, v, v.position(), t -> groan(v, t, 6), () -> {
            Vec3 at = Aim.center(v);
            boolean dead = Carnage.hit(player, v, Gore.BALL, lethal(v), new Vec3(0, -1, 0), 1f);
            psi.over(dead, ClipId.CRUSH_END);
            if (!dead) return;
            DebrisEntity d = ModRegistry.DEBRIS.get().create(level);
            if (d == null) return;
            d.setupBall(player);
            d.setPos(at.x, at.y - d.getBbHeight() * 0.5, at.z);
            level.addFreshEntity(d);
            psi.carry(d, Mth.clamp(dist, 4, 9));
            psi.soundAt(at, ModRegistry.S_CLANG.get(), 1.5f, 0.7f);
        });
    }

    /** Batallando, hasta que cada pieza se va por su lado. */
    private void dismantle() {
        IronGolem v = golem();
        if (v == null || !psi.ready(Ability.DISMANTLE)) return;
        psi.grip().close = true;
        psi.sound(ModRegistry.S_HOLD_STRAIN.get(), 0.9f, 0.8f);
        psi.start(Ability.DISMANTLE, 40, v, v.position(), t -> groan(v, t, 7), () -> {
            boolean dead = Carnage.hit(player, v, Gore.DISMANTLE, lethal(v), right(), 1.2f);
            psi.soundAt(v.position(), ModRegistry.S_CLANG.get(), 1.7f, 0.75f);
            psi.over(dead, ClipId.TEAR_END);
        });
    }
}
