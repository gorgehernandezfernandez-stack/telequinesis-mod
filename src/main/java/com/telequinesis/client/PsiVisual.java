package com.telequinesis.client;

import com.telequinesis.ModRegistry;
import com.telequinesis.anim.AnimInput;
import com.telequinesis.anim.Animator;
import com.telequinesis.anim.ClipId;
import com.telequinesis.anim.Ease;
import com.telequinesis.anim.Effort;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.core.Mass;
import com.telequinesis.core.Sect;
import com.telequinesis.fx.Scenes;
import com.telequinesis.fx.V3;
import com.telequinesis.net.S2CState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Lo que se ve de un jugador con poder: su estado y sus animaciones. */
public final class PsiVisual {
    /** Agachado, el juego baja todo el modelo 1/8 de bloque; aquí se compensa para no hundir los pies. */
    private static final float CROUCH_LINE = 24f - 0.125f / Rig.SCALE * 16f;

    private S2CState state;
    private int age;
    private int cooldownAge;

    private final Smooth power = new Smooth(), vanilla = new Smooth(), using = new Smooth();
    private final Smooth walk = new Smooth(), run = new Smooth(), idle = new Smooth(), air = new Smooth(), crouch = new Smooth();
    private final Smooth fly = new Smooth(), fwd = new Smooth(), side = new Smooth(), up = new Smooth(), turbo = new Smooth(), bank = new Smooth();
    private final Smooth magnet = new Smooth(), juggle = new Smooth(), carry = new Smooth(), both = new Smooth(), guard = new Smooth(), dome = new Smooth(), board = new Smooth();
    private final Smooth hold = new Smooth(), strain = new Smooth(), force = new Smooth(), vertical = new Smooth();
    /** Lo que está haciendo a la fuerza; se conserva un momento mientras la postura se deshace. */
    private Effort effort;
    private Victims.Act act;
    private float effortT, effortTicks;
    private float stride, strideO;
    private int stillTicks, airTicks;
    private float fallSpeed;

    private ClipId clip, prevClip;
    private int clipStart, prevStart, fadeStart;

    private final AnimInput in = new AnimInput();
    private final Animator animator = new Animator();
    public final Rig rig = new Rig();
    /** Esqueleto aparte para los brazos en primera persona. */
    public final Rig handsRig = new Rig();
    private boolean posing;
    private float weight, armWeight;

    private boolean fresh = true;

    // ------------------------------------------------------------------ estado

    public void accept(S2CState s) {
        state = s;
        cooldownAge = age;
    }

    public S2CState state() {
        return state;
    }

    private boolean flag(int f) {
        return state != null && state.has(f);
    }

    public boolean active() { return flag(S2CState.ACTIVE); }
    public boolean hasPower() { return flag(S2CState.POWER); }
    public boolean hasMind() { return flag(S2CState.MIND); }
    public boolean hasIron() { return flag(S2CState.IRON); }
    public boolean flying() { return active() && flag(S2CState.FLYING); }
    public boolean turboOn() { return flying() && flag(S2CState.TURBO); }
    public boolean exhausted() { return flag(S2CState.EXHAUSTED); }
    public int held() { return active() ? state.held() : -1; }
    /** El apartado que le toca ver ahora. */
    public Sect sect() { return state == null ? Sect.TELE : Sect.byId(state.sect()); }
    /** Cuántas piezas trae flotando. */
    public int ammo() { return active() ? state.ammo() : 0; }
    public boolean magnetic() { return active() && flag(S2CState.MAGNET); }
    public boolean shielded() { return active() && flag(S2CState.SHIELD); }
    public boolean domed() { return active() && flag(S2CState.DOME); }
    public boolean lance() { return active() && flag(S2CState.LANCE); }
    public boolean meteor() { return active() && flag(S2CState.METEOR); }
    public boolean clod() { return active() && flag(S2CState.CLOD); }
    public boolean strips() { return active() && flag(S2CState.STRIP); }
    /** Tiene algo listo para aventar con un clic. */
    public boolean armed() { return ammo() > 0 || lance() || meteor() || clod(); }

