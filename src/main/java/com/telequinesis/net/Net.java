package com.telequinesis.net;

import com.telequinesis.Telequinesis;
import com.telequinesis.anim.ClipId;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Comunicación cliente-servidor. */
public final class Net {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            Telequinesis.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, C2SAction.class, C2SAction::write, C2SAction::read, C2SAction::handle);
        CHANNEL.registerMessage(id++, S2CState.class, S2CState::write, S2CState::read, S2CState::handle);
        CHANNEL.registerMessage(id++, S2CAnim.class, S2CAnim::write, S2CAnim::read, S2CAnim::handle);
        CHANNEL.registerMessage(id++, S2CFx.class, S2CFx::write, S2CFx::read, S2CFx::handle);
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

    /** Efecto visual para todos los que estén cerca del punto. */
    public static void fx(ServerLevel level, FxType type, int entity, Vec3 at, Vec3 dir, float size, int palette) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(at.x, at.y, at.z, 96.0, level.dimension())),
                new S2CFx(type, entity, at.x, at.y, at.z, (float) dir.x, (float) dir.y, (float) dir.z, size, palette));
    }

    public static void fx(ServerPlayer p, FxType type, Vec3 at, Vec3 dir, float size, int palette) {
        fx(p.serverLevel(), type, p.getId(), at, dir, size, palette);
    }
}
