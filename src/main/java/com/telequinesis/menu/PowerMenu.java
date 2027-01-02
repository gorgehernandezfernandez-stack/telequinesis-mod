package com.telequinesis.menu;

import com.telequinesis.ModRegistry;
import com.telequinesis.core.PsiData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/** Apartado de poderes del inventario: el altar con el núcleo, el zócalo donde se equipa y tus cosas. */
public class PowerMenu extends AbstractContainerMenu {
    public static final int WIDTH = 256, HEIGHT = 232;
    public static final int ALTAR_X = 20, SOCKET_X = 64, CORE_Y = 114;
    public static final int INV_X = 47, INV_Y = 150, HOTBAR_Y = 208;

    /** De cuál poder es: false telequinesis, true magnetismo. */
    public final boolean metal;

    /** En el cliente: el contenido real llega por la sincronización normal de contenedores. */
    public PowerMenu(int id, Inventory inventory, boolean metal) {
        this(id, inventory, new ItemStackHandler(PsiData.SLOTS), metal);
    }

    public PowerMenu(int id, Inventory inventory, IItemHandler items, boolean metal) {
        super(ModRegistry.POWER_MENU.get(), id);
        this.metal = metal;
        int first = metal ? PsiData.METAL : 0;
        addSlot(new CoreSlot(items, first + PsiData.ALTAR, ALTAR_X, CORE_Y));
        addSlot(new CoreSlot(items, first + PsiData.SOCKET, SOCKET_X, CORE_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INV_X + col * 18, HOTBAR_Y));
    }

    public boolean equipped() {
        return !slots.get(PsiData.SOCKET).getItem().isEmpty();
    }

    public boolean altarFull() {
        return !slots.get(PsiData.ALTAR).getItem().isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        boolean moved;
        if (index == PsiData.ALTAR) {
            // con shift+clic el núcleo va directo del altar al zócalo
            moved = moveItemStackTo(stack, PsiData.SOCKET, PsiData.SOCKET + 1, false) || moveItemStackTo(stack, 2, slots.size(), true);
        } else if (index == PsiData.SOCKET) {
            moved = moveItemStackTo(stack, PsiData.ALTAR, PsiData.ALTAR + 1, false) || moveItemStackTo(stack, 2, slots.size(), true);
        } else if (stack.is(ModRegistry.core(metal))) {
            moved = moveItemStackTo(stack, PsiData.SOCKET, PsiData.SOCKET + 1, false);
        } else if (index < 29) {
            moved = moveItemStackTo(stack, 29, 38, false);
        } else {
            moved = moveItemStackTo(stack, 2, 29, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }

    private final class CoreSlot extends SlotItemHandler {
        CoreSlot(IItemHandler items, int index, int x, int y) {
            super(items, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.is(ModRegistry.core(metal));
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