    public float shieldAmount(float pt) { return guard.get(pt); }
    public float domeAmount(float pt) { return dome.get(pt); }
    public float boardAmount(float pt) { return board.get(pt); }
    public float juggleAmount(float pt) { return juggle.get(pt); }
    /** Cuánto metal está moviendo, para el zumbido. */
    public float hum() { return Math.min(1f, 0.35f * juggle.now() + 0.5f * carry.now() + 0.8f * both.now() + 0.4f * guard.now() + 0.5f * board.now()); }

    /** Segundos de espera ya descontados localmente, en ticks. */
    public int cooldown(int ability) {
        return state == null ? 0 : Math.max(0, state.cooldown()[ability] - (age - cooldownAge));
    }

    public float powerAmount(float pt) { return power.get(pt); }
    public float holdAmount(float pt) { return hold.get(pt); }
    public float strainAmount(float pt) { return strain.get(pt); }
    public float flyAmount(float pt) { return fly.get(pt); }
    public float turboAmount(float pt) { return turbo.get(pt); }
    public float bankAmount(float pt) { return bank.get(pt); }
    public float forwardAmount(float pt) { return fwd.get(pt); }
    public float time(float pt) { return age + pt; }
    public float effortAmount(float pt) { return force.get(pt); }
    public float effortProgress(float pt) { return act == null ? effortT : act.progress(pt); }

    /** Está usando las manos para algo del poder. */
    public boolean busy() {
        return held() >= 0 || force.now() > 0.02f || juggle.now() > 0.3f || carry.now() > 0.3f || both.now() > 0.3f || dome.now() > 0.05f || clip != null && clip != ClipId.LAND && clip != ClipId.RELEASE;
    }

    public boolean finished() {
        return !active() && power.now() <= 0f && clip == null;
    }

    // ------------------------------------------------------------------ animación

    public void play(ClipId id) {
        if (clip != null) {
            prevClip = clip;
            prevStart = clipStart;
            fadeStart = age;
        }
        clip = id;
        clipStart = age;
    }

