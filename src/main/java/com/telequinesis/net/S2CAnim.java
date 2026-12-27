package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Pide que un jugador haga un movimiento. */
public record S2CAnim(int entity, int clip) {
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeByte(clip);
    }

    public static S2CAnim read(FriendlyByteBuf buf) {
        return new S2CAnim(buf.readVarInt(), buf.readByte());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.anim(this)));
        ctx.get().setPacketHandled(true);
    }
}
