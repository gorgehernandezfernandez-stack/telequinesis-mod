package com.telequinesis;

import com.telequinesis.anim.Act;
import com.telequinesis.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Telequinesis.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static final int KEY_GRAB = 0, KEY_THROW = 1, KEY_RIP = 2, KEY_WAVE = 3, KEY_FAR = 4, KEY_NEAR = 5;

    private Net() {}

    /** Cliente -> servidor: que boton se apreto. */
    public record Input(int key) {
        void write(FriendlyByteBuf b) { b.writeByte(key); }
        static Input read(FriendlyByteBuf b) { return new Input(b.readByte()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) Powers.input(p, key);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: un jugador empezo un movimiento (act = -1 lo quita). */
    public record Anim(int player, int act, int target, float speed) {
        void write(FriendlyByteBuf b) { b.writeVarInt(player); b.writeByte(act); b.writeInt(target); b.writeFloat(speed); }
        static Anim read(FriendlyByteBuf b) { return new Anim(b.readVarInt(), b.readByte(), b.readInt(), b.readFloat()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onAnim(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: el poder esta encendido o apagado. */
    public record Power(boolean on) {
        void write(FriendlyByteBuf b) { b.writeBoolean(on); }
        static Power read(FriendlyByteBuf b) { return new Power(b.readBoolean()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onPower(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: cabeza arrancada. */
    public record Gore(int victim, int player) {
        void write(FriendlyByteBuf b) { b.writeVarInt(victim); b.writeVarInt(player); }
        static Gore read(FriendlyByteBuf b) { return new Gore(b.readVarInt(), b.readVarInt()); }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onGore(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: choque contra bloques. */
    public record Crash(double x, double y, double z, float dx, float dy, float dz, int block) {
        void write(FriendlyByteBuf b) {
            b.writeDouble(x); b.writeDouble(y); b.writeDouble(z);
            b.writeFloat(dx); b.writeFloat(dy); b.writeFloat(dz); b.writeVarInt(block);
        }
        static Crash read(FriendlyByteBuf b) {
            return new Crash(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt());
        }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onCrash(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void register() {
        Optional<NetworkDirection> up = Optional.of(NetworkDirection.PLAY_TO_SERVER), down = Optional.of(NetworkDirection.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(0, Input.class, Input::write, Input::read, Input::handle, up);
        CHANNEL.registerMessage(1, Anim.class, Anim::write, Anim::read, Anim::handle, down);
        CHANNEL.registerMessage(2, Gore.class, Gore::write, Gore::read, Gore::handle, down);
        CHANNEL.registerMessage(3, Crash.class, Crash::write, Crash::read, Crash::handle, down);
        CHANNEL.registerMessage(4, Power.class, Power::write, Power::read, Power::handle, down);
    }

    public static void power(ServerPlayer p, boolean on) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Power(on)); }
    public static void anim(ServerPlayer p, Act act, Entity target, float speed) {
        Anim msg = new Anim(p.getId(), act == null ? -1 : act.ordinal(), target == null ? -1 : target.getId(), speed);
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), msg);
    }
    public static void gore(Entity victim, ServerPlayer p) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> victim), new Gore(victim.getId(), p.getId()));
    }
    public static void crash(Entity near, Vec3 at, Vec3 dir, int block) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> near),
                new Crash(at.x, at.y, at.z, (float) dir.x, (float) dir.y, (float) dir.z, block));
    }
}