    public void tick(AbstractClientPlayer p) {
        age++;
        boolean on = active();
        boolean special = p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isAutoSpinAttack() || p.isVisuallySwimming() || p.isDeadOrDying();
        power.to(on || clip == ClipId.SLEEP ? 1f : 0f, 0.28f, 0.16f);
        vanilla.to(special ? 1f : 0f, 0.35f);
        // con arco, escudo, comida, etc. los brazos hacen lo de siempre
        using.to(p.isUsingItem() ? 1f : 0f, 0.45f);

        double dx = p.getX() - p.xo, dy = p.getY() - p.yo, dz = p.getZ() - p.zo;
        if (dx * dx + dy * dy + dz * dz > 100) dx = dy = dz = 0;
        float hs = (float) Math.sqrt(dx * dx + dz * dz);
        boolean flying = flying();
        boolean ground = p.onGround() && !flying;
        if (ground && airTicks > 6 && fallSpeed < -0.52f && on) land(p, Math.min(1.8f, -fallSpeed * 1.15f));
        fallSpeed = ground || flying ? 0f : Math.min(fallSpeed, (float) dy);
        airTicks = ground || flying ? 0 : airTicks + 1;
        boolean sneaking = p.isCrouching() && !flying;

        float w = ground || airTicks < 3 ? Ease.smooth(hs / (sneaking ? 0.05f : 0.11f)) : 0f;
        walk.to(w, 0.38f);
        run.to(ground || airTicks < 3 ? Ease.clamp01((hs - 0.222f) / 0.04f) : 0f, 0.30f);
        crouch.to(sneaking ? 1f : 0f, 0.42f);
        air.to(airTicks >= 3 ? 1f : 0f, 0.30f, 0.45f);
        vertical.to((float) dy, 0.5f);

        boolean busy = held() >= 0 || clip != null || force.now() > 0.02f;
        stillTicks = hs < 0.015f && ground && !sneaking && !busy ? stillTicks + 1 : 0;
        idle.to(on && stillTicks > 14 ? 1f : 0f, 0.075f, 0.30f);

        // el paso avanza con la distancia real recorrida, para que los pies no patinen
        double yaw = Math.toRadians(p.yBodyRot);
        double ahead = dx * -Math.sin(yaw) + dz * Math.cos(yaw);
        double right = dx * -Math.cos(yaw) + dz * -Math.sin(yaw);
        strideO = stride;
        float len = Mth.lerp(run.now(), sneaking ? 1.7f : 2.25f, 3.25f);
        stride += (float) (hs * Mth.TWO_PI / len) * (ahead < -0.35 * hs ? -1f : 1f);

        fly.to(flying ? 1f : 0f, 0.22f, 0.28f);
        if (flying) {
            p.yBodyRot = Mth.rotLerp(0.55f, p.yBodyRot, p.yHeadRot);
        } else if (on && (held() >= 0 || clip != null || act != null)) {
            p.yBodyRot = Mth.rotLerp(0.35f, p.yBodyRot, p.yHeadRot);
        }
        fwd.to(flying ? Ease.clamp((float) ahead / 0.5f, -1f, 1f) : 0f, 0.20f);
        side.to(flying ? Ease.clamp((float) right / 0.45f, -1f, 1f) : 0f, 0.20f);
        up.to(flying ? Ease.clamp((float) dy / 0.5f, -1f, 1f) : 0f, 0.20f);
        turbo.to(turboOn() ? 1f : 0f, 0.20f);
        float spin = Mth.wrapDegrees(p.getYRot() - p.yRotO);
        bank.to(flying ? Ease.clamp(spin * 3.4f, -46f, 46f) * Ease.clamp01(hs / 0.45f) : 0f, 0.16f);

        hold.to(held() >= 0 ? 1f : 0f, 0.42f, 0.30f);
        if (held() >= 0) strain.to(Mass.strain(state.mass()), 0.35f);
        else strain.to(strain.now(), 1f);
        act = on ? Victims.of(p.getId()) : null;
        magnet.to(magnetic() ? 1f : 0f, 0.22f);
        juggle.to(ammo() > 0 && !lance() && held() < 0 ? 1f : 0f, 0.20f);
        carry.to(lance() && held() < 0 ? 1f : 0f, 0.26f);
        both.to((meteor() || clod()) && held() < 0 ? 1f : 0f, 0.26f);
        guard.to(shielded() ? 1f : 0f, 0.24f);
        dome.to(domed() ? 1f : 0f, 0.26f, 0.22f);
        board.to(flying && magnetic() ? 1f : 0f, 0.24f);
        Effort now = act == null ? null : switch (act.ability) {
            case TEAR -> Effort.TEAR;
            case HURL -> Effort.HURL;
            case HEAD -> Effort.HEAD;
            case CRUSH -> Effort.CRUSH;
            case SLAM -> Effort.FLAIL;
            case BLADES, UPROOT -> Effort.LIFT;
            case GATHER -> Effort.GATHER;
            case METEOR -> Effort.METEOR;
            case STRIP -> Effort.STRIP;
            case BURY -> Effort.BURY;
            case SPLINTER, DISMANTLE -> Effort.TEAR;
            case BALL -> Effort.CRUSH;
            default -> null;
        };
        if (now != null) {
            effort = now;
            effortT = act.progress(1f);
            effortTicks = act.ticks(1f);
        }
        force.to(now != null ? 1f : 0f, 0.42f, 0.62f);

        if (clip != null && (age - clipStart) * clip.speed >= clip.clip().length) clip = null;
        if (prevClip != null && age - fadeStart > 5) prevClip = null;
        fresh = false;
    }

