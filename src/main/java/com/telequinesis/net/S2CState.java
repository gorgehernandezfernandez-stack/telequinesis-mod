package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import com.telequinesis.core.Ability;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Foto del estado del poder de un jugador, para dibujarlo bien en todos los clientes. */
public record S2CState(int entity, int flags, float energy, int held, float mass, int[] cooldown) {
    public static final int POWER = 1, ACTIVE = 2, FLYING = 4, TURBO = 8, EXHAUSTED = 16;

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeVarInt(flags);
        buf.writeFloat(energy);
        buf.writeInt(held);
        buf.writeFloat(mass);
        for (int i = 0; i < Ability.ALL.length; i++) buf.writeVarInt(cooldown[i]);
    }

    public static S2CState read(FriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        int flags = buf.readVarInt();
        float energy = buf.readFloat();
        int held = buf.readInt();
        float mass = buf.readFloat();
        int[] cd = new int[Ability.ALL.length];
        for (int i = 0; i < cd.length; i++) cd[i] = buf.readVarInt();
        return new S2CState(entity, flags, energy, held, mass, cd);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.state(this)));
        ctx.get().setPacketHandled(true);
    }
}
