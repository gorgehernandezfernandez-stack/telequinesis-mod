package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Un jugador empezó (o canceló) algo que toma esfuerzo sobre alguien o en un lugar. */
public record S2CAct(int player, int ability, int ticks, int victim, double x, double y, double z) {
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(player);
        buf.writeByte(ability);
        buf.writeVarInt(ticks);
        buf.writeInt(victim);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
    }

    public static S2CAct read(FriendlyByteBuf buf) {
        return new S2CAct(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.act(this)));
        ctx.get().setPacketHandled(true);
    }
}
