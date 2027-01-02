package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Algo le pasa a un pedazo de metal. El cliente hace el resto del movimiento por su cuenta. */
public record S2CMetal(Kind kind, int owner, int id, int a, int b, Vec3 at, Vec3 dir, float size, float len, int[] ids) {
    public enum Kind {
        /** Una pieza más flotando. {@code a} metal, {@code b} forma, {@code at} de dónde sale, {@code len} 0 = del suelo, 1 = de otra cosa, 2 = ya flotaba. */
        RISE,
        /** Sale disparada: {@code len} es cuánto recorre; {@code ids} [1] si ahí hay un bloque. */
        SHOT,
        /** Le dio a alguien ({@code a}) y ahí se quedó. */
        HIT,
        /** Todo lo que flotaba se cae. */
        DROP,
        /** Las cuchillas ya son un solo pico. */
        LANCE,
        /** Sube la lluvia de metal: {@code size} radio, {@code len} altura, {@code id} semilla. */
        RAIN,
        /** Y se viene abajo sobre {@code ids}. */
        FALL,
        /** Jaula alrededor de {@code id}; {@code a} 1 = se cierra, 0 = se abre. */
        CAGE,
        /** Las láminas no pudieron con {@code id}: se abren. */
        OPEN,
        /** A {@code id} se le desprende la armadura del lugar {@code a}. */
        ARMOR,
        /** Cayó el meteoro. */
        METEOR,
        /** Un muro sale del piso ({@code a} 1) o se vuelve a meter (0); {@code ids} son sus bloques, contados desde {@code at}. */
        WALL,
        /** Se deshizo el pedazo de piso {@code id}. */
        SMASH;

        private static final Kind[] VALUES = values();
    }

    private static final int[] NONE = {};

    public static S2CMetal of(Kind kind, int owner, int id, int a, int b, Vec3 at, Vec3 dir, float size, float len) {
        return new S2CMetal(kind, owner, id, a, b, at, dir, size, len, NONE);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeVarInt(owner);
        buf.writeVarInt(id);
        buf.writeVarInt(a);
        buf.writeVarInt(b);
        buf.writeDouble(at.x);
        buf.writeDouble(at.y);
        buf.writeDouble(at.z);
        buf.writeFloat((float) dir.x);
        buf.writeFloat((float) dir.y);
        buf.writeFloat((float) dir.z);
        buf.writeFloat(size);
        buf.writeFloat(len);
        buf.writeVarIntArray(ids);
    }

    public static S2CMetal read(FriendlyByteBuf buf) {
        return new S2CMetal(Kind.VALUES[Math.floorMod(buf.readByte(), Kind.VALUES.length)], buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat(), buf.readFloat(), buf.readVarIntArray(256));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.metal(this)));
        ctx.get().setPacketHandled(true);
    }
}
