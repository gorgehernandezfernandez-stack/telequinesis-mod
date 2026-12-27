package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Un efecto visual en un punto del mundo. */
public record S2CFx(FxType type, int entity, double x, double y, double z, float dx, float dy, float dz, float size) {
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(type.ordinal());
        buf.writeInt(entity);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(dx);
        buf.writeFloat(dy);
        buf.writeFloat(dz);
        buf.writeFloat(size);
    }

    public static S2CFx read(FriendlyByteBuf buf) {
        return new S2CFx(FxType.byId(buf.readByte()), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.fx(this)));
        ctx.get().setPacketHandled(true);
    }
}
