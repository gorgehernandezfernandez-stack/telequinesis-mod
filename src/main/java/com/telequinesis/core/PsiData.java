package com.telequinesis.core;

import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;

/** Estado del poder de cada jugador (vive en el servidor y se guarda con la partida). */
public class PsiData {
    public static final Capability<PsiData> CAP = CapabilityManager.get(new CapabilityToken<>() {});

    public static final float MAX_ENERGY = 100f;
    /** Ranura 0: altar donde espera el núcleo. Ranura 1: zócalo donde se equipa. */
    public static final int ALTAR = 0, SOCKET = 1;

    public final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return stack.is(ModRegistry.CORE.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };

    private boolean claimed;
    public boolean active;
    public float energy = MAX_ENERGY;
    public final int[] cooldown = new int[Ability.ALL.length];
    /** El apartado elegido con la tecla. */
    public Sect sect = Sect.TELE;
    /** Qué tan llena estaba la vida, de 0 a 1; negativo = no se sabe. */
    public float life = -1f;

    @Nullable
    private ServerPsi server;

    @Nullable
    public static PsiData of(Player player) {
        return player.getCapability(CAP).orElse(null);
    }

    public boolean hasPower() {
        return !items.getStackInSlot(SOCKET).isEmpty();
    }

    /** La primera vez que se abre el apartado de poderes, el altar ya tiene su núcleo. */
    public void fillAltar() {
        if (!claimed) {
            claimed = true;
            if (Config.FREE_CORE.get() && !hasPower()) items.setStackInSlot(ALTAR, new ItemStack(ModRegistry.CORE.get()));
        }
    }

    public ServerPsi server(ServerPlayer player) {
        if (server == null || server.player != player) {
            if (server != null) server.shutdown();
            server = new ServerPsi(player, this);
        }
        return server;
    }

    /** Al cambiar de cuerpo sin morir (volver del End): el de antes suelta todo. */
    void leave(Player now) {
        if (server != null) server.leave(now);
        server = null;
    }

    public void save(CompoundTag tag) {
        tag.put("Items", items.serializeNBT());
        tag.putBoolean("Claimed", claimed);
        tag.putFloat("Energy", energy);
        tag.putByte("Sect", (byte) sect.ordinal());
        tag.putFloat("Life", life);
    }

    public void load(CompoundTag tag) {
        items.deserializeNBT(tag.getCompound("Items"));
        claimed = tag.getBoolean("Claimed");
        energy = Math.max(0f, Math.min(MAX_ENERGY, tag.getFloat("Energy")));
        active = false;
        sect = Sect.byId(tag.getByte("Sect") % Sect.PICK);
        life = tag.contains("Life") ? tag.getFloat("Life") : -1f;
    }

    /** Al morir o cambiar de dimensión el jugador es otra entidad: se copia todo. */
    public void copyFrom(PsiData other) {
        CompoundTag tag = new CompoundTag();
        other.save(tag);
        load(tag);
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PsiData data = new PsiData();
        private final LazyOptional<PsiData> holder = LazyOptional.of(() -> data);

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            return CAP.orEmpty(cap, holder);
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = new CompoundTag();
            data.save(tag);
            return tag;
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            data.load(tag);
        }
    }
}
