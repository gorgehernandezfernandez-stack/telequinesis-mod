package com.telequinesis.net;

import com.telequinesis.client.ClientPackets;
import com.telequinesis.core.Ability;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Foto del estado del poder de un jugador, para dibujarlo bien en todos los clientes. */
public record S2CState(int entity, int flags, float energy, int selected, int palette, int held, float mass, int slam,
                       double zoneX, double zoneY, double zoneZ, int[] cooldown) {
    public static final int POWER = 1, ACTIVE = 2, FLYING = 4, TURBO = 8, SHIELD = 16, EXHAUSTED = 32, CRUSHING = 64, ZONE = 128, CHANNEL = 256;

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeVarInt(flags);
        buf.writeFloat(energy);
        buf.writeByte(selected);
        buf.writeByte(palette);
        buf.writeInt(held);
        buf.writeFloat(mass);
        buf.writeByte(slam);
        if (has(ZONE)) {
            buf.writeDouble(zoneX);
            buf.writeDouble(zoneY);
            buf.writeDouble(zoneZ);
        }
        for (int i = 0; i < Ability.ALL.length; i++) buf.writeVarInt(cooldown[i]);
    }

    public static S2CState read(FriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        int flags = buf.readVarInt();
        float energy = buf.readFloat();
        int selected = buf.readByte();
        int palette = buf.readByte();
        int held = buf.readInt();
        float mass = buf.readFloat();
        int slam = buf.readByte();
        double x = 0, y = 0, z = 0;
        if ((flags & ZONE) != 0) {
            x = buf.readDouble();
            y = buf.readDouble();
            z = buf.readDouble();
        }
        int[] cd = new int[Ability.ALL.length];
        for (int i = 0; i < cd.length; i++) cd[i] = buf.readVarInt();
        return new S2CState(entity, flags, energy, selected, palette, held, mass, slam, x, y, z, cd);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackets.state(this)));
        ctx.get().setPacketHandled(true);
    }
}
