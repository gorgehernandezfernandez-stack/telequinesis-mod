package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Un efecto visual en un punto del mundo. */
public record S2CFx(FxType type, int entity, double x, double y, double z, float dx, float dy, float dz, float size, int palette) {
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(type.ordinal());
        buf.writeVarInt(entity);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(dx);
        buf.writeFloat(dy);
        buf.writeFloat(dz);
        buf.writeFloat(size);
        buf.writeByte(palette);
    }

    public static S2CFx read(FriendlyByteBuf buf) {
        return new S2CFx(FxType.byId(buf.readByte()), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.fx(this)));
        ctx.get().setPacketHandled(true);
    }
}