    /** Caída con el poder encendido: amortigua con las rodillas y levanta polvo. */
    private void land(AbstractClientPlayer p, float force) {
        play(ClipId.LAND);
        V3 at = feet(p, 1f);
        Scenes.land(ClientFx.INSTANCE, at, force);
        CameraFx.shake(at, 0.4f * force, 7, 12);
        p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), ModRegistry.S_HIT.get(), SoundSource.PLAYERS, 0.55f * force, 0.85f, false);
    }

    private void fill(AbstractClientPlayer p, float pt) {
        in.time = age + pt;
        in.stride = Mth.lerp(pt, strideO, stride);
        in.power = power.get(pt);
        in.walk = walk.get(pt);
        in.run = run.get(pt);
        in.floatIdle = idle.get(pt);
        in.air = air.get(pt);
        in.vertical = vertical.get(pt);
        in.crouch = crouch.get(pt);
        in.fly = fly.get(pt);
        in.flyForward = fwd.get(pt);
        in.flySide = side.get(pt);
        in.flyUp = up.get(pt);
        in.turbo = turbo.get(pt);
        in.bank = bank.get(pt);
        in.hold = hold.get(pt);
        in.strain = strain.get(pt);
        in.effort = effort;
        in.effortAmount = force.get(pt);
        in.effortT = effortProgress(pt);
        in.effortTicks = act == null ? effortTicks : act.ticks(pt);
        in.magnet = magnet.get(pt);
        in.juggle = juggle.get(pt);
        in.carry = carry.get(pt);
        in.carryBoth = both.get(pt);
        in.guard = guard.get(pt);
        in.dome = dome.get(pt);
        in.swing = p.getAttackAnim(pt);
        in.clip = clip;
        in.clipTime = clip == null ? 0f : (age + pt - clipStart) * clip.speed;
        in.prevClip = prevClip;
        if (prevClip != null) {
            in.prevClipTime = Math.min((age + pt - prevStart) * prevClip.speed, prevClip.clip().length - 0.01f);
            in.prevClipWeight = Ease.clamp01(1f - (age + pt - fadeStart) / 4f);
        }
        float body = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        in.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - body), -85f, 85f);
        in.headPitch = Mth.lerp(pt, p.xRotO, p.getXRot());
    }

    /** Calcula la pose de este cuadro para el modelo en tercera persona. */
    public void pose(AbstractClientPlayer p, float pt) {
        fill(p, pt);
        weight = Ease.smooth(in.power) * (1f - vanilla.get(pt));
        armWeight = weight * (1f - using.get(pt));
        rig.solve(animator.evaluate(in), in.headYaw, in.headPitch, p.isCrouching() ? CROUCH_LINE : 24f);
        posing = true;
    }

    public void endPose() {
        posing = false;
    }

    public boolean isPosing() {
        return posing;
    }

    public float poseWeight() {
        return weight;
    }

    public float armWeight() {
        return armWeight;
    }

    /** Calcula los brazos vistos desde los ojos. */
    public void poseHands(AbstractClientPlayer p, float pt) {
        fill(p, pt);
        handsRig.solve(animator.evaluateFirstPerson(in), 0f, 0f, 24f);
    }

    // ------------------------------------------------------------------ puntos del cuerpo

    public static V3 feet(AbstractClientPlayer p, float pt) {
        return new V3(Mth.lerp(pt, p.xo, p.getX()), Mth.lerp(pt, p.yo, p.getY()), Mth.lerp(pt, p.zo, p.getZ()));
    }

    /** Punto del modelo (mano, pie, pecho) en coordenadas del mundo. */
    public V3 point(AbstractClientPlayer p, float[] model, float pt) {
        float[] o = new float[3];
        Rig.toWorld(model, Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot), o);
        V3 f = feet(p, pt);
        return f.add(o[0], o[1] + (p.isCrouching() ? -0.125 : 0), o[2]);
    }

    public static V3 v3(Vec3 v) {
        return new V3(v.x, v.y, v.z);
    }

    public boolean isFresh() {
        return fresh;
    }
}
