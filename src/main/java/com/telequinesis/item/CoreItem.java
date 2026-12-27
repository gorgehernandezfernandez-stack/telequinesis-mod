package com.telequinesis.item;

import com.telequinesis.ModRegistry;
import com.telequinesis.core.PsiData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Núcleo Telequinético: el poder en forma de objeto. Clic derecho lo equipa directo en el zócalo. */
public class CoreItem extends Item {
    public CoreItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            PsiData data = PsiData.of(sp);
            if (data == null) return InteractionResultHolder.pass(stack);
            if (data.hasPower()) {
                sp.displayClientMessage(Component.translatable("message.telequinesis.already"), true);
                return InteractionResultHolder.fail(stack);
            }
            data.items.setStackInSlot(PsiData.SOCKET, stack.copyWithCount(1));
            if (!sp.getAbilities().instabuild) stack.shrink(1);
            sp.displayClientMessage(Component.translatable("message.telequinesis.equipped", Component.keybind("key.telequinesis.power")), true);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModRegistry.S_SENSE.get(), SoundSource.PLAYERS, 1f, 1.2f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.telequinesis.nucleo.tip1").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable("item.telequinesis.nucleo.tip2").withStyle(ChatFormatting.GRAY));
    }
}
