package com.telequinesis.net;

import com.telequinesis.core.PsiData;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record C2SAction(Action action, int arg) {
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(action.ordinal());
        buf.writeVarInt(arg);
    }

    public static C2SAction read(FriendlyByteBuf buf) {
        return new C2SAction(Action.byId(buf.readByte()), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null || !p.isAlive()) return;
            PsiData data = PsiData.of(p);
            if (data != null) data.server(p).handle(action, arg);
        });
        c.setPacketHandled(true);
    }
}
