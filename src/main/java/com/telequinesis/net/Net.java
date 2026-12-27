package com.telequinesis.net;

import com.telequinesis.Telequinesis;
import com.telequinesis.anim.ClipId;
import com.telequinesis.core.Ability;
import com.telequinesis.core.Gore;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Comunicación cliente-servidor. */
public final class Net {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            Telequinesis.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, C2SAction.class, C2SAction::write, C2SAction::read, C2SAction::handle);
        CHANNEL.registerMessage(id++, S2CState.class, S2CState::write, S2CState::read, S2CState::handle);
        CHANNEL.registerMessage(id++, S2CAnim.class, S2CAnim::write, S2CAnim::read, S2CAnim::handle);
        CHANNEL.registerMessage(id++, S2CFx.class, S2CFx::write, S2CFx::read, S2CFx::handle);
        CHANNEL.registerMessage(id++, S2CAct.class, S2CAct::write, S2CAct::read, S2CAct::handle);
        CHANNEL.registerMessage(id++, S2CGore.class, S2CGore::write, S2CGore::read, S2CGore::handle);
        CHANNEL.registerMessage(id++, S2CMetal.class, S2CMetal::write, S2CMetal::read, S2CMetal::handle);
    }

    /** Del cliente al servidor. */
    public static void send(Action action, int arg) {
        CHANNEL.sendToServer(new C2SAction(action, arg));
    }

    public static void send(Action action) {
        send(action, 0);
    }

    public static void toPlayer(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    /** A quien lo hace y a todos los que lo ven. */
    public static void toTracking(Entity e, Object msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), msg);
    }

    public static void anim(ServerPlayer p, ClipId clip) {
        toTracking(p, new S2CAnim(p.getId(), clip.ordinal()));
    }

    /** Empieza algo que toma esfuerzo. {@code ability} null = se canceló. */
    public static void act(ServerPlayer p, @Nullable Ability ability, int ticks, int victim, Vec3 at) {
        toTracking(p, new S2CAct(p.getId(), ability == null ? -1 : ability.ordinal(), ticks, victim, at.x, at.y, at.z));
    }

    private static PacketDistributor.PacketTarget near(ServerLevel level, Vec3 at) {
        return PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(at.x, at.y, at.z, 96.0, level.dimension()));
    }

    /** Efecto visual para todos los que estén cerca del punto. */
    public static void fx(ServerLevel level, FxType type, int entity, Vec3 at, Vec3 dir, float size) {
        CHANNEL.send(near(level, at), new S2CFx(type, entity, at.x, at.y, at.z, (float) dir.x, (float) dir.y, (float) dir.z, size));
    }

    public static void fx(ServerPlayer p, FxType type, Vec3 at, Vec3 dir, float size) {
        fx(p.serverLevel(), type, p.getId(), at, dir, size);
    }

    /** Algo que pasa en un punto del mundo, para todos los que estén cerca. */
    public static void metal(ServerLevel level, Vec3 at, S2CMetal m) {
        CHANNEL.send(near(level, at), m);
    }

    /** Tiene que salir antes de que el servidor quite a la criatura: el cliente necesita verla para partirla. */
    public static void gore(ServerLevel level, Gore how, LivingEntity v, ServerPlayer owner, Vec3 dir, float power, boolean dry) {
        Vec3 at = v.position();
        CHANNEL.send(near(level, at), new S2CGore(how, v.getId(), owner.getId(), at.x, at.y, at.z,
                (float) dir.x, (float) dir.y, (float) dir.z, power, level.getRandom().nextInt(), dry));
    }
}
