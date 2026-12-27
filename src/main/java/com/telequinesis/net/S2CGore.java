package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import com.telequinesis.core.Gore;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Alguien sangra o terminó hecho pedazos. {@code dry}: con poca sangre, como en todo lo que hace el metal. */
public record S2CGore(Gore how, int entity, int owner, double x, double y, double z, float dx, float dy, float dz, float power, int seed, boolean dry) {
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(how.ordinal());
        buf.writeVarInt(entity);
        buf.writeVarInt(owner);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(dx);
        buf.writeFloat(dy);
        buf.writeFloat(dz);
        buf.writeFloat(power);
        buf.writeInt(seed);
        buf.writeBoolean(dry);
    }

    public static S2CGore read(FriendlyByteBuf buf) {
        return new S2CGore(Gore.byId(buf.readByte()), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.gore(this)));
        ctx.get().setPacketHandled(true);
    }
}
